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
 * Integration tests for {@link EnvironmentApi}.
 *
 * @since 28.08.2025
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 */
class EnvironmentApiTest extends AbstractProtectedEndpointTest {

    // language=json
    private static final String SENSITIVE_FEED_JSON = """
            {
              "activeProfiles": [],
              "defaultProfiles": [],
              "propertySources": [{
                "name": "test",
                "properties": [
                  {
                    "name": "app.secret",
                    "value": "original-secret",
                    "sensitive": true,
                    "deprecation": {"message": "Use app.token instead.", "level": "WARNING", "replacedBy": "app.token"}
                  },
                  {"name": "app.public", "value": "visible", "sensitive": false, "isPrimary": true}
                ]
              }]
            }
            """;

    private static final String EXPECTED_ENV_JSON =
            // language=json
            """
        {
          "activeProfiles": ["production"],
          "defaultProfiles": ["default", "development"],
          "propertySources": [
            {
              "name": "systemProperties",
              "description": "Contains all Java system properties (those set via -Dkey=value at JVM startup, as well as properties set via 'System.setProperty()' at runtime) and has higher priority than properties in 'systemEnvironment'",
              "properties": [
                {
                  "name": "java.specification.version",
                  "value": "17",
                  "configPropsBeanName": "org.springframework.boot.test.property.SystemProperties",
                  "description": null,
                  "injectionPoints": null,
                  "findings": []
                },
                {
                  "name": "java.vm.vendor",
                  "value": "BellSoft",
                  "configPropsBeanName": "org.springframework.boot.test.property.SystemProperties",
                  "description": null,
                  "injectionPoints": [
                    {
                      "beanName": "systemPropertiesBean",
                      "injectionType": "FIELD",
                      "targetName": "vendorField",
                      "propertyExpression": "${java.vm.vendor}"
                    }
                  ],
                  "findings": []
                },
                {
                  "name": "spring.jpa.open-in-view",
                  "value": "true",
                  "configPropsBeanName": null,
                  "description": null,
                  "injectionPoints": null,
                  "findings": [
                    {
                      "findingId": "AXLX-1000",
                      "category": "CONFIGURATION",
                      "title": "Open Session in View is enabled",
                      "concern": "PERFORMANCE",
                      "severity": 3,
                      "rationale": "The persistence context stays open after the transaction ends. Rendering a response can then trigger a separate query for each lazy association and keep database connections busy longer."
                    }
                  ]
                }
              ]
            },
            {
              "name": "systemEnvironment",
              "description": "Contains all OS environment variables available to the 'JVM' process and has higher priority than properties from 'application.*'",
              "properties": [
                {
                  "name": "JAVA_HOME",
                  "value": "Java_Liberica_jdk/17.0.16-12/x64",
                  "configPropsBeanName": null,
                  "description": "System Environment Property \\"JAVA_HOME\\"",
                  "injectionPoints": null,
                  "findings": []
                },
                {
                  "name": "logging.path",
                  "value": "pattern",
                  "configPropsBeanName": null,
                  "description": "Location of the log file. For instance, `/var/log`.",
                  "injectionPoints": null,
                  "findings": [
                    {
                      "findingId": "AXLX-1027",
                      "category": "CONFIGURATION",
                      "title": "A configuration property is no longer supported",
                      "concern": "RELIABILITY",
                      "severity": 4,
                      "rationale": "The library marks this property as unsupported. The application can start with a default value even though the old key is still present in the environment."
                    }
                  ]
                }
              ]
            },
            {
              "name": "Config resource classpath:actuate/env/",
              "description": "Contains properties from the 'application.*' configuration file loaded from the classpath (optional:classpath:/) and serves as one of the primary Spring Boot configuration sources.",
              "properties": [
                {
                  "name": "com.example.cache.max-size",
                  "value": "1000",
                  "configPropsBeanName": null,
                  "description": null,
                  "injectionPoints": null,
                  "findings": []
                }
              ]
            }
          ]
        }
        """;

    private static final String activeInstanceId = UUID.randomUUID().toString();

    private static MockWebServer mockWebServer;

    @Autowired
    private RestTestClientBuilder restClient;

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
        String jsonEnvResponse = """

                    {
          "activeProfiles": ["production"],
          "defaultProfiles": ["default", "development"],
          "propertySources": [
            {
              "name": "systemProperties",
              "description": "Contains all Java system properties (those set via -Dkey=value at JVM startup, as well as properties set via 'System.setProperty()' at runtime) and has higher priority than properties in 'systemEnvironment'",
              "properties": [
                {
                  "name": "java.specification.version",
                  "value": "17",
                  "isPrimary": true,
                  "configPropsBeanName": "org.springframework.boot.test.property.SystemProperties",
                  "description": null,
                  "injectionPoints": null
                },
                {
                  "name": "java.vm.vendor",
                  "value": "BellSoft",
                  "isPrimary": true,
                  "configPropsBeanName": "org.springframework.boot.test.property.SystemProperties",
                  "description": null,
                  "injectionPoints": [
                    {
                      "beanName": "systemPropertiesBean",
                      "injectionType": "FIELD",
                      "targetName": "vendorField",
                      "propertyExpression": "${java.vm.vendor}"
                    }
                  ]
                },
                {
                  "name": "spring.jpa.open-in-view",
                  "value": "true",
                  "isPrimary": true,
                  "configPropsBeanName": null,
                  "description": null,
                  "injectionPoints": null
                }
              ]
            },
            {
              "name": "systemEnvironment",
              "description": "Contains all OS environment variables available to the 'JVM' process and has higher priority than properties from 'application.*'",
              "properties": [
                {
                  "name": "JAVA_HOME",
                  "value": "Java_Liberica_jdk/17.0.16-12/x64",
                  "isPrimary": true,
                  "configPropsBeanName": null,
                  "description": "System Environment Property \\"JAVA_HOME\\"",
                  "injectionPoints": null
                },
                {
                  "name": "logging.path",
                  "value": "pattern",
                  "isPrimary": true,
                  "configPropsBeanName": null,
                  "description": "Location of the log file. For instance, `/var/log`.",
                  "deprecation": {
                      "message": "Deprecated in favor of logging.file.path property.",
                      "level": "ERROR",
                      "replacedBy": "logging.file.path"
                  },
                  "injectionPoints": null
                }
              ]
            },
            {
              "name": "Config resource classpath:actuate/env/",
              "description": "Contains properties from the 'application.*' configuration file loaded from the classpath (optional:classpath:/) and serves as one of the primary Spring Boot configuration sources.",
              "properties": [
                {
                  "name": "com.example.cache.max-size",
                  "value": "1000",
                  "isPrimary": true,
                  "configPropsBeanName": null,
                  "description": null,
                  "injectionPoints": null
                }
              ]
            }
          ]
        }
        """;

        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                String path = request.getPath();
                assert path != null;

                if (path.equals("/" + activeInstanceId + "/actuator/axelix-env")) {
                    return new MockResponse()
                            .setBody(jsonEnvResponse)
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
    void shouldMaskSensitiveValuesForViewer() {
        // given.
        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                return new MockResponse()
                        .setBody(SENSITIVE_FEED_JSON)
                        .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
            }
        });

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/env/feed/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).doesNotContain("original-secret");
        assertThatJson(response.getResponseBody())
                .inPath("propertySources[0].properties[0].findings[0].findingId")
                .isEqualTo("AXLX-1026");
        assertThatJson(response.getResponseBody())
                .inPath("propertySources[0].properties[1].value")
                .isEqualTo("visible");
    }

    @Test
    void shouldReturnJSONEnvironmentFeed() {
        // when.
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/env/feed/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(EXPECTED_ENV_JSON);
        assertSuccessfulCallback(MasterWebEndpoints.ENVIRONMENT_READ, viewer.getActor());
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError when fetching EnvironmentFeed")
    void shouldReturnInternalServerErrorOnEnvFeed() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.create(instanceId));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/env/feed/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance() {
        String instanceId = "unregistered-env-instance";

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/env/feed/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(
                MasterWebEndpoints.ENVIRONMENT_READ, "/api/external/env/feed/00000000-0000-0000-0000-000000000001"));
    }
}
