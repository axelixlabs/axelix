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

import java.util.Map;
import java.util.Optional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.axelixlabs.axelix.master.exception.auth.AuthenticationException;
import com.axelixlabs.axelix.master.mcp.McpEndpoint;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;

/**
 * Default implementation of {@link McpEndpointResolver}.
 *
 * @author Mikhail Polivakha
 */
public class DefaultMcpEndpointResolver implements McpEndpointResolver {

    private static final String TOOLS_CALL_METHOD = "tools/call";
    private static final String METHOD_JSON_FIELD = "method";

    private static final String PARSING_ERROR = "Unable to parse the incoming JSON-RPC request from the AI Agent";

    private static final Map<String, McpEndpoint> ENDPOINT_MAPPING = Map.ofEntries(
            Map.entry(McpEndpoints.BEANS_FEED_TOOL_NAME, McpEndpoints.BEANS_FEED),
            Map.entry(McpEndpoints.ENVIRONMENT_FEED_TOOL_NAME, McpEndpoints.ENVIRONMENT),
            Map.entry(McpEndpoints.CONFIG_PROPS_FEED_TOOL_NAME, McpEndpoints.CONFIG_PROPS),
            Map.entry(McpEndpoints.CONDITIONS_FEED_TOOL_NAME, McpEndpoints.CONDITIONS),
            Map.entry(McpEndpoints.SCHEDULED_TASKS_FEED_TOOL_NAME, McpEndpoints.SCHEDULED_TASKS),
            Map.entry(McpEndpoints.SCHEDULED_TASK_HISTORY_TOOL_NAME, McpEndpoints.SCHEDULED_TASK_HISTORY),
            Map.entry(McpEndpoints.EXECUTE_SCHEDULED_TASK_TOOL_NAME, McpEndpoints.EXECUTE_SCHEDULED_TASK),
            Map.entry(McpEndpoints.WALLBOARD_TOOL_NAME, McpEndpoints.WALLBOARD),
            Map.entry(McpEndpoints.CACHES_FEED_TOOL_NAME, McpEndpoints.ALL_CACHES),
            Map.entry(McpEndpoints.CLEAR_ALL_CACHES_TOOL_NAME, McpEndpoints.CLEAR_ALL_CACHES),
            Map.entry(McpEndpoints.CACHE_KEY_EXISTS_TOOL_NAME, McpEndpoints.CACHE_KEY_EXISTS),
            Map.entry(McpEndpoints.EVICT_CACHE_ENTRY_TOOL_NAME, McpEndpoints.EVICT_CACHE_ENTRY),
            Map.entry(McpEndpoints.CLEAR_SPECIFIC_CACHE_TOOL_NAME, McpEndpoints.CLEAR_SPECIFIC_CACHE),
            Map.entry(McpEndpoints.TRANSACTIONS_PROFILE_TOOL_NAME, McpEndpoints.TRANSACTIONS_PROFILE),
            Map.entry(McpEndpoints.ENTITIES_PROFILE_TOOL_NAME, McpEndpoints.ENTITIES_PROFILE),
            Map.entry(McpEndpoints.LOG_ENTRIES_TAIL_TOOL_NAME, McpEndpoints.LOG_ENTRIES_TAIL),
            Map.entry(McpEndpoints.QUARTZ_SCHEDULERS_TOOL_NAME, McpEndpoints.QUARTZ_SCHEDULERS),
            Map.entry(McpEndpoints.QUARTZ_JOBS_TOOL_NAME, McpEndpoints.QUARTZ_JOBS),
            Map.entry(McpEndpoints.QUARTZ_EXECUTION_HISTORY_TOOL_NAME, McpEndpoints.QUARTZ_EXECUTION_HISTORY),
            Map.entry(
                    McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY_TOOL_NAME,
                    McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY),
            Map.entry(McpEndpoints.EXECUTE_QUARTZ_JOB_TOOL_NAME, McpEndpoints.EXECUTE_QUARTZ_JOB),
            Map.entry(McpEndpoints.EXECUTE_QUARTZ_TRIGGER_TOOL_NAME, McpEndpoints.EXECUTE_QUARTZ_TRIGGER),
            Map.entry(McpEndpoints.PAUSE_QUARTZ_JOB_TOOL_NAME, McpEndpoints.PAUSE_QUARTZ_JOB),
            Map.entry(McpEndpoints.RESUME_QUARTZ_JOB_TOOL_NAME, McpEndpoints.RESUME_QUARTZ_JOB),
            Map.entry(McpEndpoints.PAUSE_QUARTZ_TRIGGER_TOOL_NAME, McpEndpoints.PAUSE_QUARTZ_TRIGGER),
            Map.entry(McpEndpoints.RESUME_QUARTZ_TRIGGER_TOOL_NAME, McpEndpoints.RESUME_QUARTZ_TRIGGER),
            Map.entry(
                    McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION_TOOL_NAME,
                    McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION),
            Map.entry(
                    McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME, McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL),
            Map.entry(
                    McpEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION_TOOL_NAME,
                    McpEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION),
            Map.entry(
                    McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS_TOOL_NAME,
                    McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS));

    private final JsonMapper jsonMapper;

    public DefaultMcpEndpointResolver(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    @SuppressWarnings("PMD.CyclomaticComplexity")
    public Optional<McpEndpoint> resolve(String mcpJsonRpcRequest) throws AuthenticationException {
        if (mcpJsonRpcRequest.isBlank()) {
            return Optional.empty();
        }

        final JsonNode root;

        try {
            root = jsonMapper.readTree(mcpJsonRpcRequest);
        } catch (RuntimeException e) {
            throw new AuthenticationException(PARSING_ERROR);
        }

        JsonNode methodNode = root.path(METHOD_JSON_FIELD);

        if (methodNode.isMissingNode()) {
            return Optional.empty();
        }

        if (!methodNode.isString()) {
            throw new AuthenticationException(PARSING_ERROR);
        }

        String method = methodNode.asString();

        if (TOOLS_CALL_METHOD.equals(method)) {

            JsonNode endpointNameNode = root.path("params").path("name");

            if (!endpointNameNode.isString()) {
                throw new AuthenticationException(PARSING_ERROR);
            }

            return Optional.ofNullable(ENDPOINT_MAPPING.get(endpointNameNode.asString()));
        }

        return Optional.empty();
    }
}
