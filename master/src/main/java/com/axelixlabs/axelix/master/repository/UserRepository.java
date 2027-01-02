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
import org.springframework.data.relational.core.mapping.Embedded;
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

    @Query("""
        SELECT ur.user_id, ur.role_id, r.name AS role_name
        FROM users_roles ur JOIN roles r ON r.id = ur.role_id
        WHERE ur.user_id = :userId
        """)
    List<UserRole> findRolesByUserId(@Param("userId") String userId);

    /**
     * Page users before joining their roles. Starting from the totals preserves counts even for an empty page.
     */
    @Query("""
        WITH accounts AS (
            SELECT id, username, first_name, last_name, email, user_origin, status, last_login_at,
                   CASE WHEN status = 'SUSPENDED' THEN 'SUSPENDED'
                        WHEN last_login_at <= :dormantBefore THEN 'DORMANT'
                        ELSE 'ACTIVE' END AS display_status
            FROM users
        ), matching AS (
            SELECT * FROM accounts u
            WHERE display_status IN (:statuses) AND user_origin IN (:origins)
              AND (:search = '%%' OR LOWER(username) LIKE :search ESCAPE '!'
                   OR LOWER(email) LIKE :search ESCAPE '!'
                   OR LOWER(CONCAT(COALESCE(first_name, ''), ' ', COALESCE(last_name, ''))) LIKE :search ESCAPE '!')
              AND (:allRoles OR EXISTS (
                  SELECT 1 FROM users_roles ur
                  WHERE ur.user_id = u.id AND ur.role_id IN (:roleIds)
              ))
        ), totals AS (
            SELECT COUNT(*) AS total,
                   COUNT(CASE WHEN user_origin = 'LOCAL' THEN 1 END) AS local_count,
                   COUNT(CASE WHEN display_status = 'SUSPENDED' THEN 1 END) AS suspended,
                   COUNT(CASE WHEN display_status = 'DORMANT' THEN 1 END) AS dormant,
                   (SELECT COUNT(*) FROM matching) AS total_matching_count
            FROM accounts
        )
        SELECT totals.*, u.*, ur.role_id, r.name AS role_name
        FROM totals
        LEFT JOIN (SELECT * FROM matching ORDER BY username, id LIMIT :size OFFSET :offset) u ON 1 = 1
        LEFT JOIN users_roles ur ON ur.user_id = u.id
        LEFT JOIN roles r ON r.id = ur.role_id
        ORDER BY u.username, u.id, r.name
        """)
    List<UserFeedRow> findUsersFeed(
            @Param("search") String search,
            @Param("statuses") Set<String> statuses,
            @Param("origins") Set<String> origins,
            @Param("allRoles") boolean allRoles,
            @Param("roleIds") Set<String> roleIds,
            @Param("dormantBefore") Instant dormantBefore,
            @Param("size") int size,
            @Param("offset") long offset);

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
     * @param roleId   Identifier of the granted role.
     * @param roleName Name of the granted role.
     *
     * @author Sergey Cherkasov
     */
    record UserRole(String userId, String roleId, String roleName) {}

    record UserFeedRow(
            long total,
            long localCount,
            long suspended,
            long dormant,
            long totalMatchingCount,
            @Embedded.Nullable UserEntity user,
            @Nullable String roleId,
            @Nullable String roleName) {}
}
