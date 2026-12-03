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
package com.axelixlabs.axelix.master.api.external.endpoint.instance.caches;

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

import com.axelixlabs.axelix.common.contract.caches.CachesFeed;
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
 * Integration tests of {@link }.
 *
 * @author Sergey Cherkasov
 */
public class CachesReadApiTest extends AbstractProtectedEndpointTest {

    private static final String activeInstanceId = UUID.randomUUID().toString();
    private static final String activeInstanceIdEmptyCaches = UUID.randomUUID().toString();

    // language=json
    private static final String EXPECTED_ALL_CACHES_JSON = """
    {
      "cacheManagers": [
        {
          "name": "anotherCacheManager",
          "caches": [
            {
              "name": "countries",
              "target": "java.util.concurrent.ConcurrentHashMap",
              "hitsCount" : 15,
              "missesCount" : 2,
              "estimatedEntrySize": 10,
              "enabled" : true
            }
          ]
        },
        {
          "name": "cacheManager",
          "caches": [
            {
              "name": "cities",
              "target": "java.util.concurrent.ConcurrentHashMap",
              "hitsCount" : 25,
              "missesCount" : 5,
              "estimatedEntrySize": 6,
              "enabled" : false
            },
            {
              "name": "countries",
              "target": "java.util.concurrent.ConcurrentHashMap",
              "hitsCount" : 35,
              "missesCount" : 5,
              "estimatedEntrySize": 10,
              "enabled" : true
            }
          ]
        }
      ]
    }
    """;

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
        String jsonResponseAllCaches = """
        {
          "cacheManagers" : [
            {
              "name": "anotherCacheManager",
              "caches": [
                {
                  "name": "countries",
                  "target" : "java.util.concurrent.ConcurrentHashMap",
                  "hitsCount" : 15,
                  "missesCount" : 2,
                  "estimatedEntrySize": 10,
                  "enabled": true
                }
              ]
            },
            {
            "name": "cacheManager",
              "caches": [
                {
                  "name": "cities",
                  "target" : "java.util.concurrent.ConcurrentHashMap",
                  "hitsCount" : 25,
                  "missesCount" : 5,
                  "estimatedEntrySize": 6,
                  "enabled": false
                },
                {
                  "name": "countries",
                  "target" : "java.util.concurrent.ConcurrentHashMap",
                  "hitsCount" : 35,
                  "missesCount" : 5,
                  "estimatedEntrySize": 10,
                  "enabled": true
                }
              ]
            }
          ]
        }
        """;

        // language=json
        String jsonResponseSingleCache = """
        {
          "target" : "java.util.concurrent.ConcurrentHashMap",
          "name" : "cities",
          "cacheManager" : "cacheManager"
        }
        """;

        // language=json
        String jsonResponseEmptyCaches = """
        {
          "cacheManagers" : []
        }
        """;

        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                String path = request.getPath();
                assert path != null;

                if (path.equals("/" + activeInstanceId + "/actuator/axelix-caches")) {
                    return new MockResponse()
                            .setBody(jsonResponseAllCaches)
                            .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                }
                if (path.equals("/" + activeInstanceId + "/actuator/axelix-caches/cacheManager/cities")) {
                    return new MockResponse()
                            .setBody(jsonResponseSingleCache)
                            .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                } else if (path.equals("/" + activeInstanceIdEmptyCaches + "/actuator/axelix-caches")) {
                    return new MockResponse()
                            .setBody(jsonResponseEmptyCaches)
                            .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                } else {
                    return new MockResponse().setResponseCode(404);
                }
            }
        });

        registry.register(
                TestInstanceFactory.create(activeInstanceId, mockWebServer.url(activeInstanceId) + "/actuator"));
        registry.register(TestInstanceFactory.create(
                activeInstanceIdEmptyCaches, mockWebServer.url(activeInstanceIdEmptyCaches) + "/actuator"));
    }

    @AfterEach
    void cleanup() {
        registry.deRegister(InstanceId.of(activeInstanceId));
        registry.deRegister(InstanceId.of(activeInstanceIdEmptyCaches));
    }

    @Test
    void shouldReturnJSONAllCachesResponse() {
        // when
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/caches/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(EXPECTED_ALL_CACHES_JSON);
        assertSuccessfulCallback(MasterWebEndpoints.CACHES_READ, viewer.getActor());
    }

    @Test
    void shouldReturnJSONCacheProfileResponse() {
        String requestedCacheName = "cities";
        String requestedCacheManagerName = "cacheManager";

        // language=json
        String expectedResponseFromMaster = """
        {
          "name": "%s",
          "target": "java.util.concurrent.ConcurrentHashMap",
          "cacheManager": "%s"
        }
        """.formatted(requestedCacheName, requestedCacheManagerName);

        // when.
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri(
                        "/api/external/caches/{instanceId}/cache/{cacheName}?cacheManager=" + requestedCacheManagerName,
                        activeInstanceId,
                        requestedCacheName)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(expectedResponseFromMaster);
        assertSuccessfulCallback(MasterWebEndpoints.CACHE_READ_ONE, viewer.getActor());
    }

    @Test
    void shouldHandleEmptyCacheManagersResponse() {
        // language=json
        String expectedEmptyCaches = """
            {
              "cacheManagers": []
            }
            """;

        // when
        IdentityAwareRestTestClient viewer = restTemplate.asViewer();
        EntityExchangeResult<CachesFeed> response = viewer.get()
                .uri("/api/external/caches/{instanceId}", activeInstanceIdEmptyCaches)
                .exchange()
                .returnResult(CachesFeed.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(expectedEmptyCaches);
        assertSuccessfulCallback(MasterWebEndpoints.CACHES_READ, viewer.getActor());
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerErrorCachesResponse() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.create(instanceId));

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/caches/{instanceId}", instanceId)
                .exchange()
                .returnResult(Void.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstanceCachesResponse() {
        String instanceId = "unregistered-caches-instance";

        // when.
        EntityExchangeResult<String> response = restTemplate
                .asViewer()
                .get()
                .uri("/api/external/caches/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerErrorCacheProfileResponse() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.create(instanceId));
        String cacheName = "cities";

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .asViewer()
                .get()
                .uri(
                        "/api/external/caches/{instanceId}/cache/{cacheName}?cacheManager=cacheManager",
                        instanceId,
                        cacheName)
                .exchange()
                .returnResult(Void.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstanceCacheProfileResponse() {
        String instanceId = "unregistered-single-caches-instance";
        String cacheName = "cities";

        // when.
        EntityExchangeResult<String> response = restTemplate
                .asViewer()
                .get()
                .uri(
                        "/api/external/caches/{instanceId}/cache/{cacheName}?cacheManager=cacheManager",
                        instanceId,
                        cacheName)
                .exchange()
                .returnResult(String.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.CACHES_READ, "/api/external/caches/00000000-0000-0000-0000-000000000001"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.CACHE_READ_ONE,
                        "/api/external/caches/00000000-0000-0000-0000-000000000001/cache/cities?cacheManager=cacheManager"));
    }
}
