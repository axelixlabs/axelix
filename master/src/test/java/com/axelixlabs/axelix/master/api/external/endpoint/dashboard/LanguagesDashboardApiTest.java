/*
 * Copyright (C) 2025-2026 Axelix Labs
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package com.axelixlabs.axelix.master.api.external.endpoint.dashboard;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.Insights;
import com.axelixlabs.axelix.master.domain.JavaVersion;
import com.axelixlabs.axelix.master.domain.JdkVendor;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link LanguagesDashboardApi}.
 *
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
public class LanguagesDashboardApiTest extends AbstractDashboardApiTest {

    @Test
    void shouldReturnLanguagesProfileAggregatedAcrossApplications() {
        // given two distinct applications, one Java-only and one that also contains Kotlin, aggregated from the
        // latest snapshot per service.
        jdbcAggregateTemplate.insertAll(List.of(
                languagesSnapshot("com.example", "a", "25", JdkVendor.BELLSOFT_LIBERICA, null),
                languagesSnapshot("com.example", "b", "21", JdkVendor.ADOPTIUM, "2.1.0")));

        // when.
        scheduler.refresh();
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response =
                viewer.get().uri("/api/external/dashboard/languages").exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).node("applicationsOnLts").isEqualTo(2);
        assertThatJson(response.getResponseBody()).node("applicationsOnNonLts").isEqualTo(0);
        assertThatJson(response.getResponseBody())
                .node("languageMix.kotlinApplications")
                .isEqualTo(1);
        assertThatJson(response.getResponseBody())
                .node("kotlinReleases")
                .isArray()
                .hasSize(1);
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_LANGUAGES, viewer.getActor());
    }

    @Test
    void shouldReturnJdkSupportLinesForTheReleasesInUse() {
        // given.
        jdbcAggregateTemplate.insertAll(List.of(
                languagesSnapshot("org.example", "worker", "24", JdkVendor.ADOPTIUM, null),
                languagesSnapshot("org.example", "api", "24.0.1", JdkVendor.ADOPTIUM, null),
                languagesSnapshot("org.example", "batch", "17", JdkVendor.TENCENT_KONA, null)));
        scheduler.refresh();

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/dashboard/languages")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).node("jdkVendors").isEqualTo("""
                [
                  {
                    "vendor": "Eclipse Temurin",
                    "applicationCount": 2,
                    "applicationPercentage": 67,
                    "lines": [
                      {
                        "release": 24,
                        "releasedAt": "2025-03-20",
                        "ossSupportEndsAt": "2025-09-22",
                        "ossSupported": false,
                        "applicationCount": 2
                      }
                    ]
                  },
                  {
                    "vendor": "Tencent Kona",
                    "applicationCount": 1,
                    "applicationPercentage": 33,
                    "lines": [
                      {
                        "release": 17,
                        "releasedAt": "2021-11-04",
                        "ossSupportEndsAt": null,
                        "ossSupported": null,
                        "applicationCount": 1
                      }
                    ]
                  }
                ]
                """);
    }

    @Test
    void shouldReturnAllLanguageApplicationsOrderedByCoordinates() {
        // given.
        jdbcAggregateTemplate.insertAll(List.of(
                languagesSnapshot("org.b", "worker", "17.0.12", JdkVendor.UNKNOWN, null),
                languagesSnapshot("org.a", "worker", "21", JdkVendor.UNKNOWN, null)));
        IdentityAwareRestTestClient viewer = restClient.asViewer();

        // when.
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/languages/applications")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).isEqualTo("""
                [
                  {
                    "groupId": "org.a",
                    "artifactId": "worker",
                    "javaRelease": 21,
                    "javaVersion": "21",
                    "jdkVendor": "Unknown",
                    "ossSupported": null
                  },
                  {
                    "groupId": "org.b",
                    "artifactId": "worker",
                    "javaRelease": 17,
                    "javaVersion": "17.0.12",
                    "jdkVendor": "Unknown",
                    "ossSupported": null
                  }
                ]
                """);
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_LANGUAGES_APPLICATIONS, viewer.getActor());
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_LANGUAGES, "/api/external/dashboard/languages"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_LANGUAGES_APPLICATIONS,
                        "/api/external/dashboard/languages/applications"));
    }

    private static HistoricalApplicationSnapshot languagesSnapshot(
            String groupId,
            String artifactId,
            String javaVersion,
            JdkVendor jdkVendor,
            @Nullable String kotlinVersion) {
        return new HistoricalApplicationSnapshot(
                new HistoricalApplicationSnapshot.SnapshotId(groupId, artifactId, LocalDate.now(ZoneOffset.UTC)),
                new Insights(
                        new Insights.HotSpot(
                                new Insights.HotSpot.ProjectLeyden(false, false),
                                new Insights.HotSpot.GarbageCollector(
                                        false, com.axelixlabs.axelix.common.domain.insights.GarbageCollector.G1),
                                new Insights.HotSpot.ProjectLilliput(false)),
                        new Insights.SpringFramework(false),
                        new PersistenceInsights().transactions(List.of())),
                new HistoricalApplicationSnapshot.Versions(
                        "1.0.0", "3.5.2", "6.2.1", JavaVersion.parse(javaVersion), jdkVendor, kotlinVersion));
    }
}
