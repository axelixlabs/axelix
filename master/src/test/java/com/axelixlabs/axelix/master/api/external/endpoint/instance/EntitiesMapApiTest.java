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

import com.axelixlabs.axelix.common.contract.metadata.Association;
import com.axelixlabs.axelix.common.contract.metadata.AssociationProblem;
import com.axelixlabs.axelix.common.contract.metadata.FlaggedAssociation;
import com.axelixlabs.axelix.common.contract.metadata.JpaEntities;
import com.axelixlabs.axelix.common.contract.metadata.MappedEntity;
import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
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
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link EntitiesMapApi}.
 */
class EntitiesMapApiTest extends AbstractProtectedEndpointTest {

    private static final String PATH = "/api/external/entities-map/{instanceId}";
    private static final String INSTANCE_ID = UUID.randomUUID().toString();
    private static final String GROUP_ID = "com.example";
    private static final String ARTIFACT_ID = "orders";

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
    void shouldReturnOnlyTheEntitiesMap() {
        // given.
        FlaggedAssociation customer = new FlaggedAssociation()
                .association(new Association().entity("Order").field("customer"))
                .mapping("@ManyToOne")
                .problems(List.of(AssociationProblem.EAGER_FETCHING));
        MappedEntity order = new MappedEntity()
                .name("Order")
                .table("orders")
                .associationsCount(1)
                .ordinalEnumAttributes(List.of("status"))
                .legacyTemporalAttributes(List.of("createdAt"))
                .flaggedAssociations(List.of(customer));
        PersistenceInsights insights =
                new PersistenceInsights().entitiesMap(new JpaEntities().entities(List.of(order)));
        registry.register(TestInstanceFactory.create(INSTANCE_ID, GROUP_ID, ARTIFACT_ID));
        historicalApplicationSnapshotService.reloadCurrentState(
                TestMetadataFactory.withPersistenceInsights(GROUP_ID, ARTIFACT_ID, insights));
        IdentityAwareRestTestClient viewer = restClient.asViewer();

        // when.
        EntityExchangeResult<String> response =
                viewer.get().uri(PATH, INSTANCE_ID).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        // language=json
        assertThatJson(response.getResponseBody()).isEqualTo("""
                {
                  "entities": [{
                    "name": "Order",
                    "table": "orders",
                    "associationsCount": 1,
                    "ordinalEnumAttributes": ["status"],
                    "legacyTemporalAttributes": ["createdAt"],
                    "flaggedAssociations": [{
                      "association": {"entity": "Order", "field": "customer"},
                      "mapping": "@ManyToOne",
                      "problems": ["EAGER_FETCHING"]
                    }],
                    "findings": [
                      {
                        "findingId": "AXLX-1107",
                        "technology": "JPA",
                        "title": "Avoid ordinal enum mappings",
                        "concern": "RELIABILITY",
                        "rationale": "${json-unit.any-string}",
                        "member": "status"
                      },
                      {
                        "findingId": "AXLX-1108",
                        "technology": "JPA",
                        "title": "Replace legacy date and time types with java.time",
                        "concern": "RELIABILITY",
                        "rationale": "${json-unit.any-string}",
                        "member": "createdAt"
                      },
                      {
                        "findingId": "AXLX-1100",
                        "technology": "JPA",
                        "title": "Prefer lazy fetching for associations",
                        "concern": "PERFORMANCE",
                        "rationale": "${json-unit.any-string}",
                        "member": "customer"
                      }
                    ]
                  }]
                }
                """);
        assertSuccessfulCallback(MasterWebEndpoints.ENTITIES_MAP_READ, viewer.getActor());
    }

    @Test
    void shouldReturnEmptyEntitiesWhenTheStarterDidNotReportAMap() {
        // given.
        registry.register(TestInstanceFactory.create(INSTANCE_ID, GROUP_ID, ARTIFACT_ID));
        historicalApplicationSnapshotService.reloadCurrentState(TestMetadataFactory.create(GROUP_ID, ARTIFACT_ID));

        // when.
        EntityExchangeResult<String> response =
                restClient.asViewer().get().uri(PATH, INSTANCE_ID).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).isEqualTo("{\"entities\":[]}");
    }

    @Test
    void shouldReturnBadRequestWhenNoSnapshotExists() {
        // given.
        registry.register(TestInstanceFactory.create(INSTANCE_ID, GROUP_ID, ARTIFACT_ID));

        // when.
        EntityExchangeResult<String> response =
                restClient.asViewer().get().uri(PATH, INSTANCE_ID).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance() {
        // given.
        String unknownInstance = UUID.randomUUID().toString();

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri(PATH, unknownInstance)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(
                MasterWebEndpoints.ENTITIES_MAP_READ, "/api/external/entities-map/" + INSTANCE_ID));
    }
}
