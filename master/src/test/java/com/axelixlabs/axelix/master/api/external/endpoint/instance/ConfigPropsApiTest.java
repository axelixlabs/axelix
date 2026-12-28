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
import static net.javacrumbs.jsonunit.core.Option.TREATING_NULL_AS_ABSENT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link ConfigPropsApi}.
 *
 * @author Sergey Cherkasov
 */
public class ConfigPropsApiTest extends AbstractProtectedEndpointTest {
    // language=json
    private static final String SENSITIVE_FEED_JSON = """
            {
              "beans": [{
                "beanName": "test",
                "prefix": "app",
                "properties": [
                  {"key": "secret", "value": "original-secret", "sensitive": true},
                  {"key": "public", "value": "visible", "sensitive": false}
                ]
              }]
            }
            """;

    // language=json
    private static final String EXPECTED_BEANS_FEED_JSON = """
            {
          "beans": [
            {
              "beanName": "org.springframework.boot.actuate.autoconfigure.endpoint.web.CorsEndpointProperties",
              "prefix": "management.endpoints.web.cors",
              "properties": [
                { "key": "allowedOrigins", "value": null, "findings": [] },
                { "key": "maxAge", "value": "PT30M", "findings": [] },
                { "key": "exposedHeaders", "value": null, "findings": [] },
                { "key": "allowedOriginPatterns", "value": null, "findings": [] },
                { "key": "allowedHeaders", "value": null, "findings": [] },
                { "key": "allowedMethods", "value": null, "findings": [] }
              ]
            },
            {
              "beanName": "org.springframework.boot.actuate.autoconfigure.endpoint.web.CorsEndpointProperties",
              "prefix": "management.endpoints.web.cors",
              "properties": [
                { "key": "allowedOrigins", "value": null, "findings": [] },
                { "key": "maxAge", "value": "PT30M", "findings": [] },
                { "key": "exposedHeaders", "value": null, "findings": [] },
                { "key": "allowedOriginPatterns", "value": null, "findings": [] },
                { "key": "allowedHeaders", "value": null, "findings": [] },
                { "key": "allowedMethods", "value": null, "findings": [] }
              ]
            },
            {
              "beanName": "org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointProperties",
              "prefix": "management.endpoints.web",
              "properties": [
                { "key": "pathMapping", "value": null, "findings": [] },
                {
                  "key": "exposure.include[0]",
                  "value": "*",
                  "findings": [
                    {
                      "findingId": "AXLX-1017",
                      "category": "CONFIGURATION",
                      "title": "Actuator HTTP exposure includes all endpoints",
                      "concern": "SECURITY",
                      "severity": 4,
                      "rationale": "The wildcard includes every enabled web endpoint unless explicitly excluded. Callers with access can retrieve sensitive data such as heap dumps, environment properties, or configuration values."
                    }
                  ]
                },
                { "key": "exposure.exclude", "value": null, "findings": [] },
                { "key": "basePath", "value": "/actuator", "findings": [] },
                { "key": "discovery.enabled", "value": "true", "findings": [] }
              ]
            },
            {
              "beanName": "org.springframework.boot.autoconfigure.web.WebProperties",
              "prefix": "spring.web",
              "properties": [
                { "key": "localeResolver", "value": "ACCEPT_HEADER", "findings": [] },
                { "key": "resources.staticLocations[0]", "value": "classpath:/META-INF/resources/", "findings": [] },
                { "key": "resources.staticLocations[1]", "value": "classpath:/resources/", "findings": [] },
                { "key": "resources.staticLocations[2]", "value": "classpath:/static/", "findings": [] },
                { "key": "resources.staticLocations[3]", "value": "classpath:/public/", "findings": [] },
                { "key": "resources.addMappings", "value": "true", "findings": [] },
                { "key": "resources.chain.cache", "value": "true", "findings": [] },
                { "key": "resources.chain.compressed", "value": "false", "findings": [] },
                { "key": "resources.chain.strategy.fixed.enabled", "value": "false", "findings": [] },
                { "key": "resources.chain.strategy.fixed.paths[0]", "value": "/**", "findings": [] },
                { "key": "resources.chain.strategy.content.enabled", "value": "false", "findings": [] },
                { "key": "resources.chain.strategy.content.paths[0]", "value": "/**", "findings": [] },
                { "key": "resources.cache.cachecontrol", "value": null, "findings": [] },
                { "key": "resources.cache.useLastModified", "value": "true", "findings": [] }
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
        String jsonBeansFeedResponse = """
              {
            "beans": [
              {
                "beanName": "org.springframework.boot.actuate.autoconfigure.endpoint.web.CorsEndpointProperties",
                "prefix": "management.endpoints.web.cors",
                "properties": [
                  { "key": "allowedOrigins", "value": null },
                  { "key": "maxAge", "value": "PT30M" },
                  { "key": "exposedHeaders", "value": null },
                  { "key": "allowedOriginPatterns", "value": null },
                  { "key": "allowedHeaders", "value": null },
                  { "key": "allowedMethods", "value": null }
                ]
              },
              {
                "beanName": "org.springframework.boot.actuate.autoconfigure.endpoint.web.CorsEndpointProperties",
                "prefix": "management.endpoints.web.cors",
                "properties": [
                  { "key": "allowedOrigins", "value": null },
                  { "key": "maxAge", "value": "PT30M" },
                  { "key": "exposedHeaders", "value": null },
                  { "key": "allowedOriginPatterns", "value": null },
                  { "key": "allowedHeaders", "value": null },
                  { "key": "allowedMethods", "value": null }
                ]
              },
              {
                "beanName": "org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointProperties",
                "prefix": "management.endpoints.web",
                "properties": [
                  { "key": "pathMapping", "value": null },
                  { "key": "exposure.include[0]", "value": "*" },
                  { "key": "exposure.exclude", "value": null },
                  { "key": "basePath", "value": "/actuator" },
                  { "key": "discovery.enabled", "value": "true" }
                ]
              },
              {
                "beanName": "org.springframework.boot.autoconfigure.web.WebProperties",
                "prefix": "spring.web",
                "properties": [
                  { "key": "localeResolver", "value": "ACCEPT_HEADER" },
                  { "key": "resources.staticLocations[0]", "value": "classpath:/META-INF/resources/" },
                  { "key": "resources.staticLocations[1]", "value": "classpath:/resources/" },
                  { "key": "resources.staticLocations[2]", "value": "classpath:/static/" },
                  { "key": "resources.staticLocations[3]", "value": "classpath:/public/" },
                  { "key": "resources.addMappings", "value": "true" },
                  { "key": "resources.chain.cache", "value": "true" },
                  { "key": "resources.chain.compressed", "value": "false" },
                  { "key": "resources.chain.strategy.fixed.enabled", "value": "false" },
                  { "key": "resources.chain.strategy.fixed.paths[0]", "value": "/**" },
                  { "key": "resources.chain.strategy.content.enabled", "value": "false" },
                  { "key": "resources.chain.strategy.content.paths[0]", "value": "/**" },
                  { "key": "resources.cache.cachecontrol", "value": null },
                  { "key": "resources.cache.useLastModified", "value": "true" }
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

                if (path.equals("/" + activeInstanceId + "/actuator/axelix-configprops")) {
                    return new MockResponse()
                            .setBody(jsonBeansFeedResponse)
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
                .uri("/api/external/configprops/feed/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).doesNotContain("original-secret");
        assertThatJson(response.getResponseBody())
                .inPath("beans[0].properties[1].value")
                .isEqualTo("visible");
    }

    @Test
    void shouldReturnJSONConfigPropsFeed() {
        // when.
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/configprops/feed/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody())
                .when(IGNORING_ARRAY_ORDER, TREATING_NULL_AS_ABSENT)
                .isEqualTo(EXPECTED_BEANS_FEED_JSON);
        assertSuccessfulCallback(MasterWebEndpoints.CONFIG_PROPS_READ, viewer.getActor());
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError when calling beans feed")
    void shouldReturnInternalServerErrorOnConfigpropsFeed() {
        // when.
        String instanceId = UUID.randomUUID().toString();

        registry.register(TestInstanceFactory.create(instanceId));

        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/configprops/feed/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance() {
        // when.
        String instanceId = UUID.randomUUID().toString();

        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/configprops/feed/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(
                MasterWebEndpoints.CONFIG_PROPS_READ,
                "/api/external/configprops/feed/00000000-0000-0000-0000-000000000001"));
    }
}
