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

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link WallboardApi}.
 *
 * @author Mikhail Polivakha
 */
public class WallboardApiTest extends AbstractProtectedEndpointTest {

    private static final String GRID_URL = "/api/external/applications/grid";
    private static final String SIBLINGS_URL = "/api/external/applications/siblings/{instanceId}";

    @Autowired
    private RestTestClientBuilder restTemplate;

    @Autowired
    private InstanceRegistry registry;

    @Nested
    class GetInstancesGrid {

        private final String instance1Id = UUID.randomUUID().toString();
        private final String instance2Id = UUID.randomUUID().toString();

        @BeforeEach
        void prepare() {
            registry.getAll().forEach(instance -> {
                registry.deRegister(instance.id());
            });

            registry.register(TestInstanceFactory.create(
                    instance1Id,
                    "http://example.com/1",
                    "app-one",
                    Instance.InstanceStatus.UP,
                    "21",
                    "3.4.0",
                    "6.2.0",
                    "BellSoft",
                    "2.0.0"));

            registry.register(TestInstanceFactory.create(
                    instance2Id,
                    "http://example.com/2",
                    "app-two",
                    Instance.InstanceStatus.DOWN,
                    "17",
                    "2.7.0",
                    "5.3.0",
                    "Corretto",
                    null));
        }

        @AfterEach
        void cleanup() {
            registry.deRegister(InstanceId.of(instance1Id));
            registry.deRegister(InstanceId.of(instance2Id));
        }

        @Test
        void shouldReturnGridWithRegisteredInstances() {
            // language=json
            String expectedJson = """
                    {
                      "instances": [
                        {
                          "instanceId": "%s",
                          "name": "app-one",
                          "serviceVersion": "1.2.3-classifer-test",
                          "commitShaShort": "df027cf",
                          "status": "UP",
                          "deployedAt": "#{json-unit.ignore}",
                          "javaVersion": "21",
                          "springBootVersion": "3.4.0",
                          "springFrameworkVersion": "6.2.0",
                          "kotlinVersion": "2.0.0"
                        },
                        {
                          "instanceId": "%s",
                          "name": "app-two",
                          "serviceVersion": "1.2.3-classifer-test",
                          "commitShaShort": "df027cf",
                          "status": "DOWN",
                          "deployedAt": "#{json-unit.ignore}",
                          "javaVersion": "17",
                          "springBootVersion": "2.7.0",
                          "springFrameworkVersion": "5.3.0",
                          "kotlinVersion": null
                        }
                      ]
                    }
                    """.formatted(instance1Id, instance2Id);

            // when.
            var viewer = restTemplate.asViewer();
            EntityExchangeResult<String> response =
                    viewer.get().uri(GRID_URL).exchange().returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThatJson(response.getResponseBody())
                    .when(IGNORING_ARRAY_ORDER)
                    .isEqualTo(expectedJson);
            assertSuccessfulCallback(MasterWebEndpoints.INSTANCES_READ, viewer.getActor());
        }

        @Test
        void shouldReturnInstancesSortedAlphabeticallyByNameIgnoringCase() {
            // given.
            String zetaId = UUID.randomUUID().toString();
            String betaId = UUID.randomUUID().toString();
            registry.register(TestInstanceFactory.withName(zetaId, "Zeta-service"));
            registry.register(TestInstanceFactory.withName(betaId, "beta-service"));

            try {
                // when.
                EntityExchangeResult<String> response =
                        restTemplate.asViewer().get().uri(GRID_URL).exchange().returnResult(String.class);

                // then.
                assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
                assertThatJson(response.getResponseBody())
                        .inPath("$.instances[*].name")
                        .isEqualTo("[\"app-one\", \"app-two\", \"beta-service\", \"Zeta-service\"]");
            } finally {
                registry.deRegister(InstanceId.of(zetaId));
                registry.deRegister(InstanceId.of(betaId));
            }
        }

        @Test
        void shouldReturnEmptyGridWhenNoInstancesRegistered() {
            // given.
            registry.deRegister(InstanceId.of(instance1Id));
            registry.deRegister(InstanceId.of(instance2Id));

            // language=json
            String expectedJson = """
                    {
                      "instances": []
                    }
                    """;

            // when.
            var viewer = restTemplate.asViewer();
            EntityExchangeResult<String> response =
                    viewer.get().uri(GRID_URL).exchange().returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThatJson(response.getResponseBody()).isEqualTo(expectedJson);
            assertSuccessfulCallback(MasterWebEndpoints.INSTANCES_READ, viewer.getActor());
        }
    }

    @Nested
    class GetInstanceSiblings {

        private final ApplicationId petclinic = ApplicationId.of("com.axelixlabs", "petclinic");

        @BeforeEach
        @AfterEach
        void prepare() {
            registry.getAll().forEach(instance -> registry.deRegister(instance.id()));
        }

        @Test
        void shouldReturnAllInstancesOfTheSameApplicationSortedByName() {
            // given.
            registry.register(petclinicInstance("petclinic-1", "petclinic-b"));
            registry.register(petclinicInstance("petclinic-2", "Petclinic-a"));
            registry.register(TestInstanceFactory.create("other-1", "com.axelixlabs", "other-app"));

            // when.
            var viewer = restTemplate.asViewer();
            EntityExchangeResult<String> response =
                    viewer.get().uri(SIBLINGS_URL, "petclinic-1").exchange().returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThatJson(response.getResponseBody())
                    .inPath("$.instances[*].instanceId")
                    .isEqualTo("[\"petclinic-2\", \"petclinic-1\"]");
            assertThatJson(response.getResponseBody())
                    .inPath("$.instances[*].name")
                    .isEqualTo("[\"Petclinic-a\", \"petclinic-b\"]");
            assertSuccessfulCallback(MasterWebEndpoints.INSTANCE_SIBLINGS_READ, viewer.getActor());
        }

        @Test
        void shouldReturnOnlyTheInstanceItselfWhenItHasNoSiblings() {
            // given.
            registry.register(petclinicInstance("petclinic-1", "petclinic"));
            registry.register(TestInstanceFactory.create("other-1", "com.axelixlabs", "other-app"));

            // when.
            EntityExchangeResult<String> response = restTemplate
                    .asViewer()
                    .get()
                    .uri(SIBLINGS_URL, "petclinic-1")
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThatJson(response.getResponseBody())
                    .inPath("$.instances[*].instanceId")
                    .isEqualTo("[\"petclinic-1\"]");
        }

        @Test
        void shouldRejectUnknownInstance() {
            // when.
            EntityExchangeResult<String> response = restTemplate
                    .asViewer()
                    .get()
                    .uri(SIBLINGS_URL, "unknown-instance")
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getResponseBody()).contains("INSTANCE_NOT_FOUND");
        }

        private Instance petclinicInstance(String id, String name) {
            Instance base = TestInstanceFactory.withApplicationId(id, petclinic);
            return new Instance(
                    base.id(),
                    base.applicationId(),
                    name,
                    base.serviceVersion(),
                    base.starterVersion(),
                    base.javaVersion(),
                    base.springBootVersion(),
                    base.springFrameworkVersion(),
                    base.kotlinVersion(),
                    base.jdkVendor(),
                    base.commitShaShort(),
                    base.deployedAt(),
                    base.latestHeartBeat(),
                    base.status(),
                    base.memoryUsage(),
                    base.actuatorUrl(),
                    null);
        }
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(MasterWebEndpoints.INSTANCES_READ, GRID_URL),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.INSTANCE_SIBLINGS_READ, "/api/external/applications/siblings/any-instance"));
    }
}
