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

import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import com.axelixlabs.axelix.master.exception.auth.AuthenticationException;
import com.axelixlabs.axelix.master.mcp.McpEndpoint;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DefaultMcpEndpointResolver}.
 *
 * @author Mikhail Polivakha
 */
class DefaultMcpEndpointResolverTest {

    private final DefaultMcpEndpointResolver subject = new DefaultMcpEndpointResolver(new JsonMapper());

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t\r\n"})
    void shouldReturnEmptyWhenRequestBodyIsBlank(String request) {
        // when.
        Optional<McpEndpoint> result = subject.resolve(request);

        // then.
        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @MethodSource(value = "endpointMapping")
    void shouldResolveEndpointForToolsCallRequest(String toolName, McpEndpoint expectedEndpoint) {
        // given.
        String request = """
                {
                  "jsonrpc": "2.0",
                  "id": 1,
                  "method": "tools/call",
                  "params": {
                    "name": "%s",
                    "arguments": {}
                  }
                }
                """.formatted(toolName);

        // when.
        Optional<McpEndpoint> result = subject.resolve(request);

        // then.
        assertThat(result).contains(expectedEndpoint);
    }

    @Test
    void shouldReturnEmptyWhenMethodIsNotToolCallAndNotEndpointName() {
        // given.
        String request = """
                {
                  "jsonrpc": "2.0",
                  "id": 1,
                  "method": "tools/list"
                }
                """;

        // when.
        Optional<McpEndpoint> result = subject.resolve(request);

        // then.
        assertThat(result).isEmpty();
    }

    @Test
    void shouldThrowAuthenticationExceptionWhenRequestBodyIsInvalidJson() {
        // given.
        String request = "{ invalid";

        // when.
        // then.
        assertThatThrownBy(() -> subject.resolve(request)).isInstanceOf(AuthenticationException.class);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"jsonrpc\":\"2.0\",\"id\":1}",
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{}}",
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"error\":{\"code\":-32603,\"message\":\"Internal error\"}}"
            })
    void shouldReturnEmptyWhenMethodIsMissing(String request) {
        // when.
        Optional<McpEndpoint> result = subject.resolve(request);

        // then.
        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "123", "true", "[]", "{}"})
    void shouldThrowAuthenticationExceptionWhenMethodIsNotString(String method) {
        // given.
        String request = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":" + method + "}";

        // when.
        // then.
        assertThatThrownBy(() -> subject.resolve(request)).isInstanceOf(AuthenticationException.class);
    }

    @Test
    void shouldThrowAuthenticationExceptionWhenToolCallHasNoToolName() {
        // given.
        String request = """
                {
                  "jsonrpc": "2.0",
                  "id": 1,
                  "method": "tools/call",
                  "params": {
                    "arguments": {}
                  }
                }
                """;

        // when.
        // then.
        assertThatThrownBy(() -> subject.resolve(request)).isInstanceOf(AuthenticationException.class);
    }

    public static Stream<Arguments> endpointMapping() {
        return Stream.of(
                Arguments.of(McpEndpoints.BEANS_FEED_TOOL_NAME, McpEndpoints.BEANS_FEED),
                Arguments.of(McpEndpoints.ENVIRONMENT_FEED_TOOL_NAME, McpEndpoints.ENVIRONMENT),
                Arguments.of(McpEndpoints.CONFIG_PROPS_FEED_TOOL_NAME, McpEndpoints.CONFIG_PROPS),
                Arguments.of(McpEndpoints.CONDITIONS_FEED_TOOL_NAME, McpEndpoints.CONDITIONS),
                Arguments.of(McpEndpoints.SCHEDULED_TASKS_FEED_TOOL_NAME, McpEndpoints.SCHEDULED_TASKS),
                Arguments.of(McpEndpoints.SCHEDULED_TASK_HISTORY_TOOL_NAME, McpEndpoints.SCHEDULED_TASK_HISTORY),
                Arguments.of(McpEndpoints.EXECUTE_SCHEDULED_TASK_TOOL_NAME, McpEndpoints.EXECUTE_SCHEDULED_TASK),
                Arguments.of(McpEndpoints.WALLBOARD_TOOL_NAME, McpEndpoints.WALLBOARD),
                Arguments.of(McpEndpoints.CACHES_FEED_TOOL_NAME, McpEndpoints.ALL_CACHES),
                Arguments.of(McpEndpoints.CLEAR_ALL_CACHES_TOOL_NAME, McpEndpoints.CLEAR_ALL_CACHES),
                Arguments.of(McpEndpoints.CLEAR_SPECIFIC_CACHE_TOOL_NAME, McpEndpoints.CLEAR_SPECIFIC_CACHE),
                Arguments.of(McpEndpoints.TRANSACTIONS_PROFILE_TOOL_NAME, McpEndpoints.TRANSACTIONS_PROFILE),
                Arguments.of(McpEndpoints.LOG_ENTRIES_TAIL_TOOL_NAME, McpEndpoints.LOG_ENTRIES_TAIL),
                Arguments.of(McpEndpoints.QUARTZ_SCHEDULERS_TOOL_NAME, McpEndpoints.QUARTZ_SCHEDULERS),
                Arguments.of(McpEndpoints.QUARTZ_JOBS_TOOL_NAME, McpEndpoints.QUARTZ_JOBS),
                Arguments.of(McpEndpoints.QUARTZ_EXECUTION_HISTORY_TOOL_NAME, McpEndpoints.QUARTZ_EXECUTION_HISTORY),
                Arguments.of(
                        McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY_TOOL_NAME,
                        McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY),
                Arguments.of(McpEndpoints.EXECUTE_QUARTZ_JOB_TOOL_NAME, McpEndpoints.EXECUTE_QUARTZ_JOB),
                Arguments.of(McpEndpoints.EXECUTE_QUARTZ_TRIGGER_TOOL_NAME, McpEndpoints.EXECUTE_QUARTZ_TRIGGER),
                Arguments.of(McpEndpoints.PAUSE_QUARTZ_JOB_TOOL_NAME, McpEndpoints.PAUSE_QUARTZ_JOB),
                Arguments.of(McpEndpoints.RESUME_QUARTZ_JOB_TOOL_NAME, McpEndpoints.RESUME_QUARTZ_JOB),
                Arguments.of(McpEndpoints.PAUSE_QUARTZ_TRIGGER_TOOL_NAME, McpEndpoints.PAUSE_QUARTZ_TRIGGER),
                Arguments.of(McpEndpoints.RESUME_QUARTZ_TRIGGER_TOOL_NAME, McpEndpoints.RESUME_QUARTZ_TRIGGER),
                Arguments.of(
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION_TOOL_NAME,
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION),
                Arguments.of(
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME,
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL),
                Arguments.of(
                        McpEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION_TOOL_NAME,
                        McpEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION),
                Arguments.of(
                        McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS_TOOL_NAME,
                        McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS));
    }
}
