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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;
import com.axelixlabs.axelix.master.repository.QuartzExecutionResultRepository;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link QuartzMcpServerTools}.
 *
 * @author Nikita Kirillov
 */
class QuartzMcpServerToolsTest extends AbstractInstanceMcpServerToolsTest {

    @Autowired
    private QuartzExecutionResultRepository executions;

    @AfterEach
    void cleanUpHistory() {
        executions.deleteAll();
    }

    @ParameterizedTest
    @MethodSource("readRequests")
    void shouldReadQuartzData(String tool, String path, Map<String, Object> payload, String body)
            throws InterruptedException {
        // given.
        instance.respondWith(path, body);
        Map<String, Object> arguments = new HashMap<>(payload);
        arguments.put("instanceId", INSTANCE_ID);

        // when.
        String result = callTool(tool, arguments);

        // then.
        assertThatJson(result).isEqualTo(body);
        RecordedRequest request = instance.takeRequest();
        assertThat(request.getPath()).isEqualTo(ACTUATOR_PATH + path);
        assertThat(request.getMethod()).isEqualTo(payload.isEmpty() ? "GET" : "POST");
        if (!payload.isEmpty()) {
            assertThatJson(request.getBody().readUtf8()).isEqualTo(payload);
        }
        assertThat(anotherInstance.requestCount()).isZero();
    }

    @ParameterizedTest
    @MethodSource("mutationRequests")
    void shouldChangeOnlyTheSelectedInstance(String tool, String path, Map<String, Object> payload)
            throws InterruptedException {
        // given.
        Map<String, Object> arguments = new HashMap<>(payload);
        arguments.put("instanceId", INSTANCE_ID);

        // when.
        String result = callTool(tool, arguments);

        // then.
        assertThat(result).isEqualTo(DONE_RESPONSE);
        RecordedRequest request = instance.takeRequest();
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getPath()).isEqualTo(ACTUATOR_PATH + path);
        assertThatJson(request.getBody().readUtf8()).isEqualTo(payload);
        assertThat(instance.requestCount()).isOne();
        assertThat(anotherInstance.requestCount()).isZero();
    }

    @ParameterizedTest
    @MethodSource("proxiedRequests")
    void shouldReportStarterErrors(String tool, String path, Map<String, Object> payload) {
        // given.
        instance.respondWithBadRequest(path);
        Map<String, Object> arguments = new HashMap<>(payload);
        arguments.put("instanceId", INSTANCE_ID);

        // when.
        callToolExpectingError(tool, arguments);

        // then.
        assertThat(instance.requestCount()).isOne();
    }

    @ParameterizedTest
    @MethodSource("proxiedRequests")
    void shouldRejectAnUnknownInstance(String tool, String path, Map<String, Object> payload) {
        // given.
        Map<String, Object> arguments = new HashMap<>(payload);
        arguments.put("instanceId", "unknown-instance");

        // when.
        callToolExpectingError(tool, arguments);

        // then.
        assertThat(instance.requestCount()).isZero();
    }

    @ParameterizedTest
    @MethodSource("historyRequests")
    void shouldReturnHistoryWithFiltersAndPagination(
            Map<String, Object> options, long totalExecutions, int page, int size, int count) {
        // given.
        executions.saveAll(List.of(
                execution("manual-1", 0, false, QuartzJobExecutionType.MANUAL, "sample"),
                execution("scheduled", 1, true, QuartzJobExecutionType.SCHEDULED, "sample"),
                execution("manual-2", 2, false, QuartzJobExecutionType.MANUAL, "sample")));
        Map<String, Object> arguments = new HashMap<>(jobArguments());
        arguments.put("instanceId", INSTANCE_ID);
        arguments.putAll(options);

        // when.
        String result = callTool(McpEndpoints.QUARTZ_EXECUTION_HISTORY_TOOL_NAME, arguments);

        // then.
        assertThatJson(result).inPath("summary.totalRuns").isEqualTo(3);
        assertThatJson(result).inPath("summary.failedRuns").isEqualTo(2);
        assertThatJson(result).inPath("failuresByErrorType[0].count").isEqualTo(2);
        assertThatJson(result).inPath("totalExecutions").isEqualTo(totalExecutions);
        assertThatJson(result).inPath("page").isEqualTo(page);
        assertThatJson(result).inPath("size").isEqualTo(size);
        assertThatJson(result).inPath("executions").isArray().hasSize(count);
        if (count == 1) {
            assertThatJson(result).inPath("executions[0].instanceId").isEqualTo(ANOTHER_INSTANCE_ID);
            assertThatJson(result).inPath("executions[0].startedAt").isEqualTo("2026-11-26T08:00:00Z");
        }
        assertThat(instance.requestCount()).isZero();
    }

    @Test
    void shouldDeleteOnlyTheSelectedJobHistoryWithoutContactingTheStarter() {
        // given.
        executions.saveAll(List.of(
                execution("selected", 0, false, QuartzJobExecutionType.MANUAL, "sample"),
                execution("other", 1, true, QuartzJobExecutionType.SCHEDULED, "other")));
        Map<String, Object> arguments = new HashMap<>(jobArguments());
        arguments.put("instanceId", INSTANCE_ID);

        // when.
        String result = callTool(McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY_TOOL_NAME, arguments);

        // then.
        assertThat(result).isEqualTo(DONE_RESPONSE);
        assertThat(executions.findAll()).extracting(QuartzExecutionResult::id).containsExactly("other");
        assertThat(instance.requestCount()).isZero();
    }

    @ParameterizedTest
    @MethodSource("invalidRequests")
    void shouldRejectInvalidInputWithoutContactingTheStarter(String tool, Map<String, Object> payload) {
        // given.
        Map<String, Object> arguments = new HashMap<>(payload);
        arguments.put("instanceId", INSTANCE_ID);

        // when.
        callToolExpectingError(tool, arguments);

        // then.
        assertThat(instance.requestCount()).isZero();
    }

    static Stream<Arguments> readRequests() {
        return Stream.of(
                Arguments.of(
                        McpEndpoints.QUARTZ_SCHEDULERS_TOOL_NAME, "/axelix-quartz", Map.of(), "{\"schedulers\":[]}"),
                Arguments.of(
                        McpEndpoints.QUARTZ_JOBS_TOOL_NAME,
                        "/axelix-quartz/jobs",
                        Map.of("schedulerName", "night shift"),
                        "{\"jobs\":[],\"executions\":[]}"),
                Arguments.of(
                        McpEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION_TOOL_NAME,
                        "/axelix-quartz/validateCronExpression",
                        Map.of("cronExpression", "0 0 12 * * ?"),
                        "{\"valid\":true}"),
                Arguments.of(
                        McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS_TOOL_NAME,
                        "/axelix-quartz/validateTriggerParameters",
                        triggerParameters(),
                        "{\"valid\":true,\"message\":null}"),
                Arguments.of(
                        McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS_TOOL_NAME,
                        "/axelix-quartz/validateTriggerParameters",
                        triggerParameters(),
                        "{\"valid\":false,\"message\":\"Invalid parameter\"}"));
    }

    static Stream<Arguments> mutationRequests() {
        return Stream.of(
                Arguments.of(McpEndpoints.EXECUTE_QUARTZ_JOB_TOOL_NAME, "/axelix-quartz/execute", jobArguments()),
                Arguments.of(
                        McpEndpoints.EXECUTE_QUARTZ_TRIGGER_TOOL_NAME,
                        "/axelix-quartz/executeTrigger",
                        triggerParameters()),
                Arguments.of(McpEndpoints.PAUSE_QUARTZ_JOB_TOOL_NAME, "/axelix-quartz/pauseJob", jobArguments()),
                Arguments.of(McpEndpoints.RESUME_QUARTZ_JOB_TOOL_NAME, "/axelix-quartz/resumeJob", jobArguments()),
                Arguments.of(
                        McpEndpoints.PAUSE_QUARTZ_TRIGGER_TOOL_NAME, "/axelix-quartz/pauseTrigger", triggerArguments()),
                Arguments.of(
                        McpEndpoints.RESUME_QUARTZ_TRIGGER_TOOL_NAME,
                        "/axelix-quartz/resumeTrigger",
                        triggerArguments()),
                Arguments.of(
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION_TOOL_NAME,
                        "/axelix-quartz/modify/cron-expression",
                        Map.of(
                                "schedulerName",
                                "night shift",
                                "triggerName",
                                "cron",
                                "triggerGroup",
                                "triggers",
                                "cronExpression",
                                "0 0 12 * * ?")),
                Arguments.of(
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME,
                        "/axelix-quartz/modify/interval",
                        Map.of(
                                "schedulerName",
                                "night shift",
                                "triggerName",
                                "cron",
                                "triggerGroup",
                                "triggers",
                                "intervalMillis",
                                60000L)));
    }

    static Stream<Arguments> proxiedRequests() {
        return Stream.concat(
                readRequests()
                        .map(arguments -> Arguments.of(
                                arguments.get()[0],
                                arguments.get()[1],
                                arguments.get()[2])),
                mutationRequests());
    }

    static Stream<Arguments> historyRequests() {
        return Stream.of(
                Arguments.of(Map.of(), 3L, 0, 30, 3),
                Arguments.of(
                        Map.of(
                                "type",
                                "MANUAL",
                                "triggerName",
                                "cron",
                                "triggerGroup",
                                "triggers",
                                "failedOnly",
                                true,
                                "page",
                                1,
                                "size",
                                1),
                        2L,
                        1,
                        1,
                        1),
                Arguments.of(Map.of("type", "RECOVERY"), 0L, 0, 30, 0));
    }

    static Stream<Arguments> invalidRequests() {
        Map<String, Object> history = new HashMap<>(jobArguments());
        history.put("page", -1);
        Map<String, Object> incompleteTrigger = new HashMap<>(jobArguments());
        incompleteTrigger.put("triggerName", "cron");
        Map<String, Object> invalidType = new HashMap<>(jobArguments());
        invalidType.put("type", "INVALID");
        return Stream.of(
                Arguments.of(McpEndpoints.QUARTZ_EXECUTION_HISTORY_TOOL_NAME, history),
                Arguments.of(McpEndpoints.QUARTZ_EXECUTION_HISTORY_TOOL_NAME, incompleteTrigger),
                Arguments.of(McpEndpoints.QUARTZ_EXECUTION_HISTORY_TOOL_NAME, invalidType),
                Arguments.of(
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME,
                        Map.of(
                                "schedulerName",
                                "night shift",
                                "triggerName",
                                "cron",
                                "triggerGroup",
                                "triggers",
                                "intervalMillis",
                                0L)),
                Arguments.of(
                        McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME,
                        Map.of(
                                "schedulerName",
                                "night shift",
                                "triggerName",
                                "cron",
                                "triggerGroup",
                                "triggers",
                                "intervalMillis",
                                -1L)));
    }

    private static Map<String, Object> jobArguments() {
        return Map.of("schedulerName", "night shift", "jobName", "sample", "jobGroup", "jobs");
    }

    private static Map<String, Object> triggerArguments() {
        return Map.of("schedulerName", "night shift", "triggerName", "cron", "triggerGroup", "triggers");
    }

    private static Map<String, Object> triggerParameters() {
        Map<String, Object> parameters = new HashMap<>(triggerArguments());
        parameters.put("parameters", Map.of("batchSize", "20"));
        return parameters;
    }

    private QuartzExecutionResult execution(
            String id, int second, boolean success, QuartzJobExecutionType type, String jobName) {
        return new QuartzExecutionResult(
                id,
                "com.axelixlabs",
                "test-object-factory-app",
                ANOTHER_INSTANCE_ID,
                "worker",
                "night shift",
                jobName,
                "jobs",
                "cron",
                "triggers",
                Instant.parse("2026-11-26T08:00:00Z").plusSeconds(second),
                100,
                success,
                success ? null : "IllegalStateException",
                success ? null : "failure",
                type);
    }
}
