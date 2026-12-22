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
package com.axelixlabs.axelix.master.api.external.endpoint.instance;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskLaunchType;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskCronExpressionModifyRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskEnableRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskExecuteRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskIntervalModifyRequest;
import com.axelixlabs.axelix.master.api.error.handle.ApiErrorCodes;
import com.axelixlabs.axelix.master.api.external.request.ScheduledTaskCronExpressionValidationRequest;
import com.axelixlabs.axelix.master.api.external.response.ScheduledTaskCronExpressionValidationResponse;
import com.axelixlabs.axelix.master.domain.ScheduledTaskExecutionResult;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.repository.ScheduledTaskExecutionResultRepository;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static com.axelixlabs.axelix.master.utils.ContentType.ACTUATOR_RESPONSE_CONTENT_TYPE;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_FIELDS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link ScheduledTasksApi}.
 *
 * @author Sergey Cherkasov
 * @author Nikita Kirillov
 * @since 28.08.2025
 */
public class ScheduledTasksApiTest extends AbstractProtectedEndpointTest {

    // language=json
    private static final String EXPECTED_MASTER_RESPONSE = """
        {
          "cron": [
            {
              "taskId": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.alive",
              "className": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig",
              "methodName": "alive",
              "expression": "*/2 * * * * *",
              "timeZone": "Europe/Paris",
              "timeZoneExplicit": false,
              "enabled": true,
              "nextExecutionTime": 1796742000000,
              "successRate": null
            },
            {
              "taskId": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask",
              "className": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig",
              "methodName": "cronTask",
              "expression": "*/5 * * * * *",
              "timeZone": "Asia/Tokyo",
              "timeZoneExplicit": true,
              "enabled": true,
              "nextExecutionTime": null,
              "successRate": null
            },
            {
              "taskId": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask",
              "className": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig",
              "methodName": "cronTask",
              "expression": "*/2 * * * * *",
              "timeZone": null,
              "timeZoneExplicit": null,
              "enabled": true,
              "nextExecutionTime": null,
              "successRate": null
            }
          ],
          "fixedDelay": [
            {
              "taskId": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedDelayTask",
              "className": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig",
              "methodName": "fixedDelayTask",
              "interval": 2000,
              "initialDelay": 0,
              "enabled": true,
              "nextExecutionTime": null,
              "successRate": null
            }
          ],
          "fixedRate": [
            {
              "taskId": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask",
              "className": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig",
              "methodName": "fixedRateTask",
              "interval": 2000,
              "initialDelay": 100,
              "enabled": false,
              "nextExecutionTime": null,
              "successRate": null
            }
          ],
          "custom": [
            {
              "taskId": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig$$Lambda$1969/0x000001ed01b91ca8@1e1c1634",
              "className": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig",
              "methodName": "lambda",
              "trigger": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig$CustomTrigger@4323cbe0",
              "enabled": false,
              "nextExecutionTime": null,
              "successRate": null
            }
          ]
        }
        """;

    // language=json
    private static final String LEASE = """
        {
          "name": "billing.reconcile",
          "lockedBy": "billing-api-02",
          "lockedAt": "2026-12-22T10:00:00.123456Z",
          "lockUntil": "2026-12-22T10:30:00Z",
          "releaseSupported": true,
          "held": true
        }
        """;

    // language=json
    private static final String UNSUPPORTED = """
        {
          "name": "billing.reconcile",
          "releaseSupported": false
        }
        """;

    // language=json
    private static final String RELEASE = """
        {
          "name": "billing.reconcile"
        }
        """;

    private static final String activeInstanceId = UUID.randomUUID().toString();

    private static MockWebServer mockWebServer;

    private volatile @Nullable RecordedRequest releaseRequest;

    @Autowired
    private RestTestClientBuilder restClient;

    @Autowired
    private InstanceRegistry registry;

    @Autowired
    private ScheduledTaskExecutionResultRepository executionResultRepository;

    @BeforeAll
    static void startServer() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();
    }

    @AfterAll
    static void shutdownServer() throws IOException {
        mockWebServer.shutdown();
    }

    @BeforeEach
    void prepare() {
        // language=json
        String jsonResponse = """
            {
              "cron": [
                {
                  "runnable": {
                    "target": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.alive"
                  },
                  "nextExecutionTime": 1796742000000,
                  "expression": "*/2 * * * * *",
                  "timeZone": "Europe/Paris",
                  "timeZoneExplicit": false,
                  "enabled": true
                },
                {
                  "runnable": {
                    "target": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask"
                  },
                  "expression": "*/5 * * * * *",
                  "timeZone": "Asia/Tokyo",
                  "timeZoneExplicit": true,
                  "enabled": true
                },
                {
                  "runnable": {
                    "target": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask"
                  },
                  "expression": "*/2 * * * * *",
                  "enabled": true
                }
              ],
              "fixedDelay": [
                {
                  "runnable": {
                    "target": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedDelayTask"
                  },
                  "initialDelay": 0,
                  "interval": 2000,
                  "enabled": true
                }
              ],
              "fixedRate": [
                {
                  "runnable": {
                    "target": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask"
                  },
                  "initialDelay": 100,
                  "interval": 2000,
                  "enabled": false
                }
              ],
              "custom": [
                {
                  "runnable": {
                    "target": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig$$Lambda$1969/0x000001ed01b91ca8@1e1c1634"
                  },
                  "trigger": "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig$CustomTrigger@4323cbe0",
                  "enabled": false
                }
              ]
            }
            """;

        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                String path = request.getPath();
                assert path != null;

                if (path.equals("/" + activeInstanceId + "/actuator/axelix-scheduled-tasks")) {
                    return new MockResponse()
                            .setBody(jsonResponse)
                            .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                } else if (path.equals(
                        "/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/modify/cron-expression")) {
                    return new MockResponse();
                } else if (path.equals("/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/modify/interval")) {
                    return new MockResponse();
                } else if (path.equals("/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/enable")) {
                    return new MockResponse();
                } else if (path.equals("/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/disable")) {
                    return new MockResponse();
                } else if (path.equals("/" + activeInstanceId
                        + "/actuator/axelix-scheduled-tasks/shedlock?taskId=Billing.run%23cron0")) {
                    return new MockResponse().setBody(LEASE).addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                } else if (path.equals(
                        "/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/shedlock?taskId=unsupported")) {
                    return new MockResponse()
                            .setBody(UNSUPPORTED)
                            .addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                } else if (path.equals(
                        "/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/shedlock?taskId=unlocked")) {
                    return new MockResponse().setResponseCode(204);
                } else if (path.equals("/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/shedlock/release")) {
                    releaseRequest = request;
                    return new MockResponse().setResponseCode(204);
                } else if (path.equals("/" + activeInstanceId + "/actuator/axelix-scheduled-tasks/execute")) {
                    return new MockResponse();
                } else {
                    return new MockResponse().setResponseCode(404);
                }
            }
        });

        registry.register(
                TestInstanceFactory.create(activeInstanceId, mockWebServer.url(activeInstanceId) + "/actuator"));
    }

    @AfterEach
    void cleanup() {
        registry.deRegister(InstanceId.of(activeInstanceId));
        executionResultRepository.deleteAll();
    }

    @ParameterizedTest
    @MethodSource("infersMissingMetadata")
    void infersMissingMetadata(String taskId, String className, String methodName) {
        // given.
        // language=json
        scheduledTasksFeed("""
            {
              "target": "%s"
            }
            """.formatted(taskId));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/scheduled-tasks/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).inPath("cron[0].className").isEqualTo(className);
        assertThatJson(response.getResponseBody()).inPath("cron[0].methodName").isEqualTo(methodName);
        assertThatJson(response.getResponseBody()).inPath("cron[0].taskId").isEqualTo(taskId);
    }

    @ParameterizedTest
    @MethodSource("prefersExplicitMetadata")
    void prefersExplicitMetadata(String taskId, String className, String methodName) {
        // given.
        // language=json
        scheduledTasksFeed("""
            {
              "target": "%s",
              "className": "%s",
              "methodName": "%s"
            }
            """.formatted(taskId, className, methodName));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/scheduled-tasks/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).inPath("cron[0].className").isEqualTo(className);
        assertThatJson(response.getResponseBody()).inPath("cron[0].methodName").isEqualTo(methodName);
    }

    private static Stream<Arguments> infersMissingMetadata() {
        return Stream.of(
                Arguments.of("com.example.Jobs.run", "com.example.Jobs", "run"),
                Arguments.of("com.example.Jobs$Nested.run#cron0", "com.example.Jobs$Nested", "run"),
                Arguments.of("com.example.Jobs.run#fixedDelay0", "com.example.Jobs", "run"),
                Arguments.of("com.example.Jobs.run#fixedRate12", "com.example.Jobs", "run"),
                Arguments.of("com.example.Jobs$$Lambda$1/0x123@abc", "com.example.Jobs", "lambda"),
                Arguments.of("com.example.Jobs$$Lambda/0x123@abc", "com.example.Jobs", "lambda"),
                Arguments.of("com.example.Jobs$Nested$$Lambda$12@abc", "com.example.Jobs$Nested", "lambda"),
                Arguments.of("com.example.Jobs$$Lambda/123@abc", "com.example.Jobs", "lambda"),
                Arguments.of("com.example.Jobs@abc", "com.example.Jobs", "unknown"),
                Arguments.of("com.example.Jobs$$Lambda$bad/0x123@abc", "unknown", "unknown"),
                Arguments.of("unknown", "unknown", "unknown"));
    }

    private static Stream<Arguments> prefersExplicitMetadata() {
        return Stream.of(
                Arguments.of("opaque", "com.example.ActualJobs", "execute"),
                Arguments.of("com.example.OldJobs.run", "com.example.ActualJobs", "execute"));
    }

    private void scheduledTasksFeed(String runnable) {
        String body = """
            {
              "cron": [
                {
                  "runnable": %s,
                  "expression": "* * * * * *",
                  "enabled": true
                }
              ],
              "fixedDelay": [],
              "fixedRate": [],
              "custom": []
            }
            """.formatted(runnable.strip());

        mockWebServer.setDispatcher(new Dispatcher() {
            @Override
            public @NotNull MockResponse dispatch(@NotNull RecordedRequest request) {
                if (("/" + activeInstanceId + "/actuator/axelix-scheduled-tasks").equals(request.getPath())) {
                    return new MockResponse().setBody(body).addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE);
                }
                return new MockResponse().setResponseCode(404);
            }
        });
    }

    @Test
    void shouldReturnJSONScheduledTasksResponse() {
        // when.
        var viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/scheduled-tasks/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(EXPECTED_MASTER_RESPONSE);
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASKS_READ, viewer.getActor());
    }

    @Test
    void shouldReturnTheSummaryOfTheExecutionHistoryOfTheTaskOnAllTheInstancesOfTheApplication() {
        // given.
        String taskId = "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask";
        Instant startedAt = Instant.parse("2026-11-01T10:00:00Z");
        executionResultRepository.saveAll(List.of(
                execution(
                        "test-object-factory-app",
                        activeInstanceId,
                        taskId,
                        startedAt,
                        400,
                        "SQLTransientConnectionException",
                        "timeout"),
                execution(
                        "test-object-factory-app",
                        activeInstanceId,
                        taskId,
                        startedAt.plusSeconds(1),
                        200,
                        "IllegalStateException",
                        "boom 1"),
                new ScheduledTaskExecutionResult(
                        UUID.randomUUID().toString(),
                        "com.axelixlabs",
                        "test-object-factory-app",
                        "restarted-instance",
                        "restarted-instance-name",
                        taskId,
                        startedAt.plusSeconds(2),
                        100,
                        false,
                        ScheduledTaskLaunchType.MANUAL,
                        "IllegalStateException",
                        "boom 2"),
                execution(
                        "test-object-factory-app", activeInstanceId, taskId, startedAt.plusSeconds(3), 300, null, null),
                execution("other-app", activeInstanceId, taskId, startedAt.plusSeconds(4), 500, null, null)));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/scheduled-tasks/{instanceId}/history?taskId={taskId}", activeInstanceId, taskId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        // language=json
        assertThatJson(response.getResponseBody()).when(IGNORING_EXTRA_FIELDS).isEqualTo("""
            {
              "summary": {
                "lastRunAt": "2026-11-01T10:00:03Z",
                "totalRuns": 4,
                "failedRuns": 3,
                "successRate": 25.0,
                "averageDurationMillis": 250,
                "p95DurationMillis": 400,
                "maxDurationMillis": 400
              },
              "failuresByErrorType": [
                {
                  "errorType": "IllegalStateException",
                  "count": 2,
                  "lastErrorMessage": "boom 2",
                  "lastOccurredAt": "2026-11-01T10:00:02Z"
                },
                {
                  "errorType": "SQLTransientConnectionException",
                  "count": 1,
                  "lastErrorMessage": "timeout",
                  "lastOccurredAt": "2026-11-01T10:00:00Z"
                }
              ]
            }
            """);
    }

    @Test
    void shouldReturnTheSuccessRateOfEachTaskOnAllTheInstancesOfTheApplication() {
        // given.
        String taskId = "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask";
        Instant startedAt = Instant.parse("2026-11-01T10:00:00Z");
        executionResultRepository.saveAll(List.of(
                execution(
                        "test-object-factory-app",
                        activeInstanceId,
                        taskId,
                        startedAt,
                        100,
                        "IllegalStateException",
                        "boom"),
                execution(
                        "test-object-factory-app", activeInstanceId, taskId, startedAt.plusSeconds(1), 100, null, null),
                execution(
                        "other-app",
                        activeInstanceId,
                        taskId,
                        startedAt.plusSeconds(2),
                        100,
                        "IllegalStateException",
                        "boom")));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/scheduled-tasks/{instanceId}", activeInstanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody())
                .inPath("fixedRate[0].successRate")
                .isEqualTo(50.0);
        assertThatJson(response.getResponseBody())
                .inPath("fixedDelay[0].successRate")
                .isNull();
    }

    @Test
    void shouldReturnThePageOfTheExecutionsOfTheTaskOnAllTheInstancesOfTheApplication() {
        // given.
        String taskId = "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask";
        Instant startedAt = Instant.parse("2026-11-01T10:00:00Z");
        executionResultRepository.saveAll(List.of(
                new ScheduledTaskExecutionResult(
                        UUID.randomUUID().toString(),
                        "com.axelixlabs",
                        "test-object-factory-app",
                        "restarted-instance",
                        "restarted-instance-name",
                        taskId,
                        startedAt,
                        100,
                        false,
                        ScheduledTaskLaunchType.MANUAL,
                        "IllegalStateException",
                        "boom"),
                execution(
                        "test-object-factory-app", activeInstanceId, taskId, startedAt.plusSeconds(1), 200, null, null),
                execution(
                        "test-object-factory-app", activeInstanceId, taskId, startedAt.plusSeconds(2), 300, null, null),
                execution(
                        "test-object-factory-app", activeInstanceId, taskId, startedAt.plusSeconds(3), 400, null, null),
                execution("other-app", activeInstanceId, taskId, startedAt.plusSeconds(4), 500, null, null)));

        // when.
        var viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri(
                        "/api/external/scheduled-tasks/{instanceId}/history?taskId={taskId}&page=1&size=2",
                        activeInstanceId,
                        taskId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        // language=json
        assertThatJson(response.getResponseBody()).isEqualTo("""
            {
              "summary": {
                "lastRunAt": "2026-11-01T10:00:03Z",
                "totalRuns": 4,
                "failedRuns": 1,
                "successRate": 75.0,
                "averageDurationMillis": 250,
                "p95DurationMillis": 400,
                "maxDurationMillis": 400
              },
              "failuresByErrorType": [
                {
                  "errorType": "IllegalStateException",
                  "count": 1,
                  "lastErrorMessage": "boom",
                  "lastOccurredAt": "2026-11-01T10:00:00Z"
                }
              ],
              "executions": [
                {
                  "startedAt": "2026-11-01T10:00:01Z",
                  "instanceId": "%1$s",
                  "instanceName": "test-object-factory-instance",
                  "durationMillis": 200,
                  "success": true,
                  "launchType": "SCHEDULED",
                  "errorType": null,
                  "errorMessage": null
                },
                {
                  "startedAt": "2026-11-01T10:00:00Z",
                  "instanceId": "restarted-instance",
                  "instanceName": "restarted-instance-name",
                  "durationMillis": 100,
                  "success": false,
                  "launchType": "MANUAL",
                  "errorType": "IllegalStateException",
                  "errorMessage": "boom"
                }
              ],
              "totalExecutions": 4,
              "page": 1,
              "size": 2
            }
            """.formatted(activeInstanceId));
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_EXECUTION_HISTORY_READ, viewer.getActor());
    }

    @ParameterizedTest
    @CsvSource({"-1, 30", "0, 0"})
    void shouldReturnBadRequestForOutOfBoundsPageOnGetExecutionHistory(int page, int size) {
        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri(
                        "/api/external/scheduled-tasks/{instanceId}/history?taskId=task&page={page}&size={size}",
                        activeInstanceId,
                        page,
                        size)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldDeleteExecutionHistory() {
        // given.
        String taskId = "org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask";
        executionResultRepository.save(execution(
                "test-object-factory-app",
                activeInstanceId,
                taskId,
                Instant.parse("2026-11-01T10:00:00Z"),
                100,
                null,
                null));

        // when.
        var editor = restClient.asEditor();
        EntityExchangeResult<Void> response = editor.delete()
                .uri("/api/external/scheduled-tasks/{instanceId}/history?taskId={taskId}", activeInstanceId, taskId)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(executionResultRepository.findAll()).isEmpty();
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_EXECUTION_HISTORY_DELETE, editor.getActor());
    }

    @Test
    void shouldRejectUnknownInstanceOnDeleteExecutionHistory() {
        EntityExchangeResult<String> response = restClient
                .asEditor()
                .delete()
                .uri("/api/external/scheduled-tasks/{instanceId}/history?taskId=task", "unknown-instance")
                .exchange()
                .returnResult(String.class);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstanceOnGetExecutionHistory() {
        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri(
                        "/api/external/scheduled-tasks/{instanceId}/history?taskId=task",
                        "unregistered-axelix-scheduled-tasks-instance")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // the execution succeeded when it has no error type
    private static ScheduledTaskExecutionResult execution(
            String artifactId,
            String instanceId,
            String taskId,
            Instant startedAt,
            long durationMillis,
            @Nullable String errorType,
            @Nullable String errorMessage) {
        return new ScheduledTaskExecutionResult(
                UUID.randomUUID().toString(),
                "com.axelixlabs",
                artifactId,
                instanceId,
                "test-object-factory-instance",
                taskId,
                startedAt,
                durationMillis,
                errorType == null,
                ScheduledTaskLaunchType.SCHEDULED,
                errorType,
                errorMessage);
    }

    @ParameterizedTest
    @MethodSource("managementScheduledTask")
    void shouldEnableOrDisableSingleScheduledTask(String scheduledTaskStatus) {
        ScheduledTaskEnableRequest requestBody = new ScheduledTaskEnableRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask");

        // when.
        var editor = restClient.asEditor();
        EntityExchangeResult<String> body = editor.post()
                .uri("/api/external/scheduled-tasks/{instanceId}" + scheduledTaskStatus, activeInstanceId)
                .body(requestBody)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(body.getStatus()).isEqualTo(HttpStatus.OK);
        assertSuccessfulCallback(
                scheduledTaskStatus.equals("/enable")
                        ? MasterWebEndpoints.SCHEDULED_TASK_ENABLE
                        : MasterWebEndpoints.SCHEDULED_TASK_DISABLE,
                editor.getActor());
    }

    @Test
    void shouldModifyCronExpressionScheduledTask() {
        // given.
        ScheduledTaskCronExpressionModifyRequest requestBody = new ScheduledTaskCronExpressionModifyRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask")
                .cronExpression("*/5 * * * * *");

        // when.
        var editor = restClient.asEditor();
        EntityExchangeResult<Void> response = editor.post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/cron-expression", activeInstanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_MODIFY_CRON, editor.getActor());
    }

    @Test
    void shouldReturnValidResponse_OnValidateCronExpressionWithValidExpression() {
        // given.
        var requestBody = new ScheduledTaskCronExpressionValidationRequest("*/5 * * * * *");

        // when.
        var editor = restClient.asEditor();
        EntityExchangeResult<ScheduledTaskCronExpressionValidationResponse> response = editor.post()
                .uri("/api/external/scheduled-tasks/validate-cron-expression")
                .body(requestBody)
                .exchange()
                .returnResult(ScheduledTaskCronExpressionValidationResponse.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).isNotNull();
        assertThat(response.getResponseBody().valid()).isTrue();
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_VALIDATE_CRON, editor.getActor());
    }

    @ParameterizedTest
    @MethodSource("invalidCronExpressions")
    void shouldReturnInvalidResponse_OnValidateCronExpressionWithInvalidExpression(String invalidCronExpression) {
        // given.
        var requestBody = new ScheduledTaskCronExpressionValidationRequest(invalidCronExpression);

        // when.
        var editor = restClient.asEditor();
        EntityExchangeResult<ScheduledTaskCronExpressionValidationResponse> response = editor.post()
                .uri("/api/external/scheduled-tasks/validate-cron-expression")
                .body(requestBody)
                .exchange()
                .returnResult(ScheduledTaskCronExpressionValidationResponse.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).isNotNull();
        assertThat(response.getResponseBody().valid()).isFalse();
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_VALIDATE_CRON, editor.getActor());
    }

    @ParameterizedTest
    @MethodSource("invalidCronExpressions")
    @DisplayName("Should return 400 Bad Request for invalid cron expression")
    void shouldReturnBadRequest_OnModifyCronExpressionWithInvalidExpression(String invalidCronExpression) {
        // given.
        var requestBody = new ScheduledTaskCronExpressionModifyRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask")
                .cronExpression(invalidCronExpression);

        // and.
        String expectedResponse = """
            {
              "errorCode": "%s",
              "attributes": {}
            }
            """.formatted(ApiErrorCodes.INVALID_CRON_EXPRESSION.getErrorCode());

        // when.
        EntityExchangeResult<String> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/cron-expression", activeInstanceId)
                .body(requestBody)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getResponseBody()).isNotNull();
        assertThatJson(response.getResponseBody()).isEqualTo(expectedResponse);
    }

    @Test
    void shouldModifyIntervalScheduledTask() {

        ScheduledTaskIntervalModifyRequest requestBody = new ScheduledTaskIntervalModifyRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask")
                .interval(555555L);

        // when.
        var editor = restClient.asEditor();
        EntityExchangeResult<Void> response = editor.post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/interval", activeInstanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_MODIFY_INTERVAL, editor.getActor());
    }

    static Stream<Arguments> shedLockStates() {
        return Stream.of(Arguments.of("Billing.run#cron0", LEASE), Arguments.of("unsupported", UNSUPPORTED));
    }

    @ParameterizedTest
    @MethodSource("shedLockStates")
    void viewerCanReadShedLockByTaskId(String taskId, String expected) {
        // given.
        var viewer = restClient.asViewer();

        // when.
        var response = viewer.get()
                .uri("/api/external/scheduled-tasks/{instanceId}/shedlock?taskId={taskId}", activeInstanceId, taskId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).isEqualTo(expected);
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_SHEDLOCK_READ, viewer.getActor());
    }

    @Test
    void preservesNoContentForTasksWithoutShedLock() {
        // given.
        var viewer = restClient.asViewer();

        // when.
        var response = viewer.get()
                .uri("/api/external/scheduled-tasks/{instanceId}/shedlock?taskId=unlocked", activeInstanceId)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void editorCanForceReleaseByLockName() {
        // given.
        var editor = restClient.asEditor();

        // when.
        var response = editor.post()
                .uri("/api/external/scheduled-tasks/{instanceId}/shedlock/release", activeInstanceId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(RELEASE)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(releaseRequest.getMethod()).isEqualTo("POST");
        assertThatJson(releaseRequest.getBody().readUtf8()).isEqualTo(RELEASE);
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_SHEDLOCK_RELEASE, editor.getActor());
    }

    @Test
    void viewerCannotReleaseShedLock() {
        // given.
        var viewer = restClient.asViewer();

        // when.
        var response = viewer.post()
                .uri("/api/external/scheduled-tasks/{instanceId}/shedlock/release", activeInstanceId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(RELEASE)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(releaseRequest).isNull();
    }

    @Test
    void shouldExecuteScheduledTask() {

        ScheduledTaskExecuteRequest requestBody = new ScheduledTaskExecuteRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask");

        // when.
        var editor = restClient.asEditor();
        EntityExchangeResult<Void> response = editor.post()
                .uri("/api/external/scheduled-tasks/{instanceId}/execute", activeInstanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertSuccessfulCallback(MasterWebEndpoints.SCHEDULED_TASK_EXECUTE, editor.getActor());
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerErrorOnGetAllScheduledTasks() {
        String instanceId = UUID.randomUUID().toString();
        registry.register(TestInstanceFactory.create(instanceId));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/scheduled-tasks/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstanceOnGetAllScheduledTasks() {
        String instanceId = "unregistered-axelix-scheduled-tasks-instance";

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/scheduled-tasks/{instanceId}", instanceId)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @ParameterizedTest
    @MethodSource("managementScheduledTask")
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerError_OnEnableOrDisableSingleScheduledTask(String scheduledTaskStatus) {
        String instanceId = UUID.randomUUID().toString();

        ScheduledTaskEnableRequest requestBody = new ScheduledTaskEnableRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask");

        // when.
        registry.register(TestInstanceFactory.create(instanceId));
        EntityExchangeResult<String> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}" + scheduledTaskStatus, instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @ParameterizedTest
    @MethodSource("managementScheduledTask")
    void shouldReturnBadRequestForUnregisteredInstance_OnEnableOrDisableSingleScheduledTask(
            String scheduledTaskStatus) {
        String instanceId = UUID.randomUUID().toString();
        ScheduledTaskEnableRequest requestBody = new ScheduledTaskEnableRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask");

        // when.
        EntityExchangeResult<String> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}" + scheduledTaskStatus, instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerError_OnModifyCronExpression() {
        String instanceId = UUID.randomUUID().toString();

        ScheduledTaskCronExpressionModifyRequest requestBody = new ScheduledTaskCronExpressionModifyRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask")
                .cronExpression("*/5 * * * * *");

        // when.
        registry.register(TestInstanceFactory.create(instanceId));
        EntityExchangeResult<Void> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/cron-expression", instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance_OnModifyCronExpression() {
        String instanceId = UUID.randomUUID().toString();
        ScheduledTaskCronExpressionModifyRequest requestBody = new ScheduledTaskCronExpressionModifyRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.cronTask")
                .cronExpression("*/5 * * * * *");

        // when.
        EntityExchangeResult<Void> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/cron-expression", instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerError_OnModifyInterval() {
        String instanceId = UUID.randomUUID().toString();

        ScheduledTaskIntervalModifyRequest requestBody = new ScheduledTaskIntervalModifyRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask")
                .interval(555555L);

        // when.
        registry.register(TestInstanceFactory.create(instanceId));
        EntityExchangeResult<Void> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/interval", instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance_OnModifyInterval() {
        String instanceId = UUID.randomUUID().toString();
        ScheduledTaskIntervalModifyRequest requestBody = new ScheduledTaskIntervalModifyRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask")
                .interval(555555L);

        // when.
        EntityExchangeResult<Void> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/interval", instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Should return 500 on EndpointInvocationError")
    void shouldReturnInternalServerError_OnTaskExecute() {
        String instanceId = UUID.randomUUID().toString();

        ScheduledTaskExecuteRequest requestBody = new ScheduledTaskExecuteRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask");

        // when.
        registry.register(TestInstanceFactory.create(instanceId));
        EntityExchangeResult<Void> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/interval", instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void shouldReturnBadRequestForUnregisteredInstance_OnExecuteTask() {
        String instanceId = UUID.randomUUID().toString();
        ScheduledTaskExecuteRequest requestBody = new ScheduledTaskExecuteRequest()
                .trigger("org.springframework.samples.petclinic.scheduled.SchedulerTestConfig.fixedRateTask");

        // when.
        EntityExchangeResult<Void> response = restClient
                .asEditor()
                .post()
                .uri("/api/external/scheduled-tasks/{instanceId}/modify/interval", instanceId)
                .body(requestBody)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private static Stream<Arguments> managementScheduledTask() {
        return Stream.of(Arguments.of("/enable"), Arguments.of("/disable"));
    }

    private static Stream<Arguments> invalidCronExpressions() {
        return Stream.of(
                Arguments.of(""),
                Arguments.of("invalid"),
                Arguments.of("* * *"),
                Arguments.of("*/5 * * * * * *"),
                Arguments.of("60 * * * * *"),
                Arguments.of("* 60 * * * *"));
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.SCHEDULED_TASKS_READ,
                        "/api/external/scheduled-tasks/00000000-0000-0000-0000-000000000001"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.SCHEDULED_TASK_EXECUTION_HISTORY_READ,
                        "/api/external/scheduled-tasks/00000000-0000-0000-0000-000000000001/history?taskId=task"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.SCHEDULED_TASK_EXECUTION_HISTORY_DELETE,
                        "/api/external/scheduled-tasks/00000000-0000-0000-0000-000000000001/history?taskId=task"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.SCHEDULED_TASK_ENABLE,
                        "/api/external/scheduled-tasks/00000000-0000-0000-0000-000000000001/enable"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.SCHEDULED_TASK_DISABLE,
                        "/api/external/scheduled-tasks/00000000-0000-0000-0000-000000000001/disable"));
    }
}
