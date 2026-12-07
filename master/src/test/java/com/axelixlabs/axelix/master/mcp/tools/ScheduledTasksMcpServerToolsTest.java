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
package com.axelixlabs.axelix.master.mcp.tools;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;

import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskLaunchType;
import com.axelixlabs.axelix.master.domain.ScheduledTaskExecutionResult;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;
import com.axelixlabs.axelix.master.repository.ScheduledTaskExecutionResultRepository;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

class ScheduledTasksMcpServerToolsTest extends AbstractInstanceMcpServerToolsTest {

    @Autowired
    private ScheduledTaskExecutionResultRepository executions;

    @Test
    void shouldReturnSiblingExecutionWithDefaultPagination() {
        // given.
        String id = UUID.randomUUID().toString();
        String taskId = "com.example.Jobs.refresh";
        executions.save(new ScheduledTaskExecutionResult(
                id,
                "com.axelixlabs",
                "test-object-factory-app",
                ANOTHER_INSTANCE_ID,
                "worker",
                taskId,
                Instant.now(),
                120,
                false,
                ScheduledTaskLaunchType.MANUAL,
                "IllegalStateException",
                "failure"));
        try {
            // when.
            String result = callTool(
                    McpEndpoints.SCHEDULED_TASK_HISTORY_TOOL_NAME, Map.of("instanceId", INSTANCE_ID, "taskId", taskId));

            // then.
            assertThatJson(result).inPath("summary.failedRuns").isEqualTo(1);
            assertThatJson(result).inPath("failuresByErrorType[0].errorType").isEqualTo("IllegalStateException");
            assertThatJson(result).inPath("executions[0].instanceId").isEqualTo(ANOTHER_INSTANCE_ID);
            assertThatJson(result).inPath("totalExecutions").isEqualTo(1);
            assertThatJson(result).inPath("page").isEqualTo(0);
            assertThatJson(result).inPath("size").isEqualTo(30);
        } finally {
            executions.deleteById(id);
        }
    }

    @Test
    void shouldReturnRequestedPageWhenTaskHasNoExecutions() {
        // when.
        String result = callTool(
                McpEndpoints.SCHEDULED_TASK_HISTORY_TOOL_NAME,
                Map.of("instanceId", INSTANCE_ID, "taskId", "unrecorded-task", "page", 2, "size", 5));

        // then.
        assertThatJson(result).inPath("executions").isArray().isEmpty();
        assertThatJson(result).inPath("page").isEqualTo(2);
        assertThatJson(result).inPath("size").isEqualTo(5);
    }

    @ParameterizedTest
    @MethodSource("invalidHistoryRequests")
    void shouldRejectInvalidHistoryRequest(String instanceId, int page, int size) {
        // when / then.
        callToolExpectingError(
                McpEndpoints.SCHEDULED_TASK_HISTORY_TOOL_NAME,
                Map.of("instanceId", instanceId, "taskId", "com.example.Jobs.refresh", "page", page, "size", size));
    }

    private static Stream<Arguments> invalidHistoryRequests() {
        return Stream.of(
                Arguments.of(INSTANCE_ID, -1, 1),
                Arguments.of(INSTANCE_ID, 0, 0),
                Arguments.of("unknown-instance", 0, 30));
    }

    @Test
    void shouldExecuteTaskOnlyOnTheSelectedInstance() throws InterruptedException {
        // when.
        String result = callTool(
                McpEndpoints.EXECUTE_SCHEDULED_TASK_TOOL_NAME,
                Map.of("instanceId", INSTANCE_ID, "taskId", "com.example.Jobs.refresh"));

        // then.
        assertThat(result).isEqualTo(DONE_RESPONSE);
        RecordedRequest request = instance.takeRequest();
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getPath()).isEqualTo(ACTUATOR_PATH + "/axelix-scheduled-tasks/execute");
        assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                {"trigger":"com.example.Jobs.refresh"}
                """);
        assertThat(instance.requestCount()).isOne();
        assertThat(anotherInstance.requestCount()).isZero();
    }

    @Test
    void shouldReportAnExecutionRejectedByTheInstance() {
        // given.
        instance.respondWithBadRequest("/axelix-scheduled-tasks/execute");

        // when.
        callToolExpectingError(
                McpEndpoints.EXECUTE_SCHEDULED_TASK_TOOL_NAME,
                Map.of("instanceId", INSTANCE_ID, "taskId", "com.example.Jobs.refresh"));

        // then.
        assertThat(instance.requestCount()).isOne();
    }
}
