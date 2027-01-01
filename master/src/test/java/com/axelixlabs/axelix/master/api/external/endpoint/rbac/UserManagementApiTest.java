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

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.master.domain.iam.UserEntity;
import com.axelixlabs.axelix.master.domain.iam.UserOrigin;
import com.axelixlabs.axelix.master.domain.iam.UserStatus;
import com.axelixlabs.axelix.master.repository.RoleRepository;
import com.axelixlabs.axelix.master.repository.UserRepository;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.auth.UserService;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link UserManagementApi}.
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "axelix.master.auth.options.local.enabled=true")
public class UserManagementApiTest extends AbstractProtectedEndpointTest {

    private static final String USERS_CREATE_PATH = "/api/external/users-management/create";
    private static final String USERS_DELETE_PATH = "/api/external/users-management/delete";
    private static final String USERS_STATUS_PATH = "/api/external/users-management/status";
    private static final String USERS_UPDATE_PATH = "/api/external/users-management/update";

    @Autowired
    private RestTestClientBuilder restClient;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanUsersTable() {
        List<String> ids = userRepository.findAll().stream().map(UserEntity::id).toList();

        if (!ids.isEmpty()) {
            userService.deleteByIds(ids);
        }
    }

    @Test
    void shouldCreateUser() {
        // given.
        // language=json
        String request = """
                {
                  "username": "newUser",
                  "firstName": "New",
                  "lastName": "User",
                  "email": "newUser@example.com",
                  "password": "plainPassword",
                  "roleIds": ["%s", "%s"]
                }
                """.formatted(roleId("EDITOR"), roleId("VIEWER"));

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CREATED);

        List<UserEntity> users = userRepository.findAll();
        assertThat(users).hasSize(1);

        UserEntity saved = users.getFirst();
        assertThat(saved.id()).isNotBlank();
        assertThat(saved.username()).isEqualTo("newUser");
        assertThat(saved.firstName()).isEqualTo("New");
        assertThat(saved.lastName()).isEqualTo("User");
        assertThat(saved.email()).isEqualTo("newUser@example.com");
        assertThat(userService.findRolesByUserId(saved.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactlyInAnyOrder("EDITOR", "VIEWER");
        assertThat(saved.userOrigin()).isEqualTo(UserOrigin.LOCAL);
        assertThat(saved.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.lastLoginAt()).isNull();
        assertThat(saved.password()).isNotEqualTo("plainPassword"); // Hash password
        assertThat(passwordEncoder.matches("plainPassword", saved.password())).isTrue();
        assertSuccessfulCallback(MasterWebEndpoints.USER_CREATE, superAdmin.getActor());
    }

    @Test
    void shouldGrantTheRoleOnce_WhenCreateRequest_RepeatsTheSameRoleId() {
        // given.
        String editorId = roleId("EDITOR");
        // language=json
        String request = """
                {
                  "username": "newUser",
                  "password": "plainPassword",
                  "roleIds": ["%s", "%s"]
                }
                """.formatted(editorId, editorId);

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CREATED);
        UserEntity saved = userRepository.findByUsername("newUser").orElseThrow();
        assertThat(roleRepository.findRoleIdsOfUser(saved.id())).containsExactly(editorId);
    }

    @Test
    void shouldReturnBadRequest_WhenCreateRequest_RoleIsNull() {
        // language=json
        String request = """
                {
                  "username": "u",
                  "email": "u@example.com",
                  "password": "p",
                  "roleIds": null
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnBadRequest_WhenCreateRequest_RolesAreEmpty() {
        // language=json
        String request = """
                {
                  "username": "u",
                  "email": "u@example.com",
                  "password": "p",
                  "roleIds": []
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnBadRequest_WhenCreateRequest_RoleIsBlank() {
        // language=json
        String request = """
                {
                  "username": "u",
                  "email": "u@example.com",
                  "password": "p",
                  "roleIds": ["   "]
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnBadRequest_WhenCreateRequest_UsesRoleNameInsteadOfId() {
        // language=json
        String request = """
                {
                  "username": "u",
                  "email": "u@example.com",
                  "password": "p",
                  "roleIds": ["ADMIN"]
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnBadRequest_WhenCreateRequest_RoleIsUnknown() {
        // language=json
        String request = """
                {
                  "username": "u",
                  "email": "u@example.com",
                  "password": "p",
                  "roleIds": ["%s", "unknown-id"]
                }
                """.formatted(roleId("VIEWER"));

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnBadRequest_WhenCreateRequest_UsernameIsDuplicate() {
        createUser("existingUser", "existing@example.com", "p");

        // language=json
        String request = """
                {
                  "username": "existingUser",
                  "email": "other@example.com",
                  "password": "p",
                  "roleIds": ["%s"]
                }
                """.formatted(roleId("VIEWER"));

        // when.
        EntityExchangeResult<String> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getResponseBody()).contains("USERNAME_ALREADY_EXISTS");
        assertThat(userRepository.findAll()).hasSize(1);
    }

    @Test
    void shouldReturnBadRequest_WhenCreateRequest_EmailIsDuplicate() {
        createUser("user_test", "user_test@example.com", "p");

        // language=json
        String request = """
                {
                  "username": "existingUser",
                  "email": "user_test@example.com",
                  "password": "p",
                  "roleIds": ["%s"]
                }
                """.formatted(roleId("VIEWER"));

        // when.
        EntityExchangeResult<String> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getResponseBody()).contains("EMAIL_ALREADY_EXISTS");
        assertThat(userRepository.findAll()).hasSize(1);
    }

    @Test
    void shouldDeleteUser() {
        UserEntity user = createUser("toDelete", "d@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s"]
                }
                """.formatted(user.id());

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.DELETE)
                .uri(USERS_DELETE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(userRepository.findById(user.id())).isEmpty();
        assertSuccessfulCallback(MasterWebEndpoints.USER_DELETE, superAdmin.getActor());
    }

    @Test
    void shouldDeleteSeveralUsers() {
        // given.
        UserEntity first = createUser("firstToDelete", "first@example.com", "p");
        UserEntity second = createUser("secondToDelete", "second@example.com", "p");
        UserEntity third = createUser("thirdToDelete", "third@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s", "%s", "%s"]
                }
                """.formatted(first.id(), second.id(), third.id());

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.DELETE)
                .uri(USERS_DELETE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(userRepository.findById(first.id())).isEmpty();
        assertThat(userRepository.findById(second.id())).isEmpty();
        assertThat(userRepository.findById(third.id())).isEmpty();
        assertSuccessfulCallback(MasterWebEndpoints.USER_DELETE, superAdmin.getActor());
    }

    @Test
    void shouldReturnNotFound_WhenSomeUsersDoNotExist() {
        // given.
        UserEntity user = createUser("toDelete", "d@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s", "non-existent-id"]
                }
                """.formatted(user.id());

        // when.
        EntityExchangeResult<String> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.DELETE)
                .uri(USERS_DELETE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getResponseBody()).contains("USER_NOT_FOUND");
        assertThat(userRepository.findById(user.id())).isPresent();
    }

    @Test
    void shouldReturnBadRequest_WhenIdsIsEmpty() {
        // given.
        // language=json
        String request = """
                {
                  "ids": []
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.DELETE)
                .uri(USERS_DELETE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequest_WhenIdsContainsNull() {
        // given.
        // language=json
        String request = """
                {
                  "ids": [null]
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.DELETE)
                .uri(USERS_DELETE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldUpdateAllUserFields() {
        // given.
        UserEntity user = createUser("oldName", "old@example.com", "oldPass");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "newName",
                  "firstName": "New",
                  "lastName": "Name",
                  "email": "new@example.com",
                  "roleIds": ["%s", "%s"],
                  "password": "newPass"
                }
                """.formatted(user.id(), roleId("ADMIN"), roleId("EDITOR"));

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);

        UserEntity updated = userRepository.findById(user.id()).orElseThrow();
        assertThat(updated.username()).isEqualTo("newName");
        assertThat(updated.firstName()).isEqualTo("New");
        assertThat(updated.lastName()).isEqualTo("Name");
        assertThat(updated.email()).isEqualTo("new@example.com");
        assertThat(userService.findRolesByUserId(user.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactlyInAnyOrder("ADMIN", "EDITOR");
        assertThat(passwordEncoder.matches("newPass", updated.password())).isTrue();
        assertSuccessfulCallback(MasterWebEndpoints.USER_UPDATE, superAdmin.getActor());
    }

    @Test
    void shouldUpdateRetainingThePassword_WhenUpdateRequest_ContainsNullPassword() {
        String oldPassword = "oldPass";
        UserEntity user = createUser("oldUsername", "old-email@example.com", oldPassword);

        String newUsername = "newUsername";

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "%s",
                  "email": null,
                  "roleIds": ["%s"],
                  "password": null
                }
                """.formatted(user.id(), newUsername, roleId("VIEWER"));

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);

        UserEntity updated = userRepository.findById(user.id()).orElseThrow();
        assertThat(updated.username()).isEqualTo(newUsername);
        assertThat(updated.email()).isEqualTo(null);
        assertThat(userService.findRolesByUserId(user.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
        assertThat(passwordEncoder.matches(oldPassword, updated.password())).isTrue();
        assertSuccessfulCallback(MasterWebEndpoints.USER_UPDATE, superAdmin.getActor());
    }

    @Test
    void shouldReturnBadRequest_WhenUpdateRequest_UsernameIsDuplicate() {
        // given.
        createUser("alice", "alice@example.com", "p");
        UserEntity bob = createUser("bob", "bob@example.com", "p");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "alice",
                  "email": "bob@example.com",
                  "roleIds": ["%s"],
                  "password": null
                }
                """.formatted(bob.id(), roleId("VIEWER"));

        // when.
        EntityExchangeResult<String> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getResponseBody()).contains("USERNAME_ALREADY_EXISTS");

        UserEntity untouched = userRepository.findById(bob.id()).orElseThrow();
        assertThat(untouched.username()).isEqualTo("bob");
    }

    @Test
    void shouldReturnBadRequest_WhenUpdateRequest_EmailIsDuplicate() {
        // given.
        createUser("alice", "alice@example.com", "p");
        UserEntity bob = createUser("bob", "bob@example.com", "p");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "bob",
                  "email": "alice@example.com",
                  "roleIds": ["%s"],
                  "password": null
                }
                """.formatted(bob.id(), roleId("VIEWER"));

        // when.
        EntityExchangeResult<String> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getResponseBody()).contains("EMAIL_ALREADY_EXISTS");

        UserEntity untouched = userRepository.findById(bob.id()).orElseThrow();
        assertThat(untouched.email()).isEqualTo("bob@example.com");
    }

    @Test
    void shouldReturnBadRequest_WhenUpdateSuppliesRoleNameInsteadOfId() {
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "u",
                  "roleIds": ["%s", "ADMIN"]
                }
                """.formatted(user.id(), roleId("VIEWER"));

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userService.findRolesByUserId(user.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
    }

    @Test
    void shouldReturnBadRequest_WhenCreatingUserRequest_RoleIsMissing() {
        // language=json
        String request = """
                {
                  "username": "u",
                  "email": "u@example.com",
                  "password": "p"
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.POST)
                .uri(USERS_CREATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnBadRequest_WhenUpdateRolesAreEmpty() {
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "u",
                  "roleIds": []
                }
                """.formatted(user.id());

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userService.findRolesByUserId(user.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
    }

    @Test
    void shouldReturnBadRequest_WhenUpdateRolesContainBlank() {
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "u",
                  "roleIds": ["%s", "   "]
                }
                """.formatted(user.id(), roleId("VIEWER"));

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequest_WhenUpdateContainsUnknownRoleId() {
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "u",
                  "roleIds": ["unknown-id"]
                }
                """.formatted(user.id());

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldGrantTheRoleOnce_WhenUpdateRepeatsTheSameRoleId() {
        // given.
        UserEntity user = createUser("u", "u@example.com", "p");
        String adminId = roleId("ADMIN");

        // language=json
        String request = """
                {
                  "id": "%s",
                  "username": "u",
                  "roleIds": ["%s", "%s"]
                }
                """.formatted(user.id(), adminId, adminId);

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_UPDATE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(roleRepository.findRoleIdsOfUser(user.id())).containsExactly(adminId);
    }

    @Test
    void shouldChangeOnlyUserStatus() {
        // given.
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s"],
                  "status": "SUSPENDED"
                }
                """.formatted(user.id());

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        UserEntity updated = userRepository.findById(user.id()).orElseThrow();
        assertThat(updated.status()).isEqualTo(UserStatus.SUSPENDED);
        assertThat(updated).usingRecursiveComparison().ignoringFields("status").isEqualTo(user);
        assertSuccessfulCallback(MasterWebEndpoints.USER_CHANGE_STATUS, superAdmin.getActor());
    }

    @Test
    void shouldChangeStatusOfSeveralUsers() {
        // given.
        UserEntity first = createUser("first", "first@example.com", "p");
        UserEntity second = createUser("second", "second@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s", "%s"],
                  "status": "SUSPENDED"
                }
                """.formatted(first.id(), second.id());

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(userRepository.findById(first.id()).orElseThrow().status()).isEqualTo(UserStatus.SUSPENDED);
        assertThat(userRepository.findById(second.id()).orElseThrow().status()).isEqualTo(UserStatus.SUSPENDED);
        assertSuccessfulCallback(MasterWebEndpoints.USER_CHANGE_STATUS, superAdmin.getActor());
    }

    @Test
    void shouldActivateSeveralUsers() {
        // given.
        UserEntity first = createUser("first", "first@example.com", "p");
        UserEntity second = createUser("second", "second@example.com", "p");
        userService.updateStatusByIds(List.of(first.id(), second.id()), UserStatus.SUSPENDED);

        // language=json
        String request = """
                {
                  "ids": ["%s", "%s"],
                  "status": "ACTIVE"
                }
                """.formatted(first.id(), second.id());

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(userRepository.findById(first.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(userRepository.findById(second.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertSuccessfulCallback(MasterWebEndpoints.USER_CHANGE_STATUS, superAdmin.getActor());
    }

    @Test
    void shouldAllowIdempotentStatusChange() {
        // given.
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s"],
                  "status": "ACTIVE"
                }
                """.formatted(user.id());

        // when.
        IdentityAwareRestTestClient superAdmin = restClient.asUsersFeedEditor();

        EntityExchangeResult<Void> response = superAdmin
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(userRepository.findById(user.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertSuccessfulCallback(MasterWebEndpoints.USER_CHANGE_STATUS, superAdmin.getActor());
    }

    @Test
    void shouldReturnNotFound_WhenChangingStatusOfUnknownUser() {
        // given.
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s", "unknown-id"],
                  "status": "SUSPENDED"
                }
                """.formatted(user.id());

        // when.
        EntityExchangeResult<String> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getResponseBody()).contains("USER_NOT_FOUND");
        assertThat(userRepository.findById(user.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void shouldReturnBadRequest_WhenChangingStatusOfOidcUser() {
        // given.
        UserEntity user = createOidcUser("u", "u@example.com", "hash-u");
        String request = """
                {
                  "ids": ["%s"],
                  "status": "SUSPENDED"
                }
                """.formatted(user.id());

        // when.
        EntityExchangeResult<String> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getResponseBody()).contains("USER_STATUS_CHANGE_NOT_ALLOWED");
        assertThat(userRepository.findById(user.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void shouldReturnBadRequest_WhenStatusIdsIsEmpty() {
        // given.
        // language=json
        String request = """
                {
                  "ids": [],
                  "status": "ACTIVE"
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequest_WhenStatusIdsContainsNull() {
        // given.
        // language=json
        String request = """
                {
                  "ids": [null],
                  "status": "ACTIVE"
                }
                """;

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequest_WhenStatusIsMissing() {
        // given.
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s"]
                }
                """.formatted(user.id());

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findById(user.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void shouldReturnBadRequest_WhenStatusIsUnknown() {
        // given.
        UserEntity user = createUser("u", "u@example.com", "p");

        // language=json
        String request = """
                {
                  "ids": ["%s"],
                  "status": "UNKNOWN"
                }
                """.formatted(user.id());

        // when.
        EntityExchangeResult<Void> response = restClient
                .asUsersFeedEditor()
                .method(HttpMethod.PUT)
                .uri(USERS_STATUS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(userRepository.findById(user.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(MasterWebEndpoints.USER_CREATE, USERS_CREATE_PATH),
                new TestableMasterWebEndpoint(MasterWebEndpoints.USER_DELETE, USERS_DELETE_PATH),
                new TestableMasterWebEndpoint(MasterWebEndpoints.USER_UPDATE, USERS_UPDATE_PATH),
                new TestableMasterWebEndpoint(MasterWebEndpoints.USER_CHANGE_STATUS, USERS_STATUS_PATH));
    }

    private UserEntity createUser(String username, String email, String password) {
        userService.createLocal(username, null, null, email, password, Set.of(roleId("VIEWER")));
        return userRepository.findByUsername(username).orElseThrow();
    }

    private UserEntity createOidcUser(String username, String email, String oidcSubject) {
        userService.createFromOidc(username, null, null, email, oidcSubject, "VIEWER");
        return userRepository.findByUsername(username).orElseThrow();
    }

    private String roleId(String name) {
        return roleRepository.findIdByName(name).orElseThrow();
    }
}
