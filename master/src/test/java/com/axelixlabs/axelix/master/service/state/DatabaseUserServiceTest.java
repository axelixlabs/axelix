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
package com.axelixlabs.axelix.master.service.state;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.axelixlabs.axelix.master.api.external.request.user.UserFilters;
import com.axelixlabs.axelix.master.api.external.response.UserResponse;
import com.axelixlabs.axelix.master.api.external.response.UsersFeedResponse;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.SuperAdminConfigurationProperties;
import com.axelixlabs.axelix.master.domain.iam.UserEntity;
import com.axelixlabs.axelix.master.domain.iam.UserOrigin;
import com.axelixlabs.axelix.master.domain.iam.UserStatus;
import com.axelixlabs.axelix.master.exception.auth.EmailAlreadyExistsException;
import com.axelixlabs.axelix.master.exception.auth.UserInvalidValueException;
import com.axelixlabs.axelix.master.exception.auth.UserNotFoundException;
import com.axelixlabs.axelix.master.exception.auth.UserRoleNotFoundException;
import com.axelixlabs.axelix.master.exception.auth.UserStatusChangeNotAllowedException;
import com.axelixlabs.axelix.master.exception.auth.UsernameAlreadyExistsException;
import com.axelixlabs.axelix.master.repository.RoleRepository;
import com.axelixlabs.axelix.master.repository.UserRepository;
import com.axelixlabs.axelix.master.service.state.auth.DatabaseUserService;
import com.axelixlabs.axelix.master.service.state.auth.UserService;
import com.axelixlabs.axelix.master.utils.database.DatabaseMatrixTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Base class for integration tests of {@link DatabaseUserService}.
 *
 * @author Sergey Cherkasov
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 */
@DatabaseMatrixTest
class DatabaseUserServiceTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private SuperAdminConfigurationProperties superAdminConfiguration;

    @BeforeEach
    @AfterEach
    void setup() {
        List<String> ids = userRepository.findAll().stream().map(UserEntity::id).toList();

        if (!ids.isEmpty()) {
            userService.deleteByIds(ids);
        }
    }

    @Test
    void createLocal_shouldPersistUser() {
        // when.
        userService.createLocal(
                "alice", " Alice ", " Smith ", "alice@example.com", "plainPass", Set.of(roleId("ADMIN")));

        // then.
        List<UserEntity> users = userRepository.findAll();
        assertThat(users).hasSize(1);

        UserEntity saved = users.get(0);
        assertThat(saved.id()).isNotBlank();
        assertThat(saved.username()).isEqualTo("alice");
        assertThat(saved.firstName()).isEqualTo("Alice");
        assertThat(saved.lastName()).isEqualTo("Smith");
        assertThat(saved.email()).isEqualTo("alice@example.com");
        assertThat(userService.findRolesByUserId(saved.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("ADMIN");
        assertThat(saved.userOrigin()).isEqualTo(UserOrigin.LOCAL);
        assertThat(saved.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.password()).isNotEqualTo("plainPass"); // Hash password
        assertThat(passwordEncoder.matches("plainPass", saved.password())).isTrue();
        assertThat(saved.lastLoginAt()).isNull();
    }

    @Test
    void createFroOidc_shouldAllowNullEmail() {
        // when.
        userService.createFromOidc("bob", null, null, null, "hash-bob", "VIEWER");

        // then.
        UserEntity saved = userRepository.findByUsername("bob").orElseThrow();
        assertThat(saved.oidcSubject()).isEqualTo("hash-bob");
        assertThat(saved.firstName()).isNull();
        assertThat(saved.lastName()).isNull();
        assertThat(saved.email()).isNull();
        assertThat(saved.password()).isNull();
        assertThat(saved.userOrigin()).isEqualTo(UserOrigin.OIDC);
        assertThat(saved.status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void createFromOidc_shouldThrowWhenUsernameIsReservedForSuperAdmin() {
        // when.
        assertThatThrownBy(() -> userService.createFromOidc(
                        superAdminConfiguration.getUsername(),
                        null,
                        null,
                        "impostor@example.com",
                        "hash-impostor",
                        "VIEWER"))
                // then.
                .isInstanceOf(UsernameAlreadyExistsException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenRoleIsNotAllowed() {
        // when.
        assertThatThrownBy(() ->
                        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of("SUPER_ADMIN")))
                // then.
                .isInstanceOf(UserRoleNotFoundException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenRoleDoesNotExist() {
        // when.
        assertThatThrownBy(() ->
                        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of("NOT_A_ROLE")))
                // then.
                .isInstanceOf(UserRoleNotFoundException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldGrantAllProvidedRoles() {
        // when.
        userService.createLocal(
                "alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER"), roleId("EDITOR")));

        // then.
        UserEntity saved = userRepository.findByUsername("alice").orElseThrow();
        assertThat(userService.findRolesByUserId(saved.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactlyInAnyOrder("VIEWER", "EDITOR");
    }

    @Test
    void createLocal_shouldThrowWhenAnyOfRolesDoesNotExist() {
        // when.
        assertThatThrownBy(() -> userService.createLocal(
                        "alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER"), "NOT_A_ROLE")))
                // then.
                .isInstanceOf(UserRoleNotFoundException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenRolesAreEmpty() {
        // when.
        assertThatThrownBy(() -> userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of()))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenUsernameIsBlank() {
        // when.
        assertThatThrownBy(() ->
                        userService.createLocal("   ", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER"))))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenEmailIsBlank() {
        // when.
        assertThatThrownBy(() -> userService.createLocal("alice", null, null, "   ", "p", Set.of(roleId("VIEWER"))))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenPasswordIsBlank() {
        // when.
        assertThatThrownBy(() -> userService.createLocal(
                        "alice", null, null, "alice@example.com", "   ", Set.of(roleId("VIEWER"))))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenRoleIsBlank() {
        // when.
        assertThatThrownBy(() -> userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of("   ")))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenUsernameAlreadyExists() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));

        // when.
        assertThatThrownBy(() -> userService.createLocal(
                        "alice", null, null, "other@example.com", "p", Set.of(roleId("VIEWER"))))
                // then.
                .isInstanceOf(UsernameAlreadyExistsException.class);
        assertThat(userRepository.findAll()).hasSize(1);
    }

    @Test
    void createLocal_shouldThrowWhenUsernameIsReservedForSuperAdmin() {
        // when.
        assertThatThrownBy(() -> userService.createLocal(
                        superAdminConfiguration.getUsername(),
                        null,
                        null,
                        "impostor@example.com",
                        "p",
                        Set.of(roleId("VIEWER"))))
                // then.
                .isInstanceOf(UsernameAlreadyExistsException.class);
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void createLocal_shouldThrowWhenEmailAlreadyExists() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));

        // when.
        assertThatThrownBy(() ->
                        userService.createLocal("bob", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER"))))
                // then.
                .isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(userRepository.findAll()).hasSize(1);
    }

    @Test
    void deleteByIds_shouldRemoveUser() {
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        userService.deleteByIds(List.of(existing.id()));

        // then.
        assertThat(userRepository.findById(existing.id())).isEmpty();
    }

    @Test
    void deleteByIds_shouldThrowUserInvalidValue_WhenIdsIsEmpty() {
        // when.
        assertThatThrownBy(() -> userService.deleteByIds(List.of()))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
    }

    @Test
    void deleteByIds_shouldThrowUserNotFound_WhenUserDoesNotExist() {
        // when.
        assertThatThrownBy(() -> userService.deleteByIds(List.of("non-existent-id")))
                // then.
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void deleteByIds_shouldNotDeleteAnyUser_WhenSomeIdsDoNotExist() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        userService.createLocal("bob", null, null, "bob@example.com", "p", Set.of(roleId("VIEWER")));

        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.deleteByIds(List.of(alice.id(), bob.id(), "non-existent-id")))
                // then.
                .isInstanceOf(UserNotFoundException.class);

        assertThat(userRepository.findById(alice.id())).isPresent();
        assertThat(userRepository.findById(bob.id())).isPresent();
        assertThat(userService.findRolesByUserId(alice.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
        assertThat(userService.findRolesByUserId(bob.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
    }

    @Test
    void deleteByIds_shouldRemoveUser_WhenUserHasNoRoles() {
        // given.
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        userRepository.deleteUserRolesMappings(existing.id());
        assertThat(userService.findRolesByUserId(existing.id())).isEmpty();

        // when.
        userService.deleteByIds(List.of(existing.id()));

        // then.
        assertThat(userRepository.findById(existing.id())).isEmpty();
    }

    @Test
    void pagesUsersBeforeJoiningRoles() {
        // given.
        userService.createFromOidc("charlie", null, null, null, "charlie", "ADMIN");
        userService.createLocal("bob", null, null, null, "p", Set.of(roleId("ADMIN"), roleId("EDITOR")));
        userService.createFromOidc("alice", null, null, null, "alice", "VIEWER");

        // when.
        UsersFeedResponse feed = userService.getUsersFeed(new UserFilters("", Set.of(), Set.of(), Set.of(), 1, 1));

        // then.
        assertThat(feed.totalMatchingCount()).isEqualTo(3);
        assertThat(feed.users()).extracting(UserResponse::username).containsExactly("bob");
        assertThat(feed.users().getFirst().roles())
                .extracting(UserResponse.AssignedRole::name)
                .containsExactlyInAnyOrder("ADMIN", "EDITOR");
    }

    @Test
    void returnsTotalsEvenWhenPageIsOutOfRange() {
        // given.
        userService.createFromOidc("alice", null, null, null, "alice", "VIEWER");

        // when.
        UsersFeedResponse feed = userService.getUsersFeed(new UserFilters("", Set.of(), Set.of(), Set.of(), 1, 1));

        // then.
        assertThat(feed.users()).isEmpty();
        assertThat(feed.totalMatchingCount()).isEqualTo(1);
        assertThat(feed.metrics()).isEqualTo(new UsersFeedResponse.Metrics(1, 0, 0, 0));
    }

    @Test
    void returnsUsersWithoutRoles() {
        // given.
        String id = userService.createFromOidc("alice", null, null, null, "alice", "VIEWER");
        userRepository.deleteUserRolesMappings(id);

        // when.
        UsersFeedResponse feed = userService.getUsersFeed(new UserFilters("", Set.of(), Set.of(), Set.of(), 0, 10));

        // then.
        assertThat(feed.users()).extracting(UserResponse::id).containsExactly(id);
        assertThat(feed.users().getFirst().roles()).isEmpty();
    }

    @Test
    void filtersDormantUsersWithoutChangingAccountTotals() {
        // given.
        userService.createLocal("alice", null, null, null, "p", Set.of(roleId("ADMIN")));
        userService.createLocal("bob", null, null, null, "p", Set.of(roleId("EDITOR")));
        userService.createFromOidc("charlie", null, null, null, "charlie", "VIEWER");
        Instant oldLogin = Instant.now().minus(91, ChronoUnit.DAYS);
        userRepository.updateLastLoginAt("alice", oldLogin);
        userRepository.updateLastLoginAt("charlie", oldLogin);
        userService.updateStatusByIds(
                List.of(userRepository.findByUsername("alice").orElseThrow().id()), UserStatus.SUSPENDED);

        // when.
        UsersFeedResponse feed =
                userService.getUsersFeed(new UserFilters("", Set.of("DORMANT"), Set.of(), Set.of(), 0, 10));

        // then.
        assertThat(feed.users()).extracting(UserResponse::username).containsExactly("charlie");
        assertThat(feed.totalMatchingCount()).isEqualTo(1);
        assertThat(feed.metrics()).isEqualTo(new UsersFeedResponse.Metrics(3, 2, 1, 1));
    }

    @Test
    void returnsGlobalMetricsWhenNothingMatches() {
        // given.
        userService.createFromOidc("alice", null, null, null, "alice", "VIEWER");

        // when.
        UsersFeedResponse feed = userService.getUsersFeed(
                new UserFilters("", Set.of(), Set.of(roleId("ADMIN"), roleId("EDITOR")), Set.of(), 0, 10));

        // then.
        assertThat(feed.users()).isEmpty();
        assertThat(feed.totalMatchingCount()).isZero();
        assertThat(feed.metrics()).isEqualTo(new UsersFeedResponse.Metrics(1, 0, 0, 0));
    }

    @Test
    void searchesLiteralWildcardsInEmail() {
        // given.
        userService.createFromOidc("alice", null, null, "a_b@example.com", "alice", "VIEWER");
        userService.createFromOidc("bob", null, null, "aab@example.com", "bob", "VIEWER");

        // when.
        UsersFeedResponse feed = userService.getUsersFeed(new UserFilters("A_B@", Set.of(), Set.of(), Set.of(), 0, 10));

        // then.
        assertThat(feed.users()).extracting(UserResponse::username).containsExactly("alice");
    }

    @Test
    void findUserByUsername_shouldReturnMatchingUser() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));

        // when.
        Optional<UserEntity> found = userService.findUserByUsername("alice");

        // then.
        assertThat(found).isPresent();
        assertThat(found.get().username()).isEqualTo("alice");
        assertThat(found.get().email()).isEqualTo("a@example.com");
        assertThat(found.get().userOrigin()).isEqualTo(UserOrigin.LOCAL);
    }

    @Test
    void findUserByUsername_shouldReturnEmptyWhenNotFound() {
        // when. / then.
        assertThat(userService.findUserByUsername("ghost")).isEmpty();
    }

    @Test
    void findUserById_shouldReturnMatchingUser() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        Optional<UserEntity> found = userService.findUserById(existing.id());

        // then.
        assertThat(found).isPresent();
        assertThat(found.get().id()).isEqualTo(existing.id());
        assertThat(found.get().email()).isEqualTo("a@example.com");
        assertThat(found.get().userOrigin()).isEqualTo(UserOrigin.LOCAL);
    }

    @Test
    void findUserById_shouldReturnEmptyWhenNotFound() {
        // when. / then.
        assertThat(userService.findUserById("non-existent-id")).isEmpty();
    }

    @Test
    void updateLastLoginAt_shouldSetLastLoginAtToNow() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));

        // when.
        userService.updateLastLoginAt("alice");

        // then.
        UserEntity updated = userRepository.findByUsername("alice").orElseThrow();
        assertThat(updated.lastLoginAt()).isNotNull();
    }

    @Test
    void updateStatusByIds_shouldUpdateSeveralUsers() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        userService.createLocal("bob", null, null, "bob@example.com", "p", Set.of(roleId("VIEWER")));

        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();

        // when.
        userService.updateStatusByIds(List.of(alice.id(), bob.id()), UserStatus.SUSPENDED);

        // then.
        assertThat(userRepository.findById(alice.id()).orElseThrow().status()).isEqualTo(UserStatus.SUSPENDED);
        assertThat(userRepository.findById(bob.id()).orElseThrow().status()).isEqualTo(UserStatus.SUSPENDED);
    }

    @Test
    void updateStatusByIds_shouldRestoreSeveralSuspendedUsers() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        userService.createLocal("bob", null, null, "bob@example.com", "p", Set.of(roleId("VIEWER")));

        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();
        userService.updateStatusByIds(List.of(alice.id(), bob.id()), UserStatus.SUSPENDED);

        // when.
        userService.updateStatusByIds(List.of(alice.id(), bob.id()), UserStatus.ACTIVE);

        // then.
        assertThat(userRepository.findById(alice.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(userRepository.findById(bob.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void updateStatusByIds_shouldBeIdempotent() {
        // given.
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        userService.updateStatusByIds(List.of(existing.id()), UserStatus.ACTIVE);

        // then.
        assertThat(userRepository.findById(existing.id()).orElseThrow().status())
                .isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void updateStatusByIds_shouldNotUpdateAnyUser_WhenSomeIdsDoNotExist() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        userService.createLocal("bob", null, null, "bob@example.com", "p", Set.of(roleId("VIEWER")));

        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.updateStatusByIds(
                        List.of(alice.id(), bob.id(), "non-existent-id"), UserStatus.SUSPENDED))
                // then.
                .isInstanceOf(UserNotFoundException.class);

        assertThat(userRepository.findById(alice.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(userRepository.findById(bob.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void updateStatusByIds_shouldThrowUserInvalidValue_WhenIdsIsEmpty() {
        // when.
        assertThatThrownBy(() -> userService.updateStatusByIds(List.of(), UserStatus.ACTIVE))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
    }

    @Test
    void updateStatusByIds_shouldThrowUserInvalidValue_WhenStatusIsNull() {
        // given.
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.updateStatusByIds(List.of(existing.id()), null))
                // then.
                .isInstanceOf(UserInvalidValueException.class);
        assertThat(userRepository.findById(existing.id()).orElseThrow().status())
                .isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void updateStatusByIds_shouldRejectOidcUser() {
        // given.
        userService.createFromOidc("bob", null, null, null, "hash-bob", "VIEWER");
        UserEntity existing = userRepository.findByUsername("bob").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.updateStatusByIds(List.of(existing.id()), UserStatus.SUSPENDED))
                // then.
                .isInstanceOf(UserStatusChangeNotAllowedException.class);
        assertThat(userRepository.findById(existing.id()).orElseThrow().status())
                .isEqualTo(existing.status());
    }

    @Test
    void updateStatusByIds_shouldNotUpdateAnyUser_WhenSomeUserIsNotLocal() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        userService.createFromOidc("bob", null, null, null, "hash-bob", "VIEWER");

        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.updateStatusByIds(List.of(alice.id(), bob.id()), UserStatus.SUSPENDED))
                // then.
                .isInstanceOf(UserStatusChangeNotAllowedException.class);

        assertThat(userRepository.findById(alice.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(userRepository.findById(bob.id()).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void updateUserPatch_shouldUpdateAllProvidedFields() {
        userService.createLocal("oldName", "First", "Last", "old@example.com", "oldPass", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("oldName").orElseThrow();

        // when.
        userService.updateUserPatch(
                existing.id(),
                "newName",
                "First",
                "Last",
                "new@example.com",
                "newPass",
                Set.of(roleId("ADMIN"), roleId("EDITOR")),
                null);

        // then.
        UserEntity updated = userRepository.findById(existing.id()).orElseThrow();
        assertThat(updated.username()).isEqualTo("newName");
        assertThat(updated.firstName()).isEqualTo("First");
        assertThat(updated.lastName()).isEqualTo("Last");
        assertThat(updated.email()).isEqualTo("new@example.com");
        assertThat(userService.findRolesByUserId(updated.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactlyInAnyOrder("ADMIN", "EDITOR");
        assertThat(passwordEncoder.matches("newPass", updated.password())).isTrue();
    }

    @Test
    void updateUserPatch_shouldUpdateAllProvidedFields_PasswordIsNotProvided() {
        // given.
        String oldPassword = "oldPass";
        userService.createLocal("oldName", null, null, "old@example.com", oldPassword, Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("oldName").orElseThrow();

        // when.
        userService.updateUserPatch(
                existing.id(),
                "newName",
                null,
                null,
                "new@example.com",
                null,
                Set.of(roleId("ADMIN"), roleId("EDITOR")),
                null);

        // then.
        UserEntity updated = userRepository.findById(existing.id()).orElseThrow();
        assertThat(updated.username()).isEqualTo("newName");
        assertThat(updated.email()).isEqualTo("new@example.com");
        assertThat(userService.findRolesByUserId(updated.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactlyInAnyOrder("ADMIN", "EDITOR");
        assertThat(passwordEncoder.matches(oldPassword, updated.password())).isTrue();
    }

    @Test
    void updateUserPatch_shouldHashNewPassword() {
        userService.createLocal("alice", null, null, "a@example.com", "oldPass", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        userService.updateUserPatch(
                existing.id(), existing.username(), null, null, null, "newPass", Set.of(roleId("VIEWER")), null);

        // then.
        UserEntity updated = userRepository.findById(existing.id()).orElseThrow();
        assertThat(updated.password()).isNotEqualTo("newPass"); // Hash password
        assertThat(passwordEncoder.matches("newPass", updated.password())).isTrue();
    }

    @Test
    void updateUserPatch_shouldRollBackWhenOneRoleIdIsUnknown() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when. / then.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        existing.id(), "changed", null, null, null, null, Set.of(roleId("ADMIN"), "unknown-id"), null))
                .isInstanceOf(UserRoleNotFoundException.class);

        UserEntity untouched = userRepository.findById(existing.id()).orElseThrow();
        assertThat(untouched.username()).isEqualTo(existing.username());
        assertThat(userService.findRolesByUserId(untouched.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
    }

    @Test
    void updateUserPatch_shouldThrowWhenUsernameIsBlank() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when. / then.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        existing.id(), "   ", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")), null))
                .isInstanceOf(UserInvalidValueException.class);

        UserEntity untouched = userRepository.findById(existing.id()).orElseThrow();
        assertThat(untouched.username()).isEqualTo("alice");
    }

    @Test
    void updateUserPatch_shouldThrowWhenEmailIsBlank() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when. / then.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        existing.id(), "alice", null, null, "   ", "p", Set.of(roleId("VIEWER")), null))
                .isInstanceOf(UserInvalidValueException.class);

        UserEntity untouched = userRepository.findById(existing.id()).orElseThrow();
        assertThat(untouched.email()).isEqualTo("a@example.com");
    }

    @Test
    void updateUserPatch_shouldThrowWhenPasswordIsBlank() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when. / then.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        existing.id(), "alice", null, null, "alice@example.com", "   ", Set.of(roleId("VIEWER")), null))
                .isInstanceOf(UserInvalidValueException.class);

        UserEntity untouched = userRepository.findById(existing.id()).orElseThrow();
        assertThat(untouched.password()).isEqualTo(existing.password());
    }

    @Test
    void updateUserPatch_shouldThrowWhenRolesAreEmpty() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when. / then.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        existing.id(), "alice", null, null, "alice@example.com", "p", Set.of(), null))
                .isInstanceOf(UserInvalidValueException.class);

        UserEntity untouched = userRepository.findById(existing.id()).orElseThrow();
        assertThat(userService.findRolesByUserId(untouched.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
    }

    @Test
    void updateUserPatch_shouldThrowWhenRolesContainBlank() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when. / then.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        existing.id(),
                        "alice",
                        null,
                        null,
                        "alice@example.com",
                        "p",
                        Set.of(roleId("VIEWER"), "   "),
                        null))
                .isInstanceOf(UserInvalidValueException.class);

        UserEntity untouched = userRepository.findById(existing.id()).orElseThrow();
        assertThat(userService.findRolesByUserId(untouched.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
    }

    @Test
    void updateUserPatch_shouldThrowWhenUsernameAlreadyExists() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        userService.createLocal("bob", null, null, "bob@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        bob.id(), "alice", null, null, "bob@example.com", null, Set.of(roleId("VIEWER")), null))
                // then.
                .isInstanceOf(UsernameAlreadyExistsException.class);

        UserEntity untouched = userRepository.findById(bob.id()).orElseThrow();
        assertThat(untouched.username()).isEqualTo("bob");
    }

    @Test
    void updateUserPatch_shouldThrowWhenUsernameIsReservedForSuperAdmin() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        alice.id(),
                        superAdminConfiguration.getUsername(),
                        null,
                        null,
                        "alice@example.com",
                        null,
                        Set.of(roleId("VIEWER")),
                        null))
                // then.
                .isInstanceOf(UsernameAlreadyExistsException.class);

        UserEntity untouched = userRepository.findById(alice.id()).orElseThrow();
        assertThat(untouched.username()).isEqualTo("alice");
    }

    @Test
    void updateUserPatch_shouldThrowWhenEmailAlreadyExists() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        userService.createLocal("bob", null, null, "bob@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity bob = userRepository.findByUsername("bob").orElseThrow();

        // when.
        assertThatThrownBy(() -> userService.updateUserPatch(
                        bob.id(), "bob", null, null, "alice@example.com", null, Set.of(roleId("VIEWER")), null))
                // then.
                .isInstanceOf(EmailAlreadyExistsException.class);

        UserEntity untouched = userRepository.findById(bob.id()).orElseThrow();
        assertThat(untouched.email()).isEqualTo("bob@example.com");
    }

    @Test
    void updateUserPatch_shouldAllowUserToKeepItsOwnUsernameAndEmail() {
        // given.
        userService.createLocal("alice", null, null, "alice@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity alice = userRepository.findByUsername("alice").orElseThrow();

        // when.
        userService.updateUserPatch(
                alice.id(), "alice", null, null, "alice@example.com", null, Set.of(roleId("ADMIN")), null);

        // then.
        UserEntity updated = userRepository.findById(alice.id()).orElseThrow();
        assertThat(updated.username()).isEqualTo("alice");
        assertThat(updated.email()).isEqualTo("alice@example.com");
        assertThat(userService.findRolesByUserId(updated.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("ADMIN");
    }

    @Test
    void updateUserPatch_shouldReplaceRolesCompletely() {
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        userService.updateUserPatch(
                existing.id(),
                existing.username(),
                null,
                null,
                existing.email(),
                "newPass",
                Set.of(roleId("ADMIN")),
                null);

        // then.
        UserEntity updated = userRepository.findById(existing.id()).orElseThrow();
        assertThat(userService.findRolesByUserId(updated.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("ADMIN");
        assertThat(passwordEncoder.matches("newPass", updated.password())).isTrue();
    }

    @Test
    void createLocal_shouldGrantRolesThroughUsersRolesTable() {
        // when.
        userService.createLocal("alice", null, null, "alice@example.com", "plainPass", Set.of(roleId("ADMIN")));

        // then.
        UserEntity saved = userRepository.findByUsername("alice").orElseThrow();
        assertThat(userService.findRolesByUserId(saved.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("ADMIN");
    }

    @Test
    void createFromOidc_shouldGrantRolesThroughUsersRolesTable() {
        // when.
        userService.createFromOidc("bob", null, null, "bob@example.com", "hash-bob", "VIEWER");

        // then.
        UserEntity saved = userRepository.findByUsername("bob").orElseThrow();
        assertThat(userService.findRolesByUserId(saved.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactly("VIEWER");
    }

    @Test
    void updateUserPatch_shouldReplaceRolesInUsersRolesTableRatherThanAddToThem() {
        // given.
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("VIEWER")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        userService.updateUserPatch(
                existing.id(),
                existing.username(),
                null,
                null,
                existing.email(),
                null,
                Set.of(roleId("ADMIN"), roleId("EDITOR")),
                null);

        // then.
        assertThat(userService.findRolesByUserId(existing.id()))
                .extracting(UserRepository.UserRole::roleName)
                .containsExactlyInAnyOrder("ADMIN", "EDITOR");
    }

    @Test
    void deleteByIds_shouldRevokeRoles() {
        // given.
        userService.createLocal("alice", null, null, "a@example.com", "p", Set.of(roleId("ADMIN")));
        UserEntity existing = userRepository.findByUsername("alice").orElseThrow();

        // when.
        userService.deleteByIds(List.of(existing.id()));

        // then.
        assertThat(userService.findRolesByUserId(existing.id())).isEmpty();
    }

    private String roleId(String name) {
        return roleRepository.findIdByName(name).orElseThrow();
    }
}
