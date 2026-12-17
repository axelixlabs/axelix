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
package com.axelixlabs.axelix.master.api.external.endpoint.instance;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.ExecutionStats;
import com.axelixlabs.axelix.common.contract.metadata.JpaEntities;
import com.axelixlabs.axelix.common.contract.metadata.MappedEntity;
import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.common.contract.metadata.TransactionAggregatedProfile;
import com.axelixlabs.axelix.common.contract.metadata.TransactionOrigin;
import com.axelixlabs.axelix.common.contract.metadata.TransactionalKey;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.TestMetadataFactory;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link TransactionMonitoringApi}.
 *
 * @since 26.01.2026
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 */
class TransactionMonitoringApiTest extends AbstractProtectedEndpointTest {

    private static final String EXPECTED_TRANSACTIONS_JSON =
            // language=json
            """
            {
              "transactions": [
                {
                  "transactionOrigin": "APPLICATION_DECLARATIVE",
                  "transactionalKey": {
                    "className": "com.example.OwnerService",
                    "methodName": "saveOwner"
                  },
                  "transactionOverallStats": {
                    "minMs": 1,
                    "maxMs": 10,
                    "averageMs": 5
                  },
                  "lazyLoadingTargets": [],
                  "inMemoryPagination": {
                    "com.example.Pet": 2
                  },
                  "externalCalls": [],
                  "propagation": "REQUIRED",
                  "isolation": "DEFAULT",
                  "readOnly": false
                }
              ]
            }
            """;

    private static final String EXPECTED_EMPTY_TRANSACTIONS_JSON =
            // language=json
            """
            {
              "transactions": []
            }
            """;

    private static final String activeInstanceId = UUID.randomUUID().toString();

    private static final String groupId = "org.springframework.samples";

    private static final String artifactId = "petclinic";

    @Autowired
    private RestTestClientBuilder restClient;

    @Autowired
    private InstanceRegistry registry;

    @Autowired
    private DatabaseHistoricalApplicationSnapshotService historicalApplicationSnapshotService;

    @Autowired
    private JdbcAggregateTemplate jdbcAggregateTemplate;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        jdbcAggregateTemplate.deleteAll(Instance.class);
        jdbcAggregateTemplate.deleteAll(HistoricalApplicationSnapshot.class);
    }

    @Test
    void shouldReturnOnlyTransactions() {
        // given.
        TransactionAggregatedProfile profile = new TransactionAggregatedProfile()
                .transactionOrigin(TransactionOrigin.APPLICATION_DECLARATIVE)
                .transactionalKey(new TransactionalKey()
                        .className("com.example.OwnerService")
                        .methodName("saveOwner"))
                .transactionOverallStats(
                        new ExecutionStats().minMs(1L).maxMs(10L).averageMs(5L))
                .lazyLoadingTargets(List.of())
                .inMemoryPagination(Map.of("com.example.Pet", 2))
                .externalCalls(List.of())
                .propagation("REQUIRED")
                .isolation("DEFAULT")
                .readOnly(false);
        MappedEntity owner = new MappedEntity().name("Owner").table("owners");
        PersistenceInsights insights = new PersistenceInsights()
                .transactions(List.of(profile))
                .entitiesMap(new JpaEntities().entities(List.of(owner)));
        BasicRegistrationMetadata metadata = TestMetadataFactory.withPersistenceInsights(groupId, artifactId, insights);
        registry.register(TestInstanceFactory.create(activeInstanceId, groupId, artifactId));
        historicalApplicationSnapshotService.reloadCurrentState(metadata);

        // when.
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/transaction-monitoring/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(EXPECTED_TRANSACTIONS_JSON);
        assertSuccessfulCallback(MasterWebEndpoints.TRANSACTION_MONITORING_READ, viewer.getActor());
    }

    @Test
    void shouldReturnEmptyTransactions() {
        // given.
        registry.register(TestInstanceFactory.create(activeInstanceId, groupId, artifactId));
        historicalApplicationSnapshotService.reloadCurrentState(TestMetadataFactory.create(groupId, artifactId));

        // when.
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/transaction-monitoring/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).isEqualTo(EXPECTED_EMPTY_TRANSACTIONS_JSON);
        assertSuccessfulCallback(MasterWebEndpoints.TRANSACTION_MONITORING_READ, viewer.getActor());
    }

    @Test
    void shouldReturnBadRequestWhenNoSnapshotExists() {
        // given.
        registry.register(TestInstanceFactory.create(activeInstanceId));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/transaction-monitoring/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance_OnGetTransactionFeed() {
        String instanceId = UUID.randomUUID().toString();

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/transaction-monitoring/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(
                MasterWebEndpoints.TRANSACTION_MONITORING_READ,
                "/api/external/transaction-monitoring/00000000-0000-0000-0000-000000000001"));
    }
}
