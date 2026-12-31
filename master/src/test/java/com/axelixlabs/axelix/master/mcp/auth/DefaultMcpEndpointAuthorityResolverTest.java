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

import com.axelixlabs.axelix.master.domain.auth.Authority;
import com.axelixlabs.axelix.master.mcp.McpEndpoint;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;
import com.axelixlabs.axelix.master.testfixtures.TestAuthorities;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DefaultMcpEndpointAuthorityResolver}.
 *
 * @author Mikhail Polivakha
 */
class DefaultMcpEndpointAuthorityResolverTest {

    private final DefaultMcpEndpointAuthorityResolver subject = new DefaultMcpEndpointAuthorityResolver();

    @ParameterizedTest
    @MethodSource(value = "cachesClearEndpoints")
    void shouldResolveCachesClearAuthorityForCachesClearingEndpoints(McpEndpoint endpoint) {
        // given.
        // when.
        Optional<Authority> result = subject.resolve(endpoint);

        // then.
        assertThat(result.map(Authority::getName)).contains(TestAuthorities.CACHES_CLEAR.getName());
    }

    @Test
    void shouldRequireScheduledTasksWriteAuthorityToExecuteTask() {
        // when.
        Optional<Authority> result = subject.resolve(McpEndpoints.EXECUTE_SCHEDULED_TASK);

        // then.
        assertThat(result.map(Authority::getName)).contains("scheduled-tasks:write");
    }

    @Test
    void shouldReturnEmptyWhenEndpointDoesNotRequireAuthority() {
        // given.
        // when.
        Optional<Authority> result = subject.resolve(McpEndpoints.WALLBOARD);

        // then.
        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("quartzEndpoints")
    void shouldResolveQuartzAuthority(McpEndpoint endpoint, boolean write) {
        // when.
        Optional<Authority> result = subject.resolve(endpoint);

        // then.
        assertThat(result.map(Authority::getName)).isEqualTo(write ? Optional.of("quartz:write") : Optional.empty());
    }

    static Stream<Arguments> quartzEndpoints() {
        return Stream.of(
                Arguments.of(McpEndpoints.QUARTZ_SCHEDULERS, false),
                Arguments.of(McpEndpoints.QUARTZ_JOBS, false),
                Arguments.of(McpEndpoints.QUARTZ_EXECUTION_HISTORY, false),
                Arguments.of(McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY, true),
                Arguments.of(McpEndpoints.EXECUTE_QUARTZ_JOB, true),
                Arguments.of(McpEndpoints.EXECUTE_QUARTZ_TRIGGER, true),
                Arguments.of(McpEndpoints.PAUSE_QUARTZ_JOB, true),
                Arguments.of(McpEndpoints.RESUME_QUARTZ_JOB, true),
                Arguments.of(McpEndpoints.PAUSE_QUARTZ_TRIGGER, true),
                Arguments.of(McpEndpoints.RESUME_QUARTZ_TRIGGER, true),
                Arguments.of(McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION, true),
                Arguments.of(McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL, true),
                Arguments.of(McpEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION, false),
                Arguments.of(McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS, false));
    }

    public static Stream<Arguments> cachesClearEndpoints() {
        return Stream.of(
                Arguments.of(McpEndpoints.CLEAR_ALL_CACHES),
                Arguments.of(McpEndpoints.CLEAR_SPECIFIC_CACHE),
                Arguments.of(McpEndpoints.EVICT_CACHE_ENTRY));
    }
}
