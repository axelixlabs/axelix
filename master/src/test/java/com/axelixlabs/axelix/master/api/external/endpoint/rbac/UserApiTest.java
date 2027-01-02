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
package com.axelixlabs.axelix.master.api.external.endpoint.rbac;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.axelixlabs.axelix.master.api.external.request.LoginRequest;
import com.axelixlabs.axelix.master.api.external.response.CurrentUserResponse;
import com.axelixlabs.axelix.master.api.external.response.RoleProfileResponse;
import com.axelixlabs.axelix.master.api.external.response.UserAuthoritiesResponse;
import com.axelixlabs.axelix.master.api.external.response.UserProfileResponse;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.CookieProperties;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.JwtProperties;
import com.axelixlabs.axelix.master.domain.auth.PasswordlessUser;
import com.axelixlabs.axelix.master.domain.auth.Role;
import com.axelixlabs.axelix.master.domain.iam.UserEntity;
import com.axelixlabs.axelix.master.domain.iam.UserStatus;
import com.axelixlabs.axelix.master.repository.RoleRepository;
import com.axelixlabs.axelix.master.repository.UserRepository;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.auth.jwt.UserJwtEncoderService;
import com.axelixlabs.axelix.master.service.state.auth.UserService;
import com.axelixlabs.axelix.master.testfixtures.TestRoles;
import com.axelixlabs.axelix.master.testfixtures.UserUtils;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link UserApi}.
 *
 * @since 22.12.2025
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 * @author Sergey Cherkasov
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
        properties = {
            "axelix.master.auth.options.local.enabled=true",
            "axelix.master.auth.options.super-admin.credentials.username=admin",
            "axelix.master.auth.options.super-admin.credentials.password=admin",
        })
class UserApiTest extends AbstractProtectedEndpointTest {

    private static final String USERS_FEED_PATH = "/api/external/users/feed";
    private static final String CURRENT_USER_PATH = "/api/external/users/me";
    private static final String USER_PROFILE_PATH = "/api/external/users/{userId}/profile";

    private RestTestClient restClient;

    @Autowired
    private RestTestClientBuilder restClientBuilder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private UserJwtEncoderService userJwtEncoderService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @BeforeEach
    @AfterEach
    void cleanUsersTable() {
        List<String> ids = userRepository.findAll().stream().map(UserEntity::id).toList();

        if (!ids.isEmpty()) {
            userService.deleteByIds(ids);
        }
    }

    @BeforeEach
    void createRestClient(@LocalServerPort int port) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().cookieHandler(new CookieManager()).build());
        restClient = RestTestClient.bindToServer(requestFactory)
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/external/users/login", "/api;/external/users/login", "/%61pi/external/users/login"})
    void shouldLoginAsSuperAdmin(String path) {
        // given.
        LoginRequest loginRequest = new LoginRequest("admin", "admin");

        // when.
        EntityExchangeResult<String> response = restClient
                .method(HttpMethod.POST)
                .uri(URI.create(path))
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(loginRequest))
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);

        String cookieHeader = response.getResponseHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(cookieHeader).isNotNull();
        assertThat(cookieHeader).contains(CookieProperties.AUTH_COOKIE_NAME);
        assertThat(cookieHeader)
                .contains(String.valueOf(jwtProperties.lifespan().getSeconds()));
        assertThat(cookieHeader).contains("HttpOnly");
        assertThat(cookieHeader).contains("SameSite=Strict");
        assertSuccessfulCallback(MasterWebEndpoints.LOCAL_LOGIN, UserUtils.withPassword("admin", "admin", Set.of()));
    }

    @Test
    void shouldNotLoginAsSuperAdminWithInvalidCredentials() {
        LoginRequest loginRequest = new LoginRequest("admin", "wrongpassword");

        // when.
        EntityExchangeResult<String> response = restClient
                .method(HttpMethod.POST)
                .uri("/api/external/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(loginRequest))
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertAuthCookiesExpired(response);
        assertAuthenticationFailure(MasterWebEndpoints.LOCAL_LOGIN);
    }

    @Test
    void shouldAuthenticateUserFromDatabase() {
        String username = "db-user";
        String password = "db-password";

        userService.createLocal(
                username, null, null, "db-user@example.com", password, Set.of(roleId(TestRoles.VIEWER)));
        UserEntity user = userRepository.findByUsername(username).orElseThrow();

        LoginRequest loginRequest = new LoginRequest(username, password);

        // when.
        EntityExchangeResult<String> response = restClient
                .method(HttpMethod.POST)
                .uri("/api/external/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(loginRequest))
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2);

        UserEntity updated = userRepository.findById(user.id()).orElseThrow();
        assertThat(updated.lastLoginAt()).isNotNull();
        assertSuccessfulCallback(MasterWebEndpoints.LOCAL_LOGIN, UserUtils.withPassword(username, password, Set.of()));
    }

    @Test
    void shouldNotAuthenticateUserFromDatabaseWithInvalidCredentials() {
        userService.createLocal(
                "db-user", null, null, "db-user@example.com", "db-password", Set.of(roleId(TestRoles.VIEWER)));

        LoginRequest loginRequest = new LoginRequest("db-user", "wrong-password");

        // when.
        EntityExchangeResult<String> response = restClient
                .method(HttpMethod.POST)
                .uri("/api/external/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(loginRequest))
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertAuthCookiesExpired(response);
        assertAuthenticationFailure(MasterWebEndpoints.LOCAL_LOGIN);
    }

    @Test
    void shouldReturnForbiddenForSuspendedDatabaseUser() {
        // given.
        userService.createLocal(
                "db-user", null, null, "db-user@example.com", "db-password", Set.of(roleId(TestRoles.VIEWER)));
        UserEntity user = userRepository.findByUsername("db-user").orElseThrow();
        userService.updateStatusByIds(List.of(user.id()), UserStatus.SUSPENDED);
        LoginRequest loginRequest = new LoginRequest("db-user", "db-password");

        // when.
        EntityExchangeResult<String> response = restClient
                .method(HttpMethod.POST)
                .uri("/api/external/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(loginRequest))
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getResponseBody()).contains("USER_SUSPENDED");
        assertThat(response.getResponseHeaders().get(HttpHeaders.SET_COOKIE)).isNullOrEmpty();
        assertThat(userRepository.findById(user.id()).orElseThrow().lastLoginAt())
                .isNull();
        assertAccessDenied(MasterWebEndpoints.LOCAL_LOGIN);
    }

    @Test
    void shouldAuthenticateReactivatedDatabaseUser() {
        // given.
        String username = "db-user";
        String password = "db-password";

        // and.
        userService.createLocal(
                username, null, null, "db-user@example.com", password, Set.of(roleId(TestRoles.VIEWER)));
        UserEntity user = userRepository.findByUsername(username).orElseThrow();
        userService.updateStatusByIds(List.of(user.id()), UserStatus.SUSPENDED);
        userService.updateStatusByIds(List.of(user.id()), UserStatus.ACTIVE);
        LoginRequest loginRequest = new LoginRequest(username, password);

        // when.
        EntityExchangeResult<String> response = restClient
                .method(HttpMethod.POST)
                .uri("/api/external/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(loginRequest))
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2);
        assertThat(userRepository.findById(user.id()).orElseThrow().lastLoginAt())
                .isNotNull();
        assertSuccessfulCallback(MasterWebEndpoints.LOCAL_LOGIN, UserUtils.withPassword(username, password, Set.of()));
    }

    @Test
    void shouldClearCookieOnLogout() {
        PasswordlessUser actor = UserUtils.passwordless("someUser", Set.of());
        String token = userJwtEncoderService.generateToken(actor);

        // when.
        EntityExchangeResult<String> logoutResponse = restClient
                .method(HttpMethod.POST)
                .uri("/api/external/users/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.COOKIE, CookieProperties.AUTH_COOKIE_NAME + "=" + token)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(logoutResponse.getStatus()).isEqualTo(HttpStatus.OK);

        assertThat(logoutResponse.getResponseHeaders().get(HttpHeaders.SET_COOKIE))
                .hasSize(2)
                .allSatisfy(cookieHeader -> {
                    assertThat(cookieHeader.toLowerCase()).contains("max-age=0");
                });
        assertThat(logoutResponse.getResponseHeaders().get(HttpHeaders.SET_COOKIE))
                .anySatisfy(cookieHeader -> assertThat(cookieHeader).contains(CookieProperties.AUTH_COOKIE_NAME))
                .anySatisfy(
                        cookieHeader -> assertThat(cookieHeader).contains(CookieProperties.AUTHORITIES_COOKIE_NAME));
        assertSuccessfulCallback(MasterWebEndpoints.LOGOUT, actor);
    }

    @Test
    void shouldReturn401OnLogoutWithoutCookie() {
        // when.
        EntityExchangeResult<String> logoutResponse = restClient
                .method(HttpMethod.POST)
                .uri("/api/external/users/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(logoutResponse.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertAuthenticationFailure(MasterWebEndpoints.LOGOUT);
    }

    @Test
    void shouldExpireAuthoritiesCookieWhenAuthCookieIsMissing() {
        // when.
        EntityExchangeResult<String> response = restClient
                .method(HttpMethod.GET)
                .uri(USERS_FEED_PATH)
                .header(HttpHeaders.COOKIE, CookieProperties.AUTHORITIES_COOKIE_NAME + "=W1VTRVJTX1JFQURd")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertAuthCookiesExpired(response);
    }

    private static void assertAuthCookiesExpired(EntityExchangeResult<String> response) {
        assertThat(response.getResponseHeaders().get(HttpHeaders.SET_COOKIE))
                .containsExactlyInAnyOrder(
                        CookieProperties.AUTH_COOKIE_NAME
                                + "=; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; HttpOnly; SameSite=Strict",
                        CookieProperties.AUTHORITIES_COOKIE_NAME
                                + "=; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; SameSite=Strict");
    }

    @Test
    void shouldReturnFirstPageOfManagedUsers() {
        // given.
        userService.createLocal(
                "alice", "Alice", "Smith", "alice@example.com", "aliceSecret", Set.of(roleId(TestRoles.ADMIN)));
        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();

        userService.createFromOidc("bob", "Bob", null, "bob@example.com", "hash-bob", "VIEWER");
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();

        // language=json
        String expectedFeed = """
                [
                  {
                    "id": "%s",
                    "username": "alice",
                    "firstName": "Alice",
                    "lastName": "Smith",
                    "email": "alice@example.com",
                    "roles": [{ "id": "%s", "name": "ADMIN" }],
                    "userOrigin": "LOCAL",
                    "status": "ACTIVE",
                    "lastLoginAt": null
                  },
                  {
                    "id": "%s",
                    "username": "bob",
                    "firstName": "Bob",
                    "lastName": null,
                    "email": "bob@example.com",
                    "roles": [{ "id": "%s", "name": "VIEWER" }],
                    "userOrigin": "OIDC",
                    "status": "ACTIVE",
                    "lastLoginAt": "${json-unit.any-string}"
                  }
                ]
                """.formatted(alice.id(), roleId(TestRoles.ADMIN), bob.id(), roleId(TestRoles.VIEWER));

        // when.
        IdentityAwareRestTestClient superAdmin = restClientBuilder.asUsersFeedViewer();
        EntityExchangeResult<String> response =
                superAdmin.get().uri(USERS_FEED_PATH).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).node("users").isEqualTo(expectedFeed);
        assertThatJson(response.getResponseBody()).node("page").isEqualTo(0);
        assertThatJson(response.getResponseBody()).node("size").isEqualTo(10);
        assertThatJson(response.getResponseBody()).node("totalMatchingCount").isEqualTo(2);
        assertThat(response.getResponseBody()).doesNotContain("password");
        assertSuccessfulCallback(MasterWebEndpoints.USERS_READ, superAdmin.getActor());
    }

    @Test
    void shouldFilterBeforePagingAndKeepAllAssignedRoles() {
        // given.
        userService.createLocal("alice", "Alice", "Smith", null, "p", Set.of(roleId(TestRoles.VIEWER)));
        userService.createLocal("bob", "Bob", "Smith", null, "p", Set.of(roleId(TestRoles.EDITOR)));
        userService.createLocal(
                "carol", "Alice", "Smith", null, "p", Set.of(roleId(TestRoles.EDITOR), roleId(TestRoles.ADMIN)));
        userService.createFromOidc("dave", "Alice", "Smith", null, "dave", "EDITOR");

        // when.
        var response = restClientBuilder
                .asUsersFeedViewer()
                .get()
                .uri(USERS_FEED_PATH + "?search=ICE SM&role=" + roleId(TestRoles.EDITOR)
                        + "&origin=LOCAL&status=ACTIVE&page=0&size=1")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).node("totalMatchingCount").isEqualTo(1);
        assertThatJson(response.getResponseBody()).node("metrics.total").isEqualTo(4);
        assertThatJson(response.getResponseBody()).node("users[0].username").isEqualTo("carol");
        assertThatJson(response.getResponseBody())
                .when(IGNORING_ARRAY_ORDER)
                .node("users[0].roles")
                .isEqualTo("""
                        [{"id": "%s", "name": "ADMIN"}, {"id": "%s", "name": "EDITOR"}]
                        """.formatted(roleId(TestRoles.ADMIN), roleId(TestRoles.EDITOR)));
    }

    @Test
    void shouldMatchAnyRequestedRoleBeforePaging() {
        // given.
        userService.createLocal("alice", null, null, null, "p", Set.of(roleId(TestRoles.VIEWER)));
        userService.createLocal("bob", null, null, null, "p", Set.of(roleId(TestRoles.EDITOR)));
        userService.createLocal("carol", null, null, null, "p", Set.of(roleId(TestRoles.ADMIN)));

        // when.
        var response = restClientBuilder
                .asUsersFeedViewer()
                .get()
                .uri(USERS_FEED_PATH + "?role=" + roleId(TestRoles.VIEWER) + "&role=" + roleId(TestRoles.ADMIN)
                        + "&page=1&size=1")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).node("totalMatchingCount").isEqualTo(2);
        assertThatJson(response.getResponseBody()).node("users[0].username").isEqualTo("carol");
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101"})
    void shouldRejectInvalidPagination(String query) {
        // given.
        var viewer = restClientBuilder.asUsersFeedViewer();

        // when.
        var response =
                viewer.get().uri(USERS_FEED_PATH + "?" + query).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnCurrentLocalUser() {
        // given.
        userService.createLocal("alice", "Alice", "Smith", null, "secret", Set.of(roleId(TestRoles.VIEWER)));
        loginAs("alice", "secret");

        // when.
        var response = restClient.get().uri(CURRENT_USER_PATH).exchange().returnResult(CurrentUserResponse.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        var profile = response.getResponseBody();
        assertThat(profile.username()).isEqualTo("alice");
        assertThat(profile.firstName()).isEqualTo("Alice");
        assertThat(profile.lastName()).isEqualTo("Smith");
        assertThat(profile.roles()).containsExactly("VIEWER");
    }

    @Test
    void shouldReturnCurrentSuperAdmin() {
        // given.
        loginAs("admin", "admin");

        // when.
        var response = restClient.get().uri(CURRENT_USER_PATH).exchange().returnResult(CurrentUserResponse.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        var profile = response.getResponseBody();
        assertThat(profile.username()).isEqualTo("admin");
        assertThat(profile.firstName()).isNull();
        assertThat(profile.lastName()).isNull();
        assertThat(profile.roles()).containsExactly("SUPER_ADMIN");
    }

    @Test
    void shouldReturnUserProfile() {
        // given.
        userService.createLocal(
                "alice", "Alice", "Smith", "alice@example.com", "aliceSecret", Set.of(roleId(TestRoles.ADMIN)));
        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();
        userService.updateStatusByIds(List.of(alice.id()), UserStatus.SUSPENDED);

        // language=json
        String expectedUser = """
                {
                  "id": "%s",
                  "username": "alice",
                  "firstName": "Alice",
                  "lastName": "Smith",
                  "email": "alice@example.com",
                  "roles": [{ "id": "%s", "name": "ADMIN" }],
                  "userOrigin": "LOCAL",
                  "status": "SUSPENDED",
                  "lastLoginAt": null
                }
                """.formatted(alice.id(), roleId(TestRoles.ADMIN));

        // when.
        IdentityAwareRestTestClient superAdmin = restClientBuilder.asUsersFeedViewer();
        EntityExchangeResult<String> response =
                superAdmin.get().uri(USER_PROFILE_PATH, alice.id()).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).node("user").isEqualTo(expectedUser);
        assertThatJson(response.getResponseBody()).node("roles").isArray().isNotEmpty();
        assertThatJson(response.getResponseBody())
                .node("authorities.effectiveAuthorities")
                .isArray()
                .isNotEmpty();
        assertThatJson(response.getResponseBody())
                .node("authorities.ungrantedAuthorities")
                .isArray()
                .hasSize(2);
        assertThat(response.getResponseBody()).doesNotContain("password");
        assertSuccessfulCallback(MasterWebEndpoints.USER_PROFILE, superAdmin.getActor());
    }

    @Test
    void shouldReturnNotFoundIfUserIsNotFound() {
        // given.
        String unknownUserId = UUID.randomUUID().toString();

        // when.
        EntityExchangeResult<String> response = restClientBuilder
                .asUsersFeedViewer()
                .get()
                .uri(USER_PROFILE_PATH, unknownUserId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldReturnEmptyUsersFeed() {
        // when.
        IdentityAwareRestTestClient superAdmin = restClientBuilder.asUsersFeedViewer();
        EntityExchangeResult<String> response =
                superAdmin.get().uri(USERS_FEED_PATH).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).isEqualTo("""
                {"users": [], "page": 0, "size": 10, "totalMatchingCount": 0,
                 "metrics": {"total": 0, "local": 0, "suspended": 0, "dormant": 0}}
                """);
        assertSuccessfulCallback(MasterWebEndpoints.USERS_READ, superAdmin.getActor());
    }

    @Test
    void shouldReturnUserAuthorityPartition() {
        // given.
        String username = "authority-feed-" + UUID.randomUUID();
        userService.createLocal(username, null, null, null, "password", Set.of(roleId(TestRoles.EDITOR)));
        String userId = userRepository.findByUsername(username).orElseThrow().id();
        IdentityAwareRestTestClient viewer = restClientBuilder.asUsersFeedViewer();

        try {
            // when.
            EntityExchangeResult<UserProfileResponse> response =
                    viewer.get().uri(USER_PROFILE_PATH, userId).exchange().returnResult(UserProfileResponse.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThat(response.getResponseBody().user().id()).isEqualTo(userId);
            assertThat(response.getResponseBody().roles())
                    .extracting(RoleProfileResponse::name)
                    .contains("ADMIN", "EDITOR", "VIEWER");
            assertThat(response.getResponseBody().authorities().effectiveAuthorities())
                    .extracting(UserAuthoritiesResponse.AuthorityProfileResponse::codename)
                    .isSorted()
                    .containsExactly(
                            "caches:clear", "caches:toggle", "gc:manage", "quartz:write", "scheduled-tasks:write");
            assertThat(response.getResponseBody().authorities().ungrantedAuthorities())
                    .extracting(UserAuthoritiesResponse.AuthorityProfileResponse::codename)
                    .isSorted()
                    .containsExactly(
                            "config-properties.values:read",
                            "environment.values:read",
                            "heap-dump:read",
                            "users:manage",
                            "users:read");
            assertSuccessfulCallback(MasterWebEndpoints.USER_PROFILE, viewer.getActor());
        } finally {
            userService.deleteByIds(List.of(userId));
        }
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(MasterWebEndpoints.CURRENT_USER, CURRENT_USER_PATH),
                new TestableMasterWebEndpoint(MasterWebEndpoints.USERS_READ, USERS_FEED_PATH),
                new TestableMasterWebEndpoint(MasterWebEndpoints.USER_PROFILE, "/api/external/users/missing/profile"));
    }

    private String roleId(Role role) {
        return roleRepository.findIdByName(role.name()).orElseThrow();
    }

    private void loginAs(String username, String password) {
        restClient
                .post()
                .uri("/api/external/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(new LoginRequest(username, password)))
                .exchange()
                .returnResult(Void.class);
    }
}
