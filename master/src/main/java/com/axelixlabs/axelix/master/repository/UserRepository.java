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
package com.axelixlabs.axelix.master.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

import com.axelixlabs.axelix.master.domain.iam.UserEntity;
import com.axelixlabs.axelix.master.domain.iam.UserStatus;

/**
 * Repository for {@link UserEntity} aggregate.
 *
 * @author Sergey Cherkasov
 * @author Vyacheslav Yanin
 */
public interface UserRepository extends ListCrudRepository<UserEntity, String> {

    Optional<UserEntity> findByUsername(@Param("username") String username);

    Optional<UserEntity> findByEmail(@Param("email") String email);

    Optional<UserEntity> findByOidcSubject(@Param("oidcSubject") String oidcSubject);

    @Query("SELECT r.name FROM users_roles ur JOIN roles r ON r.id = ur.role_id WHERE ur.user_id = :userId")
    List<String> findRoleNamesByUserId(@Param("userId") String userId);

    @Query("SELECT ur.user_id AS user_id, r.name AS role_name FROM users_roles ur JOIN roles r ON r.id = ur.role_id")
    List<UserRoleName> findAllUserRoleNames();

    /**
     * Counts users per persisted role. A role that nobody holds is returned with a count of zero, and a user who
     * holds several roles is counted once for each of them.
     */
    @Query("""
        SELECT r.name AS role, COUNT(ur.user_id) AS users_count
        FROM roles r
        LEFT JOIN users_roles ur ON ur.role_id = r.id
        GROUP BY r.id, r.name
        ORDER BY r.name
        """)
    List<RoleUsersCount> countUsersByRole();

    /**
     * @return the amount of rows affected
     */
    @Modifying
    @Query("INSERT INTO users_roles (user_id, role_id) SELECT :userId, r.id FROM roles r WHERE r.name = :roleName")
    int attachRole(@Param("userId") String userId, @Param("roleName") String roleName);

    /**
     * @return the amount of rows affected (should equal {@code roleNames.size()} when every role exists)
     */
    @Modifying
    @Query("""
        INSERT INTO users_roles (user_id, role_id)
        SELECT :userId, r.id FROM roles r WHERE r.name IN (:roleNames)
        """)
    int bulkAttachRoles(@Param("userId") String userId, @Param("roleNames") Set<String> roleNames);

    @Modifying
    @Query("""
        INSERT INTO users_roles (user_id, role_id)
        SELECT :userId, r.id FROM roles r WHERE r.id IN (:roleIds)
        """)
    int bulkAttachRolesByIds(@Param("userId") String userId, @Param("roleIds") Collection<String> roleIds);

    @Modifying
    @Query("DELETE FROM users_roles WHERE user_id = :userId")
    void deleteUserRolesMappings(@Param("userId") String userId);

    @Modifying
    @Query("DELETE FROM users_roles WHERE user_id IN (:userIds)")
    void deleteUserRolesMappingsByUserIds(@Param("userIds") Collection<String> userIds);

    @Modifying
    @Query("DELETE FROM users WHERE id IN (:ids)")
    int deleteByIds(@Param("ids") Collection<String> ids);

    @Modifying
    @Query("UPDATE users SET last_login_at = :lastLoginAt WHERE username = :username")
    void updateLastLoginAt(@Param("username") String username, @Param("lastLoginAt") Instant lastLoginAt);

    @Modifying
    @Query("UPDATE users SET status = :status WHERE id IN (:ids)")
    int updateStatusByIds(@Param("ids") Collection<String> ids, @Param("status") UserStatus status);

    @Modifying
    @Query("""
        UPDATE users
        SET
                username = :username,
                first_name = :firstName,
                last_name = :lastName,
                email = :email,
                password = COALESCE(:password, password),
                last_login_at = COALESCE(:lastLoginAt, last_login_at)
        WHERE id = :id
        """)
    void updateUserPatch(
            @Param("id") String id,
            @Param("username") String username,
            @Param("firstName") @Nullable String firstName,
            @Param("lastName") @Nullable String lastName,
            @Param("email") @Nullable String email,
            @Param("password") @Nullable String password,
            @Param("lastLoginAt") @Nullable Instant lastLoginAt);

    /**
     * Single role assignment, used to read the assignments of many users at once without a query per user.
     *
     * @param userId   Identifier of the user the role is granted to.
     * @param roleName Name of the granted role.
     *
     * @author Sergey Cherkasov
     */
    record UserRoleName(String userId, String roleName) {}

    /**
     * How many users hold a single role.
     *
     * @param role       Name of the role.
     * @param usersCount Number of users who hold it.
     */
    record RoleUsersCount(String role, int usersCount) {}
}
