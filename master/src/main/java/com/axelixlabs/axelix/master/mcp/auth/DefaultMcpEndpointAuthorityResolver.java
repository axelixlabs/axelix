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
package com.axelixlabs.axelix.master.mcp.auth;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.axelixlabs.axelix.master.domain.auth.Authority;
import com.axelixlabs.axelix.master.mcp.McpEndpoint;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;

/**
 * Default implementation of {@link McpEndpointAuthorityResolver} that hosts the mapping in-memory.
 *
 * @author Mikhail Polivakha
 */
public class DefaultMcpEndpointAuthorityResolver implements McpEndpointAuthorityResolver {

    private static final Map<McpEndpoint, Authority> MAPPING;

    // TODO: Static configuration like here is not extensible at all. That is not going to work for unified distro
    /*
    TODO:

    using codenames of authorities here is purely wrong. The authorities are NOT identified by their codename, but rather
    by an ID, so this reference is going to potentially break. We need to reference authorities by their IDs.

    The ultimate solution for the problem I guess would be to store that kind of mapping in the database.
    */
    static {
        MAPPING = new HashMap<>(3);
        MAPPING.put(McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY, () -> "quartz:write");
        MAPPING.put(McpEndpoints.EXECUTE_QUARTZ_JOB, () -> "quartz:write");
        MAPPING.put(McpEndpoints.EXECUTE_QUARTZ_TRIGGER, () -> "quartz:write");
        MAPPING.put(McpEndpoints.PAUSE_QUARTZ_JOB, () -> "quartz:write");
        MAPPING.put(McpEndpoints.RESUME_QUARTZ_JOB, () -> "quartz:write");
        MAPPING.put(McpEndpoints.PAUSE_QUARTZ_TRIGGER, () -> "quartz:write");
        MAPPING.put(McpEndpoints.RESUME_QUARTZ_TRIGGER, () -> "quartz:write");
        MAPPING.put(McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION, () -> "quartz:write");
        MAPPING.put(McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL, () -> "quartz:write");
        MAPPING.put(McpEndpoints.EXECUTE_SCHEDULED_TASK, () -> "scheduled-tasks:write");
        MAPPING.put(McpEndpoints.CLEAR_ALL_CACHES, () -> "caches:clear");
        MAPPING.put(McpEndpoints.EVICT_CACHE_ENTRY, () -> "caches:clear");
        MAPPING.put(McpEndpoints.CLEAR_SPECIFIC_CACHE, () -> "caches:clear");
    }

    @Override
    public Optional<Authority> resolve(McpEndpoint endpoint) {
        return Optional.ofNullable(MAPPING.get(endpoint));
    }
}
