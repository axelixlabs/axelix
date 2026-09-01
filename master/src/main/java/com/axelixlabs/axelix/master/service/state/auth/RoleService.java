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

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.NullMarked;

import com.axelixlabs.axelix.master.domain.auth.Role;
import com.axelixlabs.axelix.master.repository.RoleRepository;
import com.axelixlabs.axelix.master.service.auth.basic.SuperAdminUserAuthenticator;

/**
 * Service that resolves the roles Axelix Master knows about.
 *
 * <p>Roles are stored in the database: the built-in {@code ADMIN}, {@code EDITOR} and {@code VIEWER} roles are
 * inserted by a Liquibase migration, any other role is created by Axelix Enterprise. Note that the internal
 * {@link SuperAdminUserAuthenticator#SUPER_ADMIN_ROLE_NAME} role is <strong>not</strong>
 * resolvable through this service: it is never persisted and never assigned to a managed user.</p>
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 */
@NullMarked
public interface RoleService {

    /**
     * Looks up a role by its exact name.
     *
     * @throws IllegalStateException in case implementation cannot assemble the {@link Role} due to the fact that
     *                               its state is corrupted for any reason, e.g. the graph roles of the given user
     *                               contains the cycle.
     *
     * @param name Name of the role to look up.
     * @return The role, or {@link Optional#empty()} if no role with such a name exists.
     */
    Optional<Role> findByName(String name) throws IllegalStateException;

    /**
     * Looks up the id of a role by its exact name.
     *
     * @param roleName Name of the role to look up.
     * @return The id of the role, or {@link Optional#empty()} if no role with such a name exists.
     */
    Optional<String> findIdByName(String roleName);

    /**
     * Looks up roles that belong to the given user.
     *
     * @throws IllegalStateException in case implementation cannot assemble the {@link Role} due to the fact that
     *                               its state is corrupted for any reason, e.g. the graph roles of the given user
     *                               contains the cycle.
     *
     * @param userId the ID of the user whose roles we want to fetch.
     * @return Roles of the user.
     */
    Set<Role> findRolesOfUser(String userId) throws IllegalStateException;

    /**
     * Returns the feed of all the roles.
     *
     * @return An entry per role, in no particular order.
     */
    List<RoleRepository.RoleProfile> getRolesFeed();
}
