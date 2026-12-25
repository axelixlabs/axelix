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
package com.axelixlabs.axelix.master.filter.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.axelixlabs.axelix.master.autoconfiguration.mcp.McpAutoConfiguration;
import com.axelixlabs.axelix.master.domain.iam.UserEntity;
import com.axelixlabs.axelix.master.exception.auth.OidcTokenExchangeException;
import com.axelixlabs.axelix.master.mcp.McpEndpoint;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;
import com.axelixlabs.axelix.master.repository.InstanceRepository;
import com.axelixlabs.axelix.master.repository.RoleRepository;
import com.axelixlabs.axelix.master.repository.UserRepository;
import com.axelixlabs.axelix.master.service.auth.basic.SuperAdminUserAuthenticator;
import com.axelixlabs.axelix.master.service.auth.oauth.OidcClient;
import com.axelixlabs.axelix.master.service.auth.oauth.OidcSubjectHash;
import com.axelixlabs.axelix.master.service.auth.oauth.UserInfoJsonAccessor;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.state.auth.UserService;
import com.axelixlabs.axelix.master.testfixtures.TestRoles;
import com.axelixlabs.axelix.master.utils.CapturingIamMcpInterceptor;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;

import static com.axelixlabs.axelix.master.utils.ContentType.ACTUATOR_RESPONSE_CONTENT_TYPE;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.of;
import static org.mockito.Mockito.when;

/**
 * Integration tests for {@link McpAuthorizationFilter}.
 *
 * @author Mikhail Polivakha
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({McpAutoConfiguration.class, CapturingIamMcpInterceptor.class})
abstract class AbstractMcpAuthorizationFilterTest {

    private static final String MCP_PROTOCOL_VERSION_HEADER = "MCP-Protocol-Version";

    private static final String MCP_SESSION_ID_HEADER = "mcp-session-id";

    private static final String MCP_PROTOCOL_VERSION = "2024-11-05";

    private static MockWebServer mockWebServer;

    @Autowired
    protected InstanceRegistry instanceRegistry;

    @LocalServerPort
    protected int port;

    protected RestTestClient restTestClient;

    @Autowired
    protected InstanceRepository instanceRepository;

    @Autowired
    protected UserService userService;

    @Autowired
    protected RoleRepository roleRepository;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected McpServerStreamableHttpProperties mcpProperties;

    @Autowired
    protected CapturingIamMcpInterceptor capturingIamMcpInterceptor;

    @BeforeAll
    static void startMockWebServer() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();
    }

    @AfterAll
    static void stopMockWebServer() throws IOException {
        mockWebServer.shutdown();
    }

    @BeforeEach
    void setUpRestClient() {
        capturingIamMcpInterceptor.reset();
        instanceRepository.deleteAll();
        List<String> ids = userRepository.findAll().stream().map(UserEntity::id).toList();

        if (!ids.isEmpty()) {
            userService.deleteByIds(ids);
        }
        this.restTestClient = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @AfterEach
    void tearDown() {
        capturingIamMcpInterceptor.reset();
    }

    protected void registerInstanceForBeansTool(String activeInstanceId) {
        // language=json
        String beansResponse = """
            {
              "beans": [
                {
                  "beanName": "testBean"
                }
              ]
            }
            """;

        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                String path = request.getPath();

                if (path != null && path.equals("/" + activeInstanceId + "/actuator/axelix-beans")) {
                    return new MockResponse()
                            .setResponseCode(200)
                            .setBody(beansResponse)
                            .addHeader(HttpHeaders.CONTENT_TYPE, ACTUATOR_RESPONSE_CONTENT_TYPE);
                }

                return new MockResponse().setResponseCode(404);
            }
        });

        instanceRegistry.register(
                TestInstanceFactory.create(activeInstanceId, mockWebServer.url(activeInstanceId) + "/actuator"));
    }

    @TestPropertySource(
            properties = {
                "axelix.master.mcp-server.enabled=true",
                "axelix.master.auth.options.local.enabled=true",
                "axelix.master.auth.options.super-admin.credentials.username=admin",
                "axelix.master.auth.options.super-admin.credentials.password=admin",
            })
    static class BasicAuthTest extends AbstractMcpAuthorizationFilterTest {

        @Test
        void shouldAuthenticateAsSuperAdminAndProxyMcpToolCallEndToEnd() {
            String activeInstanceId = UUID.randomUUID().toString();

            // given.
            registerInstanceForBeansTool(activeInstanceId);
            HttpHeaders headers = commonMcpHeaders();

            // and.
            String username = "admin";
            String password = "admin";

            // and.
            headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basicCredentials(username, password));
            String mcpSessionId = initializeMcpSession(restTestClient, headers, mcpProperties);
            headers.set(MCP_SESSION_ID_HEADER, mcpSessionId);

            // when.
            EntityExchangeResult<String> response = postMcp(buildToolsCallRequest(activeInstanceId), headers);

            // then.
            assertSuccessfulToolCallResponse(response);
            assertSuccessfulLogin(McpEndpoints.BEANS_FEED, SuperAdminUserAuthenticator.SUPER_ADMIN_USER_ID);
        }

        @Test
        void shouldAuthenticateAsDatabaseUserAndProxyMcpToolCallEndToEnd() {
            // given.
            String activeInstanceId = UUID.randomUUID().toString();
            String username = "test-user";
            String password = "test-password";

            userService.createLocal(
                    username,
                    null,
                    null,
                    "test-email@example.com",
                    password,
                    Set.of(roleRepository.findIdByName(TestRoles.VIEWER.name()).orElseThrow()));
            String userId =
                    userService.findUserByUsername(username).orElseThrow().id();

            // and.
            registerInstanceForBeansTool(activeInstanceId);
            HttpHeaders headers = commonMcpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basicCredentials(username, password));
            String mcpSessionId = initializeMcpSession(restTestClient, headers, mcpProperties);
            headers.set(MCP_SESSION_ID_HEADER, mcpSessionId);

            // when.
            EntityExchangeResult<String> response = postMcp(buildToolsCallRequest(activeInstanceId), headers);

            // then.
            assertSuccessfulToolCallResponse(response);
            assertSuccessfulLogin(McpEndpoints.BEANS_FEED, userId);
        }

        @ParameterizedTest
        @MethodSource("typicalMcpRequestsWithExpectedEndpoint")
        void shouldReturnUnauthorizedWhenAuthorizationHeaderIsMissing(String request, McpEndpoint expectedEndpoint) {
            // given.
            HttpHeaders headers = commonMcpHeaders();

            // when.
            EntityExchangeResult<String> response = postMcp(request, headers);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertAuthenticationFailure(expectedEndpoint);
        }

        @ParameterizedTest
        @MethodSource("typicalMcpRequests")
        void shouldReturnUnauthorizedWhenBasicCredentialsAreInvalid(String request) {
            // given.
            HttpHeaders headers = commonMcpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basicCredentials("admin", "wrong-password"));

            // when.
            EntityExchangeResult<String> response = postMcp(request, headers);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "clearAllCaches",
                    "executeScheduledTask",
                    "deleteQuartzJobExecutionHistory",
                    "executeQuartzJob",
                    "executeQuartzTrigger",
                    "pauseQuartzJob",
                    "resumeQuartzJob",
                    "pauseQuartzTrigger",
                    "resumeQuartzTrigger",
                    "modifyQuartzTriggerCronExpression",
                    "modifyQuartzTriggerInterval"
                })
        void shouldReturnForbiddenWhenUserIsNotAuthorizedForEndpoint(String toolName) {
            // given.
            String activeInstanceId = UUID.randomUUID().toString();
            String username = "viewer-user";
            String password = "viewer-password";
            userService.createLocal(
                    username,
                    null,
                    null,
                    username + "@example.com",
                    password,
                    Set.of(roleRepository.findIdByName(TestRoles.VIEWER.name()).orElseThrow()));

            HttpHeaders headers = commonMcpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basicCredentials(username, password));

            // when.
            EntityExchangeResult<String> response = postMcp(buildToolsCallRequest(activeInstanceId, toolName), headers);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        void shouldReturnOkWhenViewerIsTryingToListMcpEndpoints() {
            // given.
            String username = "viewer-user";
            String password = "viewer-password";
            userService.createLocal(
                    username,
                    null,
                    null,
                    username + "@example.com",
                    password,
                    Set.of(roleRepository.findIdByName(TestRoles.VIEWER.name()).orElseThrow()));

            HttpHeaders headers = commonMcpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basicCredentials(username, password));

            // when.
            EntityExchangeResult<String> response = postMcp(buildInitializeRequest(), headers);

            // then.
            assertSuccessfulInitializeResponse(response);
        }
    }

    @TestPropertySource(
            properties = {
                "axelix.master.mcp-server.enabled=true",
                "axelix.master.auth.options.oauth2.enabled=true",
                "axelix.master.auth.options.oauth2.issuer-uri=http://localhost:8999",
                "axelix.master.auth.options.oauth2.client-id=test-client-id",
                "axelix.master.auth.options.oauth2.client-secret=test-client-secret",
                "axelix.master.auth.options.oauth2.base-url=http://localhost:8080"
            })
    static class BearerAuthTest extends AbstractMcpAuthorizationFilterTest {

        @ParameterizedTest
        @ValueSource(strings = {"GET", "DELETE", "POST"})
        void shouldAdvertiseOAuthForTransportRequestWithoutBody(String method) {
            // given.
            HttpHeaders headers = commonMcpHeaders();

            // when.
            EntityExchangeResult<String> response = restTestClient
                    .method(HttpMethod.valueOf(method))
                    .uri(mcpProperties.getMcpEndpoint())
                    .headers(h -> h.addAll(headers))
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getResponseHeaders().getFirst(McpAuthorizationFilter.WWW_AUTHENTICATE_OAUTH2_HEADER))
                    .isEqualTo(
                            "Bearer resource_metadata=\"http://localhost:8080/api/external/mcp-oauth2/.well-known/oauth-protected-resource\"");
        }

        @ParameterizedTest
        @ValueSource(strings = {"Bearer expired-token", "Digest unsupported"})
        void shouldAdvertiseOAuthForBlankPostWithInvalidAuthorization(String authorization) {
            // given.
            when(oidcClient.validateAccessTokenAndExtractUserInfo("expired-token"))
                    .thenThrow(new OidcTokenExchangeException("Expired token"));
            HttpHeaders headers = commonMcpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, authorization);

            // when.
            EntityExchangeResult<String> response = postMcp(" ", headers);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getResponseHeaders().getFirst(McpAuthorizationFilter.WWW_AUTHENTICATE_OAUTH2_HEADER))
                    .isEqualTo(
                            "Bearer resource_metadata=\"http://localhost:8080/api/external/mcp-oauth2/.well-known/oauth-protected-resource\"");
        }

        private static final String OIDC_ISSUER_URI = "http://localhost:8999";
        private static final String OIDC_SUBJECT = "ai-agent-user";

        @MockitoBean
        private OidcClient oidcClient;

        @MockitoBean
        private UserInfoJsonAccessor userInfoJsonAccessor;

        // Mirrors the user the web-UI OAuth2 callback would have persisted, so the MCP handler can correlate the
        // AI agent with that same account via its stable OIDC subject hash. Returns the stable id assigned on
        // provisioning - the exact id the recorded MCP actor must carry.
        private String persistOidcAgentUser() {
            return userService.createFromOidc(
                    OIDC_SUBJECT,
                    null,
                    null,
                    null,
                    OidcSubjectHash.of(OIDC_ISSUER_URI, OIDC_SUBJECT),
                    TestRoles.VIEWER.name());
        }

        @Test
        void shouldAuthenticateAndProxyMcpToolCallEndToEnd() {
            String activeInstanceId = UUID.randomUUID().toString();
            String token = "editor-access-token";
            String userInfoJson = "someJson";

            // given.
            String provisionedUserId = persistOidcAgentUser();
            registerInstanceForBeansTool(activeInstanceId);
            when(oidcClient.validateAccessTokenAndExtractUserInfo(token)).thenReturn(userInfoJson);
            when(userInfoJsonAccessor.extractRole(userInfoJson)).thenReturn(TestRoles.VIEWER);
            when(userInfoJsonAccessor.extractSubject(userInfoJson)).thenReturn(OIDC_SUBJECT);
            HttpHeaders headers = bearerAuthHeaders(token);
            String mcpSessionId = initializeMcpSession(restTestClient, headers, mcpProperties);
            headers.set(MCP_SESSION_ID_HEADER, mcpSessionId);

            // when.
            EntityExchangeResult<String> response = postMcp(buildToolsCallRequest(activeInstanceId), headers);

            // then.
            assertSuccessfulToolCallResponse(response);
            // The agent must be recorded as the very same account the web UI provisioned, not the raw OIDC subject.
            assertSuccessfulLogin(McpEndpoints.BEANS_FEED, provisionedUserId);
        }

        @Test
        void shouldReturnOkWhenViewerIsTryingToListMcpEndpoints() {
            // given.
            String token = "viewer-access-token";
            String userInfoJson = "someJson";

            persistOidcAgentUser();
            when(oidcClient.validateAccessTokenAndExtractUserInfo(token)).thenReturn(userInfoJson);
            when(userInfoJsonAccessor.extractRole(userInfoJson)).thenReturn(TestRoles.VIEWER);
            when(userInfoJsonAccessor.extractSubject(userInfoJson)).thenReturn(OIDC_SUBJECT);
            HttpHeaders headers = bearerAuthHeaders(token);

            // when.
            EntityExchangeResult<String> response = postMcp(buildInitializeRequest(), headers);

            // then.
            assertSuccessfulInitializeResponse(response);
        }

        @ParameterizedTest
        @MethodSource("typicalMcpRequests")
        void shouldReturnUnauthorizedWhenAuthorizationHeaderIsMissing(String request) {
            // given.
            HttpHeaders headers = commonMcpHeaders();

            // when.
            EntityExchangeResult<String> response = postMcp(request, headers);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getResponseHeaders().get(McpAuthorizationFilter.WWW_AUTHENTICATE_OAUTH2_HEADER))
                    .hasSize(1)
                    .first()
                    .isEqualTo(
                            "Bearer resource_metadata=\"http://localhost:8080/api/external/mcp-oauth2/.well-known/oauth-protected-resource\"");
        }

        @ParameterizedTest
        @MethodSource("typicalMcpRequests")
        void shouldReturnUnauthorizedWhenBearerTokenIsInvalid(String request) {
            // given.
            String token = "malformed-token";
            when(oidcClient.validateAccessTokenAndExtractUserInfo(token))
                    .thenThrow(new OidcTokenExchangeException("Malformed token"));
            HttpHeaders headers = bearerAuthHeaders(token);

            // when.
            EntityExchangeResult<String> response = postMcp(request, headers);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getResponseHeaders().get(McpAuthorizationFilter.WWW_AUTHENTICATE_OAUTH2_HEADER))
                    .hasSize(1)
                    .first()
                    .isEqualTo(
                            "Bearer resource_metadata=\"http://localhost:8080/api/external/mcp-oauth2/.well-known/oauth-protected-resource\"");
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "clearAllCaches",
                    "executeScheduledTask",
                    "deleteQuartzJobExecutionHistory",
                    "executeQuartzJob",
                    "executeQuartzTrigger",
                    "pauseQuartzJob",
                    "resumeQuartzJob",
                    "pauseQuartzTrigger",
                    "resumeQuartzTrigger",
                    "modifyQuartzTriggerCronExpression",
                    "modifyQuartzTriggerInterval"
                })
        void shouldReturnForbiddenWhenUserIsNotAuthorizedForEndpoint(String toolName) {
            // given.
            String activeInstanceId = UUID.randomUUID().toString();
            String token = "viewer-access-token";
            String userInfoJson = "someJson";

            persistOidcAgentUser();
            when(oidcClient.validateAccessTokenAndExtractUserInfo(token)).thenReturn(userInfoJson);
            when(userInfoJsonAccessor.extractRole(userInfoJson)).thenReturn(TestRoles.VIEWER);
            when(userInfoJsonAccessor.extractSubject(userInfoJson)).thenReturn(OIDC_SUBJECT);
            HttpHeaders headers = bearerAuthHeaders(token);

            // when.
            EntityExchangeResult<String> response = postMcp(buildToolsCallRequest(activeInstanceId, toolName), headers);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        private HttpHeaders bearerAuthHeaders(String token) {
            HttpHeaders headers = commonMcpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return headers;
        }
    }

    protected EntityExchangeResult<String> postMcp(String body, HttpHeaders headers) {
        return restTestClient
                .post()
                .uri(mcpProperties.getMcpEndpoint())
                .headers(h -> h.addAll(headers))
                .body(body)
                .exchange()
                .returnResult(String.class);
    }

    static void assertSuccessfulInitializeResponse(EntityExchangeResult<String> response) {
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(
                        // language=json
                        """
                {
                  "jsonrpc" : "2.0",
                  "id" : 999,
                  "result" : {
                    "protocolVersion" : "%s",
                    "capabilities" : {
                      "completions" : { },
                      "logging" : { },
                      "prompts" : {
                        "listChanged" : true
                      },
                      "resources" : {
                        "subscribe" : false,
                        "listChanged" : true
                      },
                      "tools" : {
                        "listChanged" : true
                      }
                    },
                    "serverInfo" : {
                      "name" : "axelix-mcp-server",
                      "version" : "1.0.0"
                    }
                  }
                }
                """.formatted(MCP_PROTOCOL_VERSION))
                .isEqualTo(response.getResponseBody());
    }

    void assertSuccessfulLogin(McpEndpoint mcpEndpoint, String userId) {
        assertThat(capturingIamMcpInterceptor.accessDeniedEndpoint()).isNull();
        assertThat(capturingIamMcpInterceptor.authenticationFailureEndpoint()).isNull();
        assertThat(capturingIamMcpInterceptor.successfulEndpoint()).isEqualTo(mcpEndpoint);
        assertThat(capturingIamMcpInterceptor.actor().getId()).isEqualTo(userId);
    }

    void assertAuthenticationFailure(McpEndpoint mcpEndpoint) {
        assertThat(capturingIamMcpInterceptor.accessDeniedEndpoint()).isNull();
        assertThat(capturingIamMcpInterceptor.authenticationFailureEndpoint()).isEqualTo(mcpEndpoint);
        assertThat(capturingIamMcpInterceptor.successfulEndpoint()).isNull();
    }

    static void assertSuccessfulToolCallResponse(EntityExchangeResult<String> response) {
        String sseData = parseSseData(response.getResponseBody());

        assertThat(response.getStatus().is2xxSuccessful()).isTrue();
        assertThatJson(sseData)
                .isEqualTo(
                        // language=json
                        """
                {
                  "jsonrpc" : "2.0",
                  "id" : 1,
                  "result" : {
                    "content" : [ {
                      "type" : "text",
                      "text" : "{\\n  \\"beans\\": [\\n    {\\n      \\"beanName\\": \\"testBean\\"\\n    }\\n  ]\\n}\\n"
                    } ],
                    "isError" : false
                  }
                }
                """);
    }

    private static HttpHeaders commonMcpHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(HttpHeaders.ACCEPT, "text/event-stream, application/json");
        headers.set(MCP_PROTOCOL_VERSION_HEADER, MCP_PROTOCOL_VERSION);
        return headers;
    }

    private static String initializeMcpSession(
            RestTestClient restTestClient, HttpHeaders authHeaders, McpServerStreamableHttpProperties mcpProperties) {
        HttpHeaders initializeHeaders = commonMcpHeaders();
        initializeHeaders.set(HttpHeaders.AUTHORIZATION, authHeaders.getFirst(HttpHeaders.AUTHORIZATION));

        String initializeRequestBody = buildInitializeRequest();

        EntityExchangeResult<String> initializeResponse = restTestClient
                .post()
                .uri(mcpProperties.getMcpEndpoint())
                .headers(h -> h.addAll(initializeHeaders))
                .body(initializeRequestBody)
                .exchange()
                .returnResult(String.class);

        assertThat(initializeResponse.getStatus().value()).isEqualTo(HttpStatus.OK.value());

        String mcpSessionId = initializeResponse.getResponseHeaders().getFirst(MCP_SESSION_ID_HEADER);
        assertThat(mcpSessionId).isNotBlank();
        return mcpSessionId;
    }

    public static Stream<Arguments> typicalMcpRequests() {
        return Stream.of(
                of(buildInitializeRequest()),
                of(buildToolsCallRequest(UUID.randomUUID().toString())));
    }

    // The 'initialize' handshake targets no concrete tool endpoint, so it resolves to a null endpoint,
    // whereas a 'tools/call' for getInstanceBeans resolves to the BEANS_FEED endpoint.
    public static Stream<Arguments> typicalMcpRequestsWithExpectedEndpoint() {
        return Stream.of(
                of(buildInitializeRequest(), null),
                of(buildToolsCallRequest(UUID.randomUUID().toString()), McpEndpoints.BEANS_FEED));
    }

    private static String buildToolsCallRequest(String instanceId) {
        return buildToolsCallRequest(instanceId, "getInstanceBeans");
    }

    private static String buildToolsCallRequest(String instanceId, String toolName) {
        // language=json
        return """
            {
              "jsonrpc": "2.0",
              "id": 1,
              "method": "tools/call",
              "params": {
                "name": "%s",
                "arguments": {
                  "instanceId": "%s"
                }
              }
            }
            """.formatted(toolName, instanceId);
    }

    private static @NonNull String buildInitializeRequest() {
        // language=json
        return """
            {
              "jsonrpc": "2.0",
              "id": 999,
              "method": "initialize",
              "params": {
                "protocolVersion": "%s",
                "capabilities": {},
                "clientInfo": {
                  "name": "mcp-auth-filter-test",
                  "version": "1.0.0"
                }
              }
            }
            """.formatted(MCP_PROTOCOL_VERSION);
    }

    private static String basicCredentials(String username, String password) {
        String credentials = username + ":" + password;
        return Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private static String parseSseData(String event) {
        return event.lines()
                .filter(s -> s.trim().startsWith("data:"))
                .map(s -> s.substring("data:".length()).trim())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid SSE message format"));
    }
}
