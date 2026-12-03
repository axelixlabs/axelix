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

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static com.axelixlabs.axelix.master.utils.ContentType.ACTUATOR_RESPONSE_CONTENT_TYPE;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link BeansApi}.
 *
 * @since 28.08.2025
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 */
class BeansApiTest extends AbstractProtectedEndpointTest {

    // language=json
    private static final String EXPECTED_BEANS_JSON = """
        {
          "beans": [
            {
              "beanName": "jmxEndpointProperties",
              "scope": "singleton",
              "className": "JmxEndpointProperties",
              "aliases": [],
              "autoConfigurationRef" : null,
              "proxyType" : "CGLIB",
              "dependencies": [],
              "isPrimary": false,
              "isLazyInit": false,
              "isConfigPropsBean": true,
              "qualifiers": [],
              "beanSource": {
                  "origin": "COMPONENT_ANNOTATION"
               }
            },
            {
              "beanName": "jacksonObjectMapperBuilder",
              "scope": "prototype",
              "className": "Jackson2ObjectMapperBuilder",
              "aliases": [],
              "autoConfigurationRef" :"HibernateJpaConfiguration#entityManagerFactoryBuilder",
              "proxyType" : "JDK_PROXY",
              "dependencies": [
                {
                  "name": "JacksonObjectMapperBuilderConfiguration",
                  "isConfigPropsDependency": true
                },
                {
                  "name": "org.springframework.boot.autoconfigure.orm.jpa.JpaProperties",
                  "isConfigPropsDependency": true
                }
              ],
              "isPrimary": true,
              "isLazyInit": true,
              "isConfigPropsBean": true,
              "qualifiers": ["primaryMapper"],
              "beanSource": {
                "enclosingClassName": "HibernateJpaConfiguration",
                "enclosingClassFullName": "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaConfiguration",
                "methodName": "entityManagerFactoryBuilder",
                "origin": "BEAN_METHOD"
              }
            },
            {
              "beanName": "testSessionBean",
              "scope": "session",
              "className": "TestSessionBean",
              "proxyType" : "NO_PROXYING",
              "aliases": ["sessionBeanForProberTest"],
              "autoConfigurationRef" : null,
              "dependencies": [],
              "isPrimary": false,
              "isLazyInit": false,
              "isConfigPropsBean": false,
              "qualifiers": [],
              "beanSource": {
                "factoryBeanName": "org.springframework.data.repository.config.PropertiesBasedNamedQueriesFactoryBean",
                "origin": "FACTORY_BEAN"
              }
            },
            {
              "beanName": "syntheticBeanDefinition",
              "scope": "singleton",
              "className": "SomeClass",
              "aliases": [],
              "autoConfigurationRef" : null,
              "proxyType" : "NO_PROXYING",
              "dependencies": [],
              "isPrimary": false,
              "isLazyInit": false,
              "isConfigPropsBean": false,
              "qualifiers": [],
              "beanSource": {
                  "origin": "SYNTHETIC_BEAN"
               }
            }
          ]
        }
        """;

    private static final String activeInstanceId = UUID.randomUUID().toString();

    private static MockWebServer mockWebServer;

    @Autowired
    private RestTestClientBuilder restTemplate;

    @Autowired
    private InstanceRegistry registry;

    @BeforeAll
    static void startServer() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();
    }

    @AfterAll
    static void shutdownServer() throws IOException {
        mockWebServer.shutdown();
    }

    @BeforeEach
    void prepare() {
        // language=json
        String jsonResponse = """
            {
              "beans": [
                {
                  "beanName": "jmxEndpointProperties",
                  "scope": "singleton",
                  "className": "JmxEndpointProperties",
                  "aliases": [],
                  "autoConfigurationRef" : null,
                  "proxyType" : "CGLIB",
                  "dependencies": [],
                  "isPrimary": false,
                  "isLazyInit": false,
                  "isConfigPropsBean": true,
                  "qualifiers": [],
                  "beanSource": {
                      "origin": "COMPONENT_ANNOTATION"
                   }
                },
                {
                  "beanName": "jacksonObjectMapperBuilder",
                  "scope": "prototype",
                  "className": "Jackson2ObjectMapperBuilder",
                  "aliases": [],
                  "autoConfigurationRef" :"HibernateJpaConfiguration#entityManagerFactoryBuilder",
                  "proxyType" : "JDK_PROXY",
                  "dependencies": [
                    {
                      "name": "JacksonObjectMapperBuilderConfiguration",
                      "isConfigPropsDependency": true
                    },
                    {
                      "name": "org.springframework.boot.autoconfigure.orm.jpa.JpaProperties",
                      "isConfigPropsDependency": true
                    }
                  ],
                  "isPrimary": true,
                  "isLazyInit": true,
                  "isConfigPropsBean": true,
                  "qualifiers": ["primaryMapper"],
                  "beanSource": {
                    "enclosingClassName": "HibernateJpaConfiguration",
                    "enclosingClassFullName": "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaConfiguration",
                    "methodName": "entityManagerFactoryBuilder",
                    "origin": "BEAN_METHOD"
                  }
                },
                {
                  "beanName": "testSessionBean",
                  "scope": "session",
                  "className": "TestSessionBean",
                  "proxyType" : "NO_PROXYING",
                  "aliases": ["sessionBeanForProberTest"],
                  "autoConfigurationRef" : null,
                  "dependencies": [],
                  "isPrimary": false,
                  "isLazyInit": false,
                  "isConfigPropsBean": false,
                  "qualifiers": [],
                  "beanSource": {
                    "factoryBeanName": "org.springframework.data.repository.config.PropertiesBasedNamedQueriesFactoryBean",
                    "origin": "FACTORY_BEAN"
                  }
                },
                {
                  "beanName": "syntheticBeanDefinition",
                  "scope": "singleton",
                  "className": "SomeClass",
                  "aliases": [],
                  "autoConfigurationRef" : null,
                  "proxyType" : "NO_PROXYING",
                  "dependencies": [],
                  "isPrimary": false,
                  "isLazyInit": false,
                  "isConfigPropsBean": false,
                  "qualifiers": [],
                  "beanSource": {
                      "origin": "SYNTHETIC_BEAN"
                   }
                }
              ]
            }
            """;

        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                String path = request.getPath();
                assert path != null;

                if (path.equals("/" + activeInstanceId + "/actuator/axelix-beans")) {
                    return new MockResponse()
                            .setBody(jsonResponse)
                            .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                } else {
                    return new MockResponse().setResponseCode(404);
                }
            }
        });

        registry.register(
                TestInstanceFactory.create(activeInstanceId, mockWebServer.url(activeInstanceId) + "/actuator"));
    }

    @AfterEach
    void cleanup() {
        registry.deRegister(InstanceId.of(activeInstanceId));
    }

    @Test
    void shouldReturnJSONBeansFeed() {
        // when.
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();

        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/beans/feed/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(EXPECTED_BEANS_JSON);
        assertSuccessfulCallback(MasterWebEndpoints.BEANS_READ, viewer.getActor());
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerError() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.create(instanceId));

        // when.
        EntityExchangeResult<String> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/beans/feed/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance() {
        String instanceId = UUID.randomUUID().toString();

        // when.
        EntityExchangeResult<String> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/beans/feed/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(
                MasterWebEndpoints.BEANS_READ,
                "/api/external/beans/feed/%s".formatted(UUID.randomUUID().toString())));
    }
}
