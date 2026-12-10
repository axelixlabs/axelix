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

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.GarbageCollector;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.PlatformName;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.TestMetadataFactory;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link SpringPortfolioDashboardApi}.
 *
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
public class SpringPortfolioDashboardApiTest extends AbstractDashboardApiTest {

    @Autowired
    private DatabaseHistoricalApplicationSnapshotService historicalApplicationSnapshotService;

    @Test
    void shouldReturnSpringPortfolioDashboard() {
        // given a couple of applications with a persisted historical snapshot. The portfolio is aggregated from
        // the latest snapshot per service, not from the live instances table.
        historicalApplicationSnapshotService.reloadCurrentStateBulk(List.of(
                metadata("com.example", "service-a", GarbageCollector.G1),
                metadata("com.example", "service-b", GarbageCollector.ZGC)));

        // when.
        scheduler.refresh();
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/spring-portfolio")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).node("applicationsTotal").isEqualTo(2);
        assertThatJson(response.getResponseBody())
                .node("springBoot.platform")
                .isEqualTo(PlatformName.SPRING_BOOT.name());
        assertThatJson(response.getResponseBody())
                .node("springFramework.platform")
                .isEqualTo(PlatformName.SPRING_FRAMEWORK.name());
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_SPRING_PORTFOLIO, viewer.getActor());
    }

    @Test
    void shouldReturnSpringPortfolioApplications() {
        // given.
        historicalApplicationSnapshotService.reloadCurrentStateBulk(List.of(
                metadata("com.example", "service-b", GarbageCollector.G1),
                metadata("com.example", "service-a", GarbageCollector.G1)));
        IdentityAwareRestTestClient viewer = restClient.asViewer();

        // when.
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/spring-portfolio/applications")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).isEqualTo("""
                [
                  {
                    "name": "com.example:service-a",
                    "springBootLine": "3.5.x",
                    "springFrameworkLine": "6.1.x",
                    "ossSupported": false
                  },
                  {
                    "name": "com.example:service-b",
                    "springBootLine": "3.5.x",
                    "springFrameworkLine": "6.1.x",
                    "ossSupported": false
                  }
                ]
                """);
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_SPRING_PORTFOLIO_APPLICATIONS, viewer.getActor());
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_SPRING_PORTFOLIO, "/api/external/dashboard/spring-portfolio"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_SPRING_PORTFOLIO_APPLICATIONS,
                        "/api/external/dashboard/spring-portfolio/applications"));
    }

    private static BasicRegistrationMetadata metadata(
            String groupId, String artifactId, GarbageCollector garbageCollector) {
        return TestMetadataFactory.withFeatures(
                groupId, artifactId, false, false, false, false, false, garbageCollector);
    }
}
