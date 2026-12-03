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
 * Integration tests for {@link LoggersApi}.
 *
 * @author Sergey Cherkasov
 */
public class LoggersApiAllLoggersTest extends AbstractProtectedEndpointTest {

    // language=json
    private static final String EXPECTED_ALL_LOGGERS_JSON = """
            {
              "levels": [
                "OFF",
                "FATAL",
                "ERROR",
                "WARN",
                "INFO",
                "DEBUG",
                "TRACE"
              ],
              "groups": [
                {
                  "name": "test",
                  "configuredLevel": "INFO",
                  "members": [
                    "test.member1",
                    "test.member2"
                  ]
                },
                {
                  "name": "web",
                  "members": [
                    "org.springframework.core.codec",
                    "org.springframework.http",
                    "org.springframework.web",
                    "org.springframework.boot.actuate.endpoint.web",
                    "org.springframework.boot.web.servlet.ServletContextInitializerBeans"
                  ]
                },
                {
                  "name": "sql",
                  "members": [
                    "org.springframework.jdbc.core",
                    "org.hibernate.SQL",
                    "org.jooq.tools.LoggerListener"
                  ]
                }
              ],
              "loggers": [
                {
                  "name": "ROOT",
                  "configuredLevel": "INFO",
                  "effectiveLevel": "INFO"
                },
                {
                  "name": "com.example",
                  "configuredLevel": "DEBUG",
                  "effectiveLevel": "DEBUG"
                },
                {
                  "name": "com.example.two",
                  "effectiveLevel": "INFO"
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
           "levels": [ "OFF", "FATAL", "ERROR", "WARN", "INFO", "DEBUG", "TRACE" ],
           "groups": [
             {
               "name": "test",
               "configuredLevel": "INFO",
               "members": [ "test.member1", "test.member2" ]
             },
             {
               "name": "web",
               "members": [
                 "org.springframework.core.codec",
                 "org.springframework.http",
                 "org.springframework.web",
                 "org.springframework.boot.actuate.endpoint.web",
                 "org.springframework.boot.web.servlet.ServletContextInitializerBeans"
               ]
             },
             {
               "name": "sql",
               "members": [
                 "org.springframework.jdbc.core",
                 "org.hibernate.SQL",
                 "org.jooq.tools.LoggerListener"
               ]
             }
           ],
           "loggers": [
             {
               "name": "ROOT",
               "configuredLevel": "INFO",
               "effectiveLevel": "INFO"
             },
             {
               "name": "com.example",
               "configuredLevel": "DEBUG",
               "effectiveLevel": "DEBUG"
             },
             {
               "name": "com.example.two",
               "effectiveLevel": "INFO"
             }
           ]
         }
        """;

        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                String path = request.getPath();
                assert path != null;

                if (path.equals("/" + activeInstanceId + "/axelix-loggers")) {
                    return new MockResponse()
                            .setBody(jsonResponse)
                            .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                } else {
                    return new MockResponse().setResponseCode(404);
                }
            }
        });

        registry.register(TestInstanceFactory.create(
                activeInstanceId, mockWebServer.url(activeInstanceId).toString()));
    }

    @AfterEach
    void cleanup() {
        registry.deRegister(InstanceId.of(activeInstanceId));
    }

    @Test
    void shouldReturnJSONAllLoggers() {
        // when
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();

        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/loggers/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(EXPECTED_ALL_LOGGERS_JSON);
        assertSuccessfulCallback(MasterWebEndpoints.LOGGERS_READ, viewer.getActor());
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerError_OnAllLoggers() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.create(instanceId));

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/loggers/{instanceId}", instanceId)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance_OnAllLoggers() {
        String instanceId = UUID.randomUUID().toString();

        // when.
        EntityExchangeResult<String> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/loggers/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(
                MasterWebEndpoints.LOGGERS_READ, "/api/external/loggers/00000000-0000-0000-0000-000000000001"));
    }
}
