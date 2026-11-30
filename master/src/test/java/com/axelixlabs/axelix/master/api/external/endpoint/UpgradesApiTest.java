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
package com.axelixlabs.axelix.master.api.external.endpoint;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.common.domain.insights.GarbageCollector;
import com.axelixlabs.axelix.common.domain.version.AxelixVersionDiscoverer;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot.SnapshotId;
import com.axelixlabs.axelix.master.domain.Insights;
import com.axelixlabs.axelix.master.domain.JavaVersion;
import com.axelixlabs.axelix.master.domain.JdkVendor;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.discovery.WindowCompatibilityDetectionStrategy;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.SemanticVersion;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link UpgradesApi}.
 *
 * @author Nikita Kirillov
 */
class UpgradesApiTest extends AbstractProtectedEndpointTest {

    private static final String IMPACT_URL = "/api/external/upgrades/impact?targetVersion=1.6";

    @Autowired
    private RestTestClientBuilder restTemplate;

    @Autowired
    private JdbcAggregateTemplate jdbcAggregateTemplate;

    @Autowired
    private AxelixVersionDiscoverer axelixVersionDiscoverer;

    private String masterVersion;

    @BeforeEach
    @AfterEach
    void cleanHistoricalApplicationSnapshots() {
        jdbcAggregateTemplate.deleteAll(HistoricalApplicationSnapshot.class);
    }

    @BeforeEach
    void setUp() {
        masterVersion =
                SemanticVersion.parse(axelixVersionDiscoverer.getVersion()).majorMinor();
    }

    @Test
    void shouldReturnUpgrades() {
        // given.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(List.of(snapshot("app-a", today, "1.1.2"), snapshot("app-b", today, "1.2.1")));

        // when.
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();
        EntityExchangeResult<String> response =
                viewer.get().uri("/api/external/upgrades").exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody())
                .node("masterVersion")
                .isString()
                .isEqualTo(masterVersion);
        assertThatJson(response.getResponseBody())
                .node("compatibilityWindow")
                .isEqualTo(WindowCompatibilityDetectionStrategy.WINDOW_SIZE);
        assertThatJson(response.getResponseBody())
                .node("starterVersions[0].version")
                .isString()
                .isEqualTo("1.2");
        assertThatJson(response.getResponseBody())
                .node("starterVersions[0].serviceCount")
                .isEqualTo(1);
        assertThatJson(response.getResponseBody())
                .node("starterVersions[1].version")
                .isString()
                .isEqualTo("1.1");
        assertThatJson(response.getResponseBody())
                .node("starterVersions[1].serviceCount")
                .isEqualTo(1);
        assertThatJson(response.getResponseBody())
                .node("services[0].artifactId")
                .isString()
                .isEqualTo("app-a");
        assertThatJson(response.getResponseBody())
                .node("services[0].groupId")
                .isString()
                .isEqualTo("com.example");
        assertThatJson(response.getResponseBody())
                .node("services[0].starterVersion")
                .isString()
                .isEqualTo("1.1.2");
        assertThatJson(response.getResponseBody()).node("services").isArray().hasSize(2);
        assertThatJson(response.getResponseBody())
                .node("services[1].starterVersion")
                .isEqualTo("1.2.1");
        assertSuccessfulCallback(MasterWebEndpoints.UPGRADES_READ, viewer.getActor());
    }

    @Test
    void shouldReturnEmptyUpgradesWhenNoServiceHasBeenSeen() {
        // when.
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();
        EntityExchangeResult<String> response =
                viewer.get().uri("/api/external/upgrades").exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody())
                .node("masterVersion")
                .isString()
                .isEqualTo(masterVersion);
        assertThatJson(response.getResponseBody())
                .node("compatibilityWindow")
                .isEqualTo(WindowCompatibilityDetectionStrategy.WINDOW_SIZE);
        assertThatJson(response.getResponseBody())
                .node("starterVersions")
                .isArray()
                .isEmpty();
        assertThatJson(response.getResponseBody()).node("services").isArray().isEmpty();
        assertSuccessfulCallback(MasterWebEndpoints.UPGRADES_READ, viewer.getActor());
    }

    @Test
    void shouldReturnUpgradeImpact() {
        // given. 1.2 falls out of the compatibility window of 1.6, 1.5 does not.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(List.of(snapshot("app-a", today, "1.2.1"), snapshot("app-b", today, "1.5.0")));

        // when.
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();
        EntityExchangeResult<String> response =
                viewer.get().uri(IMPACT_URL).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody())
                .node("targetVersion")
                .isString()
                .isEqualTo("1.6");
        assertThatJson(response.getResponseBody()).node("lostApplications").isEqualTo(1);
        assertSuccessfulCallback(MasterWebEndpoints.UPGRADES_READ_IMPACT, viewer.getActor());
    }

    @Test
    void shouldReturnBadRequestForInvalidTargetVersion() {
        // when.
        EntityExchangeResult<String> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/upgrades/impact?targetVersion=not-a-version")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequestForTargetVersionWithPatchSegment() {
        // when.
        EntityExchangeResult<String> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/upgrades/impact?targetVersion=1.6.0")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(MasterWebEndpoints.UPGRADES_READ, "/api/external/upgrades"),
                new TestableMasterWebEndpoint(MasterWebEndpoints.UPGRADES_READ_IMPACT, IMPACT_URL));
    }

    private static HistoricalApplicationSnapshot snapshot(String artifactId, LocalDate date, String starterVersion) {
        return new HistoricalApplicationSnapshot(
                new SnapshotId("com.example", artifactId, date),
                new Insights(
                        new Insights.HotSpot(
                                new Insights.HotSpot.ProjectLeyden(false, false),
                                new Insights.HotSpot.GarbageCollector(false, GarbageCollector.G1),
                                new Insights.HotSpot.ProjectLilliput(false)),
                        new Insights.SpringFramework(false),
                        new PersistenceInsights().transactions(List.of())),
                new HistoricalApplicationSnapshot.Versions(
                        starterVersion, "3.5.0", "6.2.0", new JavaVersion(21, 0, 0, 0), JdkVendor.ADOPTIUM, null));
    }
}
