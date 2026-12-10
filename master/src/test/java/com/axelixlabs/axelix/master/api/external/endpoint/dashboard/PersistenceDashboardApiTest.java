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
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.CountedLazyLoadingTarget;
import com.axelixlabs.axelix.common.contract.metadata.ExecutionStats;
import com.axelixlabs.axelix.common.contract.metadata.LazyLoadingTarget;
import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.common.contract.metadata.TransactionAggregatedProfile;
import com.axelixlabs.axelix.common.contract.metadata.TransactionOrigin;
import com.axelixlabs.axelix.common.contract.metadata.TransactionalKey;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.TestMetadataFactory;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link PersistenceDashboardApi}.
 *
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
public class PersistenceDashboardApiTest extends AbstractDashboardApiTest {

    @Autowired
    private DatabaseHistoricalApplicationSnapshotService historicalApplicationSnapshotService;

    @Test
    void shouldReturnPersistenceDashboardAggregatedAcrossServices() {
        // given one service with an N + 1 problem (plus a single lazy load that does not qualify) and another
        // with in-memory pagination.
        historicalApplicationSnapshotService.reloadCurrentStateBulk(List.of(
                persistenceMetadata(
                        "com.example", "service-a", List.of(nPlusOne("pets", 4), nPlusOne("category", 1)), Map.of()),
                persistenceMetadata("com.example", "service-b", List.of(), Map.of("owner", 3))));

        // when.
        scheduler.refresh();
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/persistence")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody())
                .when(IGNORING_ARRAY_ORDER)
                .node("nPlusOne")
                .isEqualTo("[{\"appName\":\"service-a\",\"size\":1}]");
        assertThatJson(response.getResponseBody())
                .when(IGNORING_ARRAY_ORDER)
                .node("inMemoryPagination")
                .isEqualTo("[{\"appName\":\"service-b\",\"size\":1}]");
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_PERSISTENCE, viewer.getActor());
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(
                MasterWebEndpoints.DASHBOARD_READ_PERSISTENCE, "/api/external/dashboard/persistence"));
    }

    private static BasicRegistrationMetadata persistenceMetadata(
            String groupId,
            String artifactId,
            List<CountedLazyLoadingTarget> lazyLoadingTargets,
            Map<String, Integer> inMemoryPagination) {
        TransactionAggregatedProfile profile = new TransactionAggregatedProfile()
                .transactionOrigin(TransactionOrigin.APPLICATION_DECLARATIVE)
                .transactionalKey(new TransactionalKey()
                        .className("com.example.OwnerService")
                        .methodName("loadOwners"))
                .transactionOverallStats(
                        new ExecutionStats().minMs(1L).maxMs(10L).averageMs(5L))
                .lazyLoadingTargets(lazyLoadingTargets)
                .inMemoryPagination(inMemoryPagination)
                .externalCalls(List.of())
                .propagation("REQUIRED")
                .isolation("DEFAULT")
                .readOnly(false);
        return TestMetadataFactory.withPersistenceInsights(
                groupId, artifactId, new PersistenceInsights().transactions(List.of(profile)));
    }

    private static CountedLazyLoadingTarget nPlusOne(String associationPropertyName, int count) {
        return new CountedLazyLoadingTarget()
                .target(new LazyLoadingTarget()
                        .ownerEntityClass(String.class.getName())
                        .associationPropertyName(associationPropertyName))
                .count(count);
    }
}
