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
package com.axelixlabs.axelix.master.service.transport;

import java.io.IOException;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.assertj.core.api.ThrowableAssert;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.axelixlabs.axelix.common.domain.http.HttpMethod;
import com.axelixlabs.axelix.common.domain.http.HttpPayload;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoint;
import com.axelixlabs.axelix.master.domain.auth.SecurityContextExecutor;
import com.axelixlabs.axelix.master.domain.http.NoHttpPayload;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.service.InstanceFilters;
import com.axelixlabs.axelix.master.service.auth.StarterAuthenticationTokenProvider;
import com.axelixlabs.axelix.master.service.serde.JacksonMessageDeserializationStrategy;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.auth.StaticTestSecurityContextExecutor;

import static com.axelixlabs.axelix.master.domain.ActuatorEndpoint.of;
import static com.axelixlabs.axelix.master.utils.ContentType.ACTUATOR_RESPONSE_CONTENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Integration tests for {@link DefaultEndpointInvoker}.
 *
 * @author Sergey Cherkasov
 * @author Nikita Kirillov
 */
@SpringBootTest
@Import(DefaultEndpointInvokerTest.DefaultEndpointInvokerTestConfiguration.class)
public class DefaultEndpointInvokerTest {
    private static final String activeInstanceId = UUID.randomUUID().toString();

    public static final ActuatorEndpoint METHOD_INVOKE = of("/axelix-test/invoke", HttpMethod.GET);
    public static final ActuatorEndpoint METHOD_INVOKE_BAD_REQUEST =
            of("/axelix-test/invoke/bad-request", HttpMethod.GET);
    public static final ActuatorEndpoint METHOD_INVOKE_NO_VALUE = of("/axelix-test/invoke-no-value", HttpMethod.POST);
    public static final ActuatorEndpoint METHOD_INVOKE_NO_VALUE_BAD_REQUEST =
            of("/axelix-test/invoke-no-value/bad-request", HttpMethod.POST);

    private static MockWebServer mockWebServer;

    @Autowired
    private InstanceRegistry registry;

    @Autowired
    private EndpointInvoker endpointInvoker;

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
                  "enabled": false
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

                return switch (path) {
                    case "/actuator/axelix-test/invoke" ->
                        new MockResponse()
                                .setBody(jsonResponse)
                                .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);

                    case "/actuator/axelix-test/invoke/bad-request",
                            "/actuator/axelix-test/invoke-no-value/bad-request" ->
                        new MockResponse().setResponseCode(400);

                    case "/actuator/axelix-test/invoke-no-value" -> new MockResponse();

                    default -> new MockResponse().setResponseCode(404);
                };
            }
        });

        registry.register(TestInstanceFactory.withStarterVersion(
                activeInstanceId, "1.3.0", mockWebServer.url("/actuator").toString()));
    }

    @AfterEach
    void cleanup() {
        registry.deRegister(InstanceId.of(activeInstanceId));
    }

    @Test
    void invoke_shouldReturnObject() {
        JsonNode result =
                endpointInvoker.invoke(InstanceId.of(activeInstanceId), METHOD_INVOKE, NoHttpPayload.INSTANCE);

        assertThat(result).isNotNull();
        assertThat(result.isObject()).isTrue();
    }

    @Test
    void invoke_shouldReturnEndpointInvocationException_OnUnavailableInstance() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.withStarterVersion(instanceId, "1.3.0"));

        assertThatThrownBy(
                        () -> endpointInvoker.invoke(InstanceId.of(instanceId), METHOD_INVOKE, NoHttpPayload.INSTANCE))
                .isInstanceOf(EndpointInvocationException.class);
    }

    @Test
    void invoke_shouldReturnEndpointInvocationException_OnUnknownActuatorEndpoint() {
        ThrowableAssert.ThrowingCallable callable = () -> endpointInvoker.invoke(
                InstanceId.of(activeInstanceId), ActuatorEndpoint.of("other", HttpMethod.POST), NoHttpPayload.INSTANCE);

        assertThatThrownBy(callable).isInstanceOf(EndpointInvocationException.class);
    }

    @Test
    void invoke_shouldReturnInstanceNotFoundException() {
        String instanceId = UUID.randomUUID().toString();

        assertThatThrownBy(
                        () -> endpointInvoker.invoke(InstanceId.of(instanceId), METHOD_INVOKE, NoHttpPayload.INSTANCE))
                .isInstanceOf(InstanceNotFoundException.class);
    }

    @Test
    void invoke_shouldReturnBadRequestException_OnNotValidRequest() {
        assertThatThrownBy(() -> endpointInvoker.invoke(
                        InstanceId.of(activeInstanceId), METHOD_INVOKE_BAD_REQUEST, NoHttpPayload.INSTANCE))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void invoke_shouldReturnClassCastException() {
        assertThrows(ClassCastException.class, () -> {
            String result =
                    endpointInvoker.invoke(InstanceId.of(activeInstanceId), METHOD_INVOKE, NoHttpPayload.INSTANCE);
        });
    }

    @Test
    void invokeNoValue_NoException() {
        assertThatNoException()
                .isThrownBy(() -> endpointInvoker.invokeNoValue(
                        InstanceId.of(activeInstanceId), METHOD_INVOKE_NO_VALUE, NoHttpPayload.INSTANCE));
    }

    @Test
    void invokeNoValue_shouldReturnEndpointInvocationException() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.withStarterVersion(instanceId, "1.3.0"));

        assertThatThrownBy(() -> endpointInvoker.invoke(
                        InstanceId.of(instanceId), METHOD_INVOKE_NO_VALUE, NoHttpPayload.INSTANCE))
                .isInstanceOf(EndpointInvocationException.class);
    }

    @Test
    void invokeNoValue_shouldReturnInstanceNotFoundException() {
        String instanceId = UUID.randomUUID().toString();

        assertThatThrownBy(() -> endpointInvoker.invoke(
                        InstanceId.of(instanceId), METHOD_INVOKE_NO_VALUE, NoHttpPayload.INSTANCE))
                .isInstanceOf(InstanceNotFoundException.class);
    }

    @Test
    void invokeNoValue_shouldReturnBadRequestException_OnNotValidRequest() {
        assertThatThrownBy(() -> endpointInvoker.invokeNoValue(
                        InstanceId.of(activeInstanceId), METHOD_INVOKE_NO_VALUE_BAD_REQUEST, NoHttpPayload.INSTANCE))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void invokeNoValueForInstances_shouldInvokeEndpointNoValueForAllInstances() {
        // given.
        RecordingEndpointProber prober = new RecordingEndpointProber(METHOD_INVOKE_NO_VALUE, List.of());
        DefaultEndpointInvoker subject = new DefaultEndpointInvoker(List.of(prober), new InstanceFilters(List.of()));

        // when.
        assertThatNoException()
                .isThrownBy(() -> subject.invokeNoValueForInstances(
                        List.of("first-instance", "second-instance"), METHOD_INVOKE_NO_VALUE, NoHttpPayload.INSTANCE));

        // then.
        assertThat(prober.invokedInstanceIds()).containsExactly("first-instance", "second-instance");
    }

    @Test
    void invokeNoValueForInstances_shouldIgnoreBlankAndDuplicatedInstanceIds() {
        // given.
        RecordingEndpointProber prober = new RecordingEndpointProber(METHOD_INVOKE_NO_VALUE, List.of());
        DefaultEndpointInvoker subject = new DefaultEndpointInvoker(List.of(prober), new InstanceFilters(List.of()));

        // when.
        assertThatNoException()
                .isThrownBy(() -> subject.invokeNoValueForInstances(
                        List.of("first-instance", "", " ", "first-instance", "second-instance", "second-instance"),
                        METHOD_INVOKE_NO_VALUE,
                        NoHttpPayload.INSTANCE));

        // then.
        assertThat(prober.invokedInstanceIds()).containsExactly("first-instance", "second-instance");
    }

    @Test
    void invokeNoValueForInstances_shouldThrowPartiallyUpdatedException_WhenSomeInstancesFail() {
        // given.
        RecordingEndpointProber prober =
                new RecordingEndpointProber(METHOD_INVOKE_NO_VALUE, List.of("failed-instance"));
        DefaultEndpointInvoker subject = new DefaultEndpointInvoker(List.of(prober), new InstanceFilters(List.of()));

        // when.
        ThrowableAssert.ThrowingCallable callable = () -> subject.invokeNoValueForInstances(
                List.of("successful-instance", "failed-instance"), METHOD_INVOKE_NO_VALUE, NoHttpPayload.INSTANCE);

        // then.
        assertThatThrownBy(callable)
                .isInstanceOfSatisfying(
                        PartiallyUpdatedException.class,
                        e -> assertThat(e.failedInstanceIds()).containsExactly("failed-instance"));
        assertThat(prober.invokedInstanceIds()).containsExactly("successful-instance", "failed-instance");
    }

    @Test
    void invokeNoValueForInstances_shouldThrowBadRequestException_WhenAllInstancesFail() {
        // given.
        RecordingEndpointProber prober =
                new RecordingEndpointProber(METHOD_INVOKE_NO_VALUE, List.of("first-instance", "second-instance"));
        DefaultEndpointInvoker subject = new DefaultEndpointInvoker(List.of(prober), new InstanceFilters(List.of()));

        // when.
        ThrowableAssert.ThrowingCallable callable = () -> subject.invokeNoValueForInstances(
                List.of("first-instance", "second-instance"), METHOD_INVOKE_NO_VALUE, NoHttpPayload.INSTANCE);

        // then.
        assertThatThrownBy(callable)
                .isInstanceOfSatisfying(
                        PartiallyUpdatedException.class,
                        e -> assertThat(e.failedInstanceIds()).containsExactly("first-instance", "second-instance"));
        assertThat(prober.invokedInstanceIds()).containsExactly("first-instance", "second-instance");
    }

    @Test
    void invokeNoValueForInstances_shouldThrowEndpointInvocationException_OnUnknownActuatorEndpoint() {
        // given.
        RecordingEndpointProber prober = new RecordingEndpointProber(METHOD_INVOKE_NO_VALUE, List.of());
        DefaultEndpointInvoker subject = new DefaultEndpointInvoker(List.of(prober), new InstanceFilters(List.of()));

        // when.
        ThrowableAssert.ThrowingCallable callable = () ->
                subject.invokeNoValueForInstances(List.of("first-instance"), METHOD_INVOKE, NoHttpPayload.INSTANCE);

        // then.
        assertThatThrownBy(callable).isInstanceOf(EndpointInvocationException.class);
        assertThat(prober.invokedInstanceIds()).isEmpty();
    }

    @TestConfiguration
    static class DefaultEndpointInvokerTestConfiguration {

        @Bean
        @Primary
        public SecurityContextExecutor testSecurityContextExecutor() {
            return new StaticTestSecurityContextExecutor();
        }

        @Bean
        public DiscardingAbstractEndpointProber invokeNoValueMethodEndpointProber(
                InstanceRegistry instanceRegistry,
                StarterAuthenticationTokenProvider tokenProvider,
                HttpClient httpClient) {
            return new DiscardingAbstractEndpointProber(
                    instanceRegistry, METHOD_INVOKE_NO_VALUE, tokenProvider, httpClient);
        }

        @Bean
        public DiscardingAbstractEndpointProber invokeNoValueMethodWithBadRequestEndpointProber(
                InstanceRegistry instanceRegistry,
                StarterAuthenticationTokenProvider tokenProvider,
                HttpClient httpClient) {
            return new DiscardingAbstractEndpointProber(
                    instanceRegistry, METHOD_INVOKE_NO_VALUE_BAD_REQUEST, tokenProvider, httpClient);
        }

        @Bean
        public DefaultEndpointProber<JsonNode> invokeMethodEndpointProber(
                InstanceRegistry instanceRegistry,
                TestJacksonMessageDeserializationStrategy deserializationStrategy,
                StarterAuthenticationTokenProvider tokenProvider,
                HttpClient httpClient) {
            return new DefaultEndpointProber<>(
                    instanceRegistry, deserializationStrategy, tokenProvider, METHOD_INVOKE, httpClient);
        }

        @Bean
        public DefaultEndpointProber<JsonNode> invokeMethodWithBadRequestEndpointProber(
                InstanceRegistry instanceRegistry,
                TestJacksonMessageDeserializationStrategy deserializationStrategy,
                StarterAuthenticationTokenProvider tokenProvider,
                HttpClient httpClient) {
            return new DefaultEndpointProber<>(
                    instanceRegistry, deserializationStrategy, tokenProvider, METHOD_INVOKE_BAD_REQUEST, httpClient);
        }

        @Component
        static class TestJacksonMessageDeserializationStrategy extends JacksonMessageDeserializationStrategy<JsonNode> {

            public TestJacksonMessageDeserializationStrategy(ObjectMapper objectMapper) {
                super(objectMapper);
            }

            @Override
            public @NonNull Class<JsonNode> supported() {
                return JsonNode.class;
            }
        }
    }

    private static class RecordingEndpointProber implements EndpointProber<Object> {

        private final ActuatorEndpoint endpoint;
        private final List<String> failingInstanceIds;
        private final List<String> invokedInstanceIds = new ArrayList<>();

        RecordingEndpointProber(ActuatorEndpoint endpoint, List<String> failingInstanceIds) {
            this.endpoint = endpoint;
            this.failingInstanceIds = failingInstanceIds;
        }

        @Override
        public @NonNull Object invoke(@NonNull InstanceId instanceId, HttpPayload httpPayload)
                throws EndpointInvocationException, BadRequestException, InstanceNotFoundException {
            invokedInstanceIds.add(instanceId.instanceId());

            if (failingInstanceIds.contains(instanceId.instanceId())) {
                throw new InstanceNotFoundException(instanceId);
            }

            return new Object();
        }

        @Override
        public @NonNull Object invoke(@NonNull String baseUrl, HttpPayload httpPayload)
                throws EndpointInvocationException, BadRequestException {
            return new Object();
        }

        @Override
        public @NonNull ActuatorEndpoint supports() {
            return endpoint;
        }

        List<String> invokedInstanceIds() {
            return invokedInstanceIds;
        }
    }
}
