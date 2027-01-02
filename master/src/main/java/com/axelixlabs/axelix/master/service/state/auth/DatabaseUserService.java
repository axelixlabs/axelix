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
package com.axelixlabs.axelix.master.service.state.auth;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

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
import com.axelixlabs.axelix.master.repository.UserRepository;
import com.axelixlabs.axelix.master.repository.UserRepository.UserFeedRow;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/**
 * JDBC-based implementation of {@link UserService} that persists users in a relational database.
 *
 * @author Sergey Cherkasov
 * @author Vyacheslav Yanin
 * @author Nikita Kirillov
 */
@Service
@NullMarked
@Transactional
public class DatabaseUserService implements UserService {

    private final UserRepository userRepository;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;
    private final PasswordEncoder passwordEncoder;
    private final SuperAdminConfigurationProperties superAdminConfiguration;

    public DatabaseUserService(
            UserRepository userRepository,
            JdbcAggregateTemplate jdbcAggregateTemplate,
            PasswordEncoder passwordEncoder,
            SuperAdminConfigurationProperties superAdminConfiguration) {
        this.userRepository = userRepository;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
        this.passwordEncoder = passwordEncoder;
        this.superAdminConfiguration = superAdminConfiguration;
    }

    @Override
    public void createLocal(
            String username,
            @Nullable String firstName,
            @Nullable String lastName,
            @Nullable String email,
            String password,
            Set<String> roleIds)
            throws UserRoleNotFoundException, UserInvalidValueException {

        List<String> requestedRoleIds = requireNonBlankIds(roleIds);

        UserEntity userEntity = new UserEntity(
                UUID.randomUUID().toString(),
                requireNonBlankTrimmed(username),
                normalizeOptional(firstName),
                normalizeOptional(lastName),
                normalizeOptional(email),
                passwordEncoder.encode(requireNonBlankTrimmed(password)),
                null,
                UserOrigin.LOCAL,
                UserStatus.ACTIVE,
                null);

        if (isUsernameReservedForSuperAdmin(userEntity.username())
                || userRepository.findByUsername(userEntity.username()).isPresent()) {
            throw new UsernameAlreadyExistsException(userEntity.username());
        }

        String userEmail = userEntity.email();
        if (userEmail != null && userRepository.findByEmail(userEmail).isPresent()) {
            throw new EmailAlreadyExistsException(userEmail);
        }

        jdbcAggregateTemplate.insert(userEntity);
        grantRolesByIds(userEntity.id(), requestedRoleIds);
    }

    @Override
    public String createFromOidc(
            String username,
            @Nullable String firstName,
            @Nullable String lastName,
            @Nullable String email,
            String oidcSubject,
            String role) {

        UserEntity userEntity = new UserEntity(
                UUID.randomUUID().toString(),
                requireNonBlankTrimmed(username),
                normalizeOptional(firstName),
                normalizeOptional(lastName),
                normalizeOptional(email),
                null,
                requireNonBlankTrimmed(oidcSubject),
                UserOrigin.OIDC,
                UserStatus.ACTIVE,
                Instant.now()); // the assumption is that the user is created during the initial login

        if (isUsernameReservedForSuperAdmin(userEntity.username())
                || userRepository.findByUsername(userEntity.username()).isPresent()) {
            throw new UsernameAlreadyExistsException(userEntity.username());
        }

        jdbcAggregateTemplate.insert(userEntity);
        grantRoles(userEntity.id(), Set.of(role));

        return userEntity.id();
    }

    @Override
    public Optional<UserEntity> findByOidcSubject(String oidcSubject) {
        return userRepository.findByOidcSubject(oidcSubject);
    }

    @Override
    public void deleteByIds(Collection<String> ids) {
        List<String> requestedIds = requireNonBlankIds(ids);

        userRepository.deleteUserRolesMappingsByUserIds(requestedIds);
        int rowsAffected = userRepository.deleteByIds(requestedIds);

        if (rowsAffected != requestedIds.size()) {
            throw new UserNotFoundException(requestedIds);
        }
    }

    @Override
    public UsersFeedResponse getUsersFeed(UserFilters filters) {
        int page = filters.page();
        int size = filters.size();
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Page must be non-negative and size must be between 1 and 100");
        }

        String term = filters.search()
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        Set<String> statuses = filters.statuses();
        Set<String> origins = filters.origins();
        Set<String> roleIds = filters.roleIds();
        List<UserFeedRow> rows = userRepository.findUsersFeed(
                "%" + term + "%",
                statuses.isEmpty() ? Set.of("ACTIVE", "DORMANT", "SUSPENDED") : statuses,
                origins.isEmpty() ? Set.of("LOCAL", "OIDC") : origins,
                roleIds.isEmpty(),
                roleIds.isEmpty() ? Set.of("") : roleIds, // Keep IN (:roleIds) valid even when the filter is off.
                Instant.now().minus(90, ChronoUnit.DAYS),
                size,
                (long) page * size);

        Map<UserEntity, Set<UserRepository.UserRole>> users = new LinkedHashMap<>();
        for (UserFeedRow row : rows) {
            UserEntity account = row.user();
            if (account == null) {
                continue;
            }
            Set<UserRepository.UserRole> roles = users.computeIfAbsent(account, key -> new LinkedHashSet<>());
            if (row.roleId() != null && row.roleName() != null) {
                roles.add(new UserRepository.UserRole(account.id(), row.roleId(), row.roleName()));
            }
        }

        UserFeedRow totals = rows.getFirst();
        return new UsersFeedResponse(
                users.entrySet().stream()
                        .map(entry -> UserResponse.from(entry.getKey(), entry.getValue()))
                        .toList(),
                page,
                size,
                totals.totalMatchingCount(),
                new UsersFeedResponse.Metrics(
                        totals.total(), totals.localCount(), totals.suspended(), totals.dormant()));
    }

    @Override
    public Optional<UserEntity> findUserByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    @Override
    public Optional<UserEntity> findUserById(String id) {
        return userRepository.findById(id);
    }

    @Override
    public Set<UserRepository.UserRole> findRolesByUserId(String userId) {
        return Set.copyOf(userRepository.findRolesByUserId(userId));
    }

    @Override
    public void updateLastLoginAt(String username) {
        userRepository.updateLastLoginAt(username, Instant.now());
    }

    @Override
    public void updateStatusByIds(Collection<String> ids, UserStatus status) {
        if (status == null) {
            throw new UserInvalidValueException(null);
        }

        List<String> requestedIds = requireNonBlankIds(ids);
        List<UserEntity> users = userRepository.findAllById(requestedIds);

        if (users.size() != requestedIds.size()) {
            throw new UserNotFoundException(requestedIds);
        }

        for (UserEntity user : users) {
            if (user.userOrigin() != UserOrigin.LOCAL) {
                throw new UserStatusChangeNotAllowedException(user.id(), user.userOrigin());
            }
        }

        userRepository.updateStatusByIds(requestedIds, status);
    }

    private List<String> requireNonBlankIds(Collection<String> ids) {
        if (CollectionUtils.isEmpty(ids) || ids.stream().anyMatch(id -> !StringUtils.hasText(id))) {
            throw new UserInvalidValueException(null);
        }

        return ids.stream().distinct().toList();
    }

    @Override
    @SuppressWarnings("PMD.CyclomaticComplexity")
    public void updateUserPatch(
            String id,
            String username,
            @Nullable String firstName,
            @Nullable String lastName,
            @Nullable String email,
            @Nullable String password,
            Set<String> roleIds,
            @Nullable Instant lastLoginAt)
            throws UserRoleNotFoundException, UserInvalidValueException {

        List<String> requestedRoleIds = requireNonBlankIds(roleIds);

        String normalizedUsername = requireNonBlankTrimmed(username);
        String normalizedFirstName = normalizeOptional(firstName);
        String normalizedLastName = normalizeOptional(lastName);
        String normalizedEmail = normalizeOptional(email);

        if (isUsernameReservedForSuperAdmin(normalizedUsername)
                || userWithSuchUsernameAlreadyExists(id, normalizedUsername)) {
            throw new UsernameAlreadyExistsException(normalizedUsername);
        }

        if (normalizedEmail != null) {
            if (userWithSuchEmailAlreadyExists(id, normalizedEmail)) {
                throw new EmailAlreadyExistsException(normalizedEmail);
            }
        }

        userRepository.updateUserPatch(
                id,
                normalizedUsername,
                normalizedFirstName,
                normalizedLastName,
                normalizedEmail,
                password == null ? null : passwordEncoder.encode(requireNonBlankTrimmed(password)),
                lastLoginAt);

        userRepository.deleteUserRolesMappings(id);
        grantRolesByIds(id, requestedRoleIds);
    }

    private void grantRolesByIds(String userId, List<String> requestedRoleIds) {
        int rowsAffected = userRepository.bulkAttachRolesByIds(userId, requestedRoleIds);
        if (rowsAffected != requestedRoleIds.size()) {
            throw new UserRoleNotFoundException(requestedRoleIds);
        }
    }

    private void grantRoles(String userId, Set<String> roleNames) {
        Set<String> normalizedRoles =
                roleNames.stream().map(this::validateAndNormalizeRole).collect(Collectors.toUnmodifiableSet());

        int rowsAffected = userRepository.bulkAttachRoles(userId, normalizedRoles);

        if (rowsAffected != normalizedRoles.size()) {
            throw new UserRoleNotFoundException(normalizedRoles);
        }
    }

    private String validateAndNormalizeRole(@Nullable String role) throws UserInvalidValueException {
        if (role == null || role.isBlank()) {
            throw new UserInvalidValueException(role);
        }

        return role.trim().toUpperCase(Locale.ROOT);
    }

    private boolean userWithSuchEmailAlreadyExists(String id, String normalizedEmail) {
        return userRepository
                .findByEmail(normalizedEmail)
                .filter(it -> !Objects.equals(it.id(), id))
                .isPresent();
    }

    private boolean userWithSuchUsernameAlreadyExists(String id, String normalizedUsername) {
        return userRepository
                .findByUsername(normalizedUsername)
                .filter(it -> !Objects.equals(it.id(), id))
                .isPresent();
    }

    private boolean isUsernameReservedForSuperAdmin(String username) {
        return superAdminConfiguration.getUsername().equals(username);
    }

    private String requireNonBlankTrimmed(String value) throws UserInvalidValueException {
        if (!value.isBlank()) {
            return value.trim();
        }

        throw new UserInvalidValueException(value);
    }

    @Nullable
    private String normalizeOptional(@Nullable String value) throws UserInvalidValueException {
        return value == null ? null : requireNonBlankTrimmed(value);
    }
}
