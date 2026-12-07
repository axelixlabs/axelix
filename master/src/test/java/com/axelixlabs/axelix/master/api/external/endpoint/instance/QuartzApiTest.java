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
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.common.contract.quartz.QuartzCronExpressionValidationRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobExecuteRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobPauseRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobResumeRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobsRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerCronExpressionModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerExecuteRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerIntervalModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerPauseRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerResumeRequest;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse.Execution;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.auth.Authority;
import com.axelixlabs.axelix.master.domain.auth.DefaultRole;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.repository.QuartzExecutionResultRepository;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoint;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.state.auth.RoleService;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static com.axelixlabs.axelix.master.utils.ContentType.ACTUATOR_RESPONSE_CONTENT_TYPE;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_FIELDS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link QuartzApi}.
 *
 * @author Nikita Kirillov
 */
class QuartzApiTest extends AbstractProtectedEndpointTest {

    private static final String SCHEDULERS_JSON = """
            {"schedulers":[{
              "schedulerName":"quartzScheduler",
              "schedulerInstanceId":"NON_CLUSTERED",
              "version":"2.5.2",
              "started":true,
              "jobStoreClustered":false,
              "threadPoolSize":10
            }]}
            """;

    private static final String JOBS_JSON = """
            {"jobs":[{
              "name":"sample", "group":"jobs", "className":"example.SampleJob", "description":"Sample job",
              "durable":true, "concurrentExecutionDisallowed":true,
              "requestsRecovery":false, "persistJobDataAfterExecution":false,
              "triggers":[{
                "name":"cron", "group":"triggers", "type":"CRON", "state":"NORMAL",
                "cronExpression":"0 0 12 * * ?", "misfirePolicy":"DO_NOTHING",
                "parameters":[
                  {"name":"batchSize", "className":"java.lang.Integer", "value":"100", "editable":true},
                  {"name":"limit", "className":"java.lang.Long", "value":"9223372036854775807", "editable":true},
                  {"name":"options", "className":"example.Options", "value":null, "editable":false},
                  {"name":"empty", "className":null, "value":null, "editable":false}
                ]
              }]
            }, {
              "name":"sample", "group":"other-group", "className":"example.SampleJob",
              "durable":true, "concurrentExecutionDisallowed":false,
              "requestsRecovery":true, "persistJobDataAfterExecution":true, "triggers":[]
            }, {
              "name":"sample", "group":"successful-group", "className":"example.SampleJob",
              "durable":true, "concurrentExecutionDisallowed":true,
              "requestsRecovery":false, "persistJobDataAfterExecution":false, "triggers":[]
            }, {
              "name":"no-history", "group":"jobs", "className":"example.OtherJob",
              "durable":true, "concurrentExecutionDisallowed":true,
              "requestsRecovery":false, "persistJobDataAfterExecution":false, "triggers":[]
            }],"executions":[{
              "executionId":"execution-1", "jobName":"sample", "jobGroup":"jobs", "type":"SCHEDULED",
              "triggerName":"cron", "triggerGroup":"triggers", "startedAt":"2026-11-26T08:00:00Z"
            }]}
            """;

    @Autowired
    private RestTestClientBuilder restClient;

    @Autowired
    private InstanceRegistry registry;

    @Autowired
    private RoleService roleService;

    @Autowired
    private QuartzExecutionResultRepository executionResultRepository;

    private final String instanceId = UUID.randomUUID().toString();

    private MockWebServer server;

    @BeforeEach
    void prepare() throws IOException {
        server = new MockWebServer();
        server.start();
        registry.register(
                TestInstanceFactory.create(instanceId, server.url("/actuator").toString()));
    }

    @AfterEach
    void cleanup() throws IOException {
        registry.deRegister(InstanceId.of(instanceId));
        executionResultRepository.deleteAll();
        server.shutdown();
    }

    @Nested
    class GetExecutionHistory {

        @Test
        void shouldReturnThePagedQuartzJobExecutionHistory() {
            // given.
            Instant startedAt = Instant.parse("2026-11-26T08:00:00Z");
            executionResultRepository.saveAll(List.of(
                    history("execution-1", startedAt, false, QuartzJobExecutionType.SCHEDULED, "jobs"),
                    history("execution-2", startedAt.plusSeconds(1), true, QuartzJobExecutionType.SCHEDULED, "jobs")));
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<String> response = viewer.get()
                    .uri(
                            "/api/external/quartz/{instanceId}/history?schedulerName=quartzScheduler&jobName=sample&jobGroup=jobs&page=0&size=1",
                            instanceId)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThatJson(response.getResponseBody())
                    .when(IGNORING_EXTRA_FIELDS)
                    .isEqualTo("""
                    {
                      "summary": {
                        "lastRunAt": "2026-11-26T08:00:01Z",
                        "totalRuns": 2,
                        "failedRuns": 1,
                        "successRate": 50.0,
                        "medianDurationMillis": 100.0
                      },
                      "totalExecutions": 2,
                      "page": 0,
                      "size": 1,
                      "executions": [{"startedAt": "2026-11-26T08:00:01Z", "success": true, "type": "SCHEDULED"}]
                    }
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_EXECUTION_HISTORY_READ, viewer.getActor());
        }

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.master.api.external.endpoint.instance.QuartzApiTest#historyFilters")
        void shouldFilterExecutionsBeforePaginationAndKeepTheJobStatistics(
                String filters, long totalExecutions, List<Instant> expectedStartTimes) {
            // given.
            Instant startedAt = Instant.parse("2026-11-26T08:00:00Z");
            executionResultRepository.saveAll(List.of(
                    history("manual-1", startedAt, false, QuartzJobExecutionType.MANUAL, "jobs"),
                    history("scheduled", startedAt.plusSeconds(1), false, QuartzJobExecutionType.SCHEDULED, "jobs"),
                    history("manual-success", startedAt.plusSeconds(2), true, QuartzJobExecutionType.MANUAL, "jobs"),
                    history(
                            "other-trigger",
                            startedAt.plusSeconds(3),
                            false,
                            QuartzJobExecutionType.MANUAL,
                            "jobs",
                            "simple",
                            "triggers"),
                    history(
                            "other-group",
                            startedAt.plusSeconds(4),
                            false,
                            QuartzJobExecutionType.MANUAL,
                            "jobs",
                            "cron",
                            "other"),
                    history("manual-2", startedAt.plusSeconds(5), false, QuartzJobExecutionType.MANUAL, "jobs")));
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<QuartzJobExecutionHistoryResponse> response = viewer.get()
                    .uri(
                            "/api/external/quartz/{instanceId}/history?schedulerName=quartzScheduler&jobName=sample&jobGroup=jobs&page=1&size=1"
                                    + filters,
                            instanceId)
                    .exchange()
                    .returnResult(QuartzJobExecutionHistoryResponse.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            QuartzJobExecutionHistoryResponse body = response.getResponseBody();
            assertThat(body.summary().totalRuns()).isEqualTo(6);
            assertThat(body.summary().failedRuns()).isEqualTo(5);
            assertThat(body.failuresByErrorType())
                    .extracting(QuartzJobExecutionHistoryResponse.FailuresByErrorType::count)
                    .containsExactly(5L);
            assertThat(body.totalExecutions()).isEqualTo(totalExecutions);
            assertThat(body.page()).isEqualTo(1);
            assertThat(body.size()).isEqualTo(1);
            assertThat(body.executions())
                    .extracting(Execution::startedAt)
                    .containsExactlyElementsOf(expectedStartTimes);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_EXECUTION_HISTORY_READ, viewer.getActor());
        }

        @ParameterizedTest
        @ValueSource(strings = {"triggerName=cron", "triggerGroup=triggers"})
        void shouldRejectAnIncompleteTriggerFilter(String filter) {
            // given.
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<Void> response = viewer.get()
                    .uri(
                            "/api/external/quartz/{instanceId}/history?schedulerName=quartzScheduler&jobName=sample&jobGroup=jobs&"
                                    + filter,
                            instanceId)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @ParameterizedTest
        @ValueSource(strings = {"INVALID", "manual", ""})
        void shouldRejectAnUnknownExecutionType(String type) {
            // given.
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<String> response = viewer.get()
                    .uri(
                            "/api/external/quartz/{instanceId}/history?schedulerName=quartzScheduler&jobName=sample&jobGroup=jobs&type={type}",
                            instanceId,
                            type)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    @Nested
    class DeleteExecutionHistory {

        @Test
        void shouldDeleteHistory() {
            // given.
            executionResultRepository.save(history(
                    "execution-1",
                    Instant.parse("2026-11-26T08:00:00Z"),
                    true,
                    QuartzJobExecutionType.SCHEDULED,
                    "jobs"));
            Authority authority = roleService.findByName("EDITOR").orElseThrow().getEffectiveAuthorities().stream()
                    .filter(value -> value.getName().equals("quartz:write"))
                    .findFirst()
                    .orElseThrow();
            IdentityAwareRestTestClient editor = restClient.withRole(new DefaultRole("QUARTZ_ONLY", Set.of(authority)));

            // when.
            EntityExchangeResult<Void> response = editor.delete()
                    .uri(
                            "/api/external/quartz/{instanceId}/history?schedulerName=quartzScheduler&jobName=sample&jobGroup=jobs",
                            instanceId)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(executionResultRepository.findAll()).isEmpty();
            assertThat(server.getRequestCount()).isZero();
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_EXECUTION_HISTORY_DELETE, editor.getActor());
        }

        @Test
        void shouldRejectAnUnknownInstance() {
            // when.
            EntityExchangeResult<Void> response = restClient
                    .asEditor()
                    .delete()
                    .uri(
                            "/api/external/quartz/{instanceId}/history?schedulerName=quartzScheduler&jobName=sample&jobGroup=jobs",
                            "unknown-instance")
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(server.getRequestCount()).isZero();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "jobName=sample&jobGroup=jobs",
                    "schedulerName=quartzScheduler&jobGroup=jobs",
                    "schedulerName=quartzScheduler&jobName=sample"
                })
        void shouldRejectMissingJobIdentifiers(String query) {
            // given.
            QuartzExecutionResult execution = history(
                    "execution-1",
                    Instant.parse("2026-11-26T08:00:00Z"),
                    true,
                    QuartzJobExecutionType.SCHEDULED,
                    "jobs");
            executionResultRepository.save(execution);

            // when.
            EntityExchangeResult<Void> response = restClient
                    .asEditor()
                    .delete()
                    .uri("/api/external/quartz/{instanceId}/history?" + query, instanceId)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(executionResultRepository.findAll()).containsExactly(execution);
        }
    }

    @Nested
    class GetQuartzSchedulers {

        @ParameterizedTest
        @ValueSource(strings = {SCHEDULERS_JSON, "{\"schedulers\":[]}"})
        void shouldReturnSchedulers(String body) throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setBody(body).addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE));
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<String> response = viewer.get()
                    .uri("/api/external/quartz/{instanceId}", instanceId)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThatJson(response.getResponseBody()).isEqualTo(body);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("GET");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz");
            assertThat(request.getHeader("Authorization")).startsWith("Bearer ");
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_SCHEDULERS_READ, viewer.getActor());
        }

        @ParameterizedTest
        @ValueSource(ints = {400, 404, 500})
        void shouldHandleStarterError(int status) {
            // given.
            server.enqueue(new MockResponse().setResponseCode(status));

            // when.
            EntityExchangeResult<String> response = restClient
                    .asViewer()
                    .get()
                    .uri("/api/external/quartz/{instanceId}", instanceId)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus())
                    .isEqualTo(status == 400 ? HttpStatus.BAD_REQUEST : HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Nested
    class GetQuartzJobs {

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.master.api.external.endpoint.instance.QuartzApiTest#jobsRequests")
        void shouldReturnJobs(String body, String schedulerName, List<Double> expectedSuccessRates)
                throws InterruptedException {
            // given.
            Instant startedAt = Instant.parse("2026-11-26T08:00:00Z");
            executionResultRepository.saveAll(List.of(
                    history("success", startedAt, true, QuartzJobExecutionType.SCHEDULED, "jobs"),
                    history("failure", startedAt, false, QuartzJobExecutionType.SCHEDULED, "jobs"),
                    history("other-group-failure", startedAt, false, QuartzJobExecutionType.SCHEDULED, "other-group"),
                    history(
                            "successful-group",
                            startedAt,
                            true,
                            QuartzJobExecutionType.SCHEDULED,
                            "successful-group")));
            server.enqueue(new MockResponse().setBody(body).addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE));
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<String> response = viewer.post()
                    .uri("/api/external/quartz/{instanceId}/jobs", instanceId)
                    .body(new QuartzJobsRequest().schedulerName(schedulerName))
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThatJson(response.getResponseBody())
                    .when(IGNORING_EXTRA_FIELDS)
                    .isEqualTo(body);
            assertThatJson(response.getResponseBody())
                    .inPath("$.jobs[*].successRate")
                    .isEqualTo(expectedSuccessRates);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/jobs");
            assertThatJson(request.getBody().readUtf8()).node("schedulerName").isEqualTo(schedulerName);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_JOBS_READ, viewer.getActor());
        }

        @ParameterizedTest
        @ValueSource(ints = {400, 404, 500})
        void shouldHandleStarterError(int status) {
            // given.
            server.enqueue(new MockResponse().setResponseCode(status));

            // when.
            EntityExchangeResult<String> response = restClient
                    .asViewer()
                    .post()
                    .uri("/api/external/quartz/{instanceId}/jobs", instanceId)
                    .body(new QuartzJobsRequest().schedulerName("missing"))
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus())
                    .isEqualTo(status == 400 ? HttpStatus.BAD_REQUEST : HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Nested
    class ValidateCronExpression {

        @Test
        void shouldProxyValidationToStarter() throws InterruptedException {
            // given.
            String responseBody = "{\"valid\":true}";
            server.enqueue(
                    new MockResponse().setBody(responseBody).addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE));
            QuartzCronExpressionValidationRequest payload =
                    new QuartzCronExpressionValidationRequest().cronExpression("0 0 12 * * ? 2027");
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<String> response = viewer.post()
                    .uri("/api/external/quartz/{instanceId}/validateCronExpression", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThatJson(response.getResponseBody()).isEqualTo(responseBody);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/validateCronExpression");
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"cronExpression":"0 0 12 * * ? 2027"}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_CRON_EXPRESSION_VALIDATE, viewer.getActor());
        }
    }

    @Nested
    class ExecuteQuartzJob {

        @Test
        void shouldExecuteJob() throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzJobExecuteRequest payload = new QuartzJobExecuteRequest()
                    .schedulerName("quartzScheduler")
                    .jobName("sample name")
                    .jobGroup("sample group");
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/execute", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/execute");
            assertThat(request.getHeader("Content-Type")).startsWith(MediaType.APPLICATION_JSON_VALUE);
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"quartzScheduler","jobName":"sample name","jobGroup":"sample group"}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_JOB_EXECUTE, editor.getActor());
        }
    }

    @Nested
    class ValidateQuartzTriggerParameters {

        @ParameterizedTest
        @ValueSource(
                strings = {"{\"valid\":true,\"message\":null}", "{\"valid\":false,\"message\":\"Invalid parameter\"}"})
        void shouldProxyValidationResult(String body) throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setBody(body).addHeader("Content-Type", ACTUATOR_RESPONSE_CONTENT_TYPE));
            QuartzTriggerExecuteRequest payload = new QuartzTriggerExecuteRequest()
                    .schedulerName("night shift")
                    .triggerName("sample trigger")
                    .triggerGroup("triggers")
                    .parameters(Map.of("batchSize", "20"));
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<String> response = viewer.post()
                    .uri("/api/external/quartz/{instanceId}/validateTriggerParameters", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThatJson(response.getResponseBody()).isEqualTo(body);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/validateTriggerParameters");
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"night shift","triggerName":"sample trigger","triggerGroup":"triggers","parameters":{"batchSize":"20"}}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_TRIGGER_PARAMETERS_VALIDATE, viewer.getActor());
        }

        @ParameterizedTest
        @ValueSource(ints = {400, 404, 500})
        void shouldReportStarterErrors(int status) {
            // given.
            server.enqueue(new MockResponse().setResponseCode(status));
            QuartzTriggerExecuteRequest payload = new QuartzTriggerExecuteRequest()
                    .schedulerName("quartzScheduler")
                    .triggerName("cron")
                    .triggerGroup("triggers")
                    .parameters(Map.of());

            // when.
            EntityExchangeResult<Void> response = restClient
                    .asViewer()
                    .post()
                    .uri("/api/external/quartz/{instanceId}/validateTriggerParameters", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus())
                    .isEqualTo(status == 400 ? HttpStatus.BAD_REQUEST : HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Nested
    class ExecuteQuartzTrigger {

        @Test
        void shouldProxyTriggerParameters() throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzTriggerExecuteRequest payload = new QuartzTriggerExecuteRequest()
                    .schedulerName("night shift")
                    .triggerName("sample trigger")
                    .triggerGroup("triggers")
                    .parameters(Map.of("batchSize", "20"));
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/executeTrigger", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/executeTrigger");
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"night shift","triggerName":"sample trigger","triggerGroup":"triggers","parameters":{"batchSize":"20"}}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_TRIGGER_EXECUTE, editor.getActor());
        }
    }

    @Nested
    class TriggerRequestValidation {

        @ParameterizedTest
        @MethodSource(
                "com.axelixlabs.axelix.master.api.external.endpoint.instance.QuartzApiTest#missingTriggerRequestFields")
        void shouldRejectNullFieldsWithoutContactingStarter(String operation, String field) {
            // given.
            Map<String, Object> payload = new HashMap<>(Map.of(
                    "schedulerName",
                    "quartzScheduler",
                    "triggerName",
                    "cron",
                    "triggerGroup",
                    "triggers",
                    "parameters",
                    Map.of()));
            payload.put(field, null);

            // when.
            EntityExchangeResult<Void> response = restClient
                    .asEditor()
                    .post()
                    .uri("/api/external/quartz/{instanceId}/{operation}", instanceId, operation)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(server.getRequestCount()).isZero();
        }

        @ParameterizedTest
        @ValueSource(strings = {"executeTrigger", "validateTriggerParameters"})
        void shouldRejectNullParameterValuesWithoutContactingStarter(String operation) {
            // given.
            Map<String, String> parameters = new HashMap<>();
            parameters.put("batchSize", null);
            QuartzTriggerExecuteRequest payload = new QuartzTriggerExecuteRequest()
                    .schedulerName("quartzScheduler")
                    .triggerName("cron")
                    .triggerGroup("triggers")
                    .parameters(parameters);

            // when.
            EntityExchangeResult<Void> response = restClient
                    .asEditor()
                    .post()
                    .uri("/api/external/quartz/{instanceId}/{operation}", instanceId, operation)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(server.getRequestCount()).isZero();
        }
    }

    @Nested
    class PauseQuartzJob {

        @Test
        void shouldPauseJob() throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzJobPauseRequest payload = new QuartzJobPauseRequest()
                    .schedulerName("quartzScheduler")
                    .jobName("sample name")
                    .jobGroup("sample group");
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/pauseJob", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/pauseJob");
            assertThat(request.getHeader("Content-Type")).startsWith(MediaType.APPLICATION_JSON_VALUE);
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"quartzScheduler","jobName":"sample name","jobGroup":"sample group"}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_JOB_PAUSE, editor.getActor());
        }
    }

    @Nested
    class ResumeQuartzJob {

        @Test
        void shouldResumeJob() throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzJobResumeRequest payload = new QuartzJobResumeRequest()
                    .schedulerName("quartzScheduler")
                    .jobName("sample name")
                    .jobGroup("sample group");
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/resumeJob", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/resumeJob");
            assertThat(request.getHeader("Content-Type")).startsWith(MediaType.APPLICATION_JSON_VALUE);
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"quartzScheduler","jobName":"sample name","jobGroup":"sample group"}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_JOB_RESUME, editor.getActor());
        }
    }

    @Nested
    class PauseQuartzTrigger {

        @Test
        void shouldPauseTrigger() throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzTriggerPauseRequest payload = new QuartzTriggerPauseRequest()
                    .schedulerName("quartzScheduler")
                    .triggerName("sample name")
                    .triggerGroup("sample group");
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/pauseTrigger", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/pauseTrigger");
            assertThat(request.getHeader("Content-Type")).startsWith(MediaType.APPLICATION_JSON_VALUE);
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"quartzScheduler","triggerName":"sample name","triggerGroup":"sample group"}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_TRIGGER_PAUSE, editor.getActor());
        }
    }

    @Nested
    class ResumeQuartzTrigger {

        @Test
        void shouldResumeTrigger() throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzTriggerResumeRequest payload = new QuartzTriggerResumeRequest()
                    .schedulerName("quartzScheduler")
                    .triggerName("sample name")
                    .triggerGroup("sample group");
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/resumeTrigger", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/resumeTrigger");
            assertThat(request.getHeader("Content-Type")).startsWith(MediaType.APPLICATION_JSON_VALUE);
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"quartzScheduler","triggerName":"sample name","triggerGroup":"sample group"}
                    """);
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_TRIGGER_RESUME, editor.getActor());
        }
    }

    @Nested
    class ModifyQuartzTriggerCronExpression {

        @ParameterizedTest
        @ValueSource(strings = {"0/10 * * * * ?", "not a cron"})
        void shouldProxyCronExpressionForStarterToValidate(String cronExpression) throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzTriggerCronExpressionModifyRequest payload = new QuartzTriggerCronExpressionModifyRequest()
                    .schedulerName("night shift")
                    .triggerName("sample name")
                    .triggerGroup("sample group")
                    .cronExpression(cronExpression);
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/modify/cron-expression", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/modify/cron-expression");
            assertThat(request.getHeader("Content-Type")).startsWith(MediaType.APPLICATION_JSON_VALUE);
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"night shift","triggerName":"sample name","triggerGroup":"sample group","cronExpression":"%s"}
                    """.formatted(cronExpression));
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_TRIGGER_CRON_EXPRESSION_MODIFY, editor.getActor());
        }

        @ParameterizedTest
        @ValueSource(strings = {"schedulerName", "triggerName", "triggerGroup", "cronExpression"})
        void shouldRejectMissingFieldWithoutContactingStarter(String missingField) {
            // given.
            Map<String, Object> payload = new HashMap<>(Map.of(
                    "schedulerName",
                    "quartzScheduler",
                    "triggerName",
                    "cron",
                    "triggerGroup",
                    "triggers",
                    "cronExpression",
                    "0/10 * * * * ?"));
            payload.remove(missingField);

            // when.
            EntityExchangeResult<Void> response = restClient
                    .asEditor()
                    .post()
                    .uri("/api/external/quartz/{instanceId}/modify/cron-expression", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(server.getRequestCount()).isZero();
        }
    }

    @Nested
    class ModifyQuartzTriggerInterval {

        @ParameterizedTest
        @ValueSource(longs = {1, 60000})
        void shouldProxyInterval(long intervalMillis) throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setResponseCode(204));
            QuartzTriggerIntervalModifyRequest payload = new QuartzTriggerIntervalModifyRequest()
                    .schedulerName("night shift")
                    .triggerName("sample name")
                    .triggerGroup("sample group")
                    .intervalMillis(intervalMillis);
            IdentityAwareRestTestClient editor = restClient.asEditor();

            // when.
            EntityExchangeResult<Void> response = editor.post()
                    .uri("/api/external/quartz/{instanceId}/modify/interval", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("POST");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-quartz/modify/interval");
            assertThat(request.getHeader("Content-Type")).startsWith(MediaType.APPLICATION_JSON_VALUE);
            assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                    {"schedulerName":"night shift","triggerName":"sample name","triggerGroup":"sample group","intervalMillis":%d}
                    """.formatted(intervalMillis));
            assertSuccessfulCallback(MasterWebEndpoints.QUARTZ_TRIGGER_INTERVAL_MODIFY, editor.getActor());
        }

        @ParameterizedTest
        @ValueSource(strings = {"schedulerName", "triggerName", "triggerGroup", "intervalMillis"})
        void shouldRejectMissingFieldWithoutContactingStarter(String missingField) {
            // given.
            Map<String, Object> payload = new HashMap<>(Map.of(
                    "schedulerName",
                    "quartzScheduler",
                    "triggerName",
                    "simple",
                    "triggerGroup",
                    "triggers",
                    "intervalMillis",
                    60000));
            payload.remove(missingField);

            // when.
            EntityExchangeResult<Void> response = restClient
                    .asEditor()
                    .post()
                    .uri("/api/external/quartz/{instanceId}/modify/interval", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(server.getRequestCount()).isZero();
        }

        @ParameterizedTest
        @ValueSource(longs = {0, -1})
        void shouldRejectNonPositiveIntervalWithoutContactingStarter(long intervalMillis) {
            // given.
            QuartzTriggerIntervalModifyRequest payload = new QuartzTriggerIntervalModifyRequest()
                    .schedulerName("quartzScheduler")
                    .triggerName("simple")
                    .triggerGroup("triggers")
                    .intervalMillis(intervalMillis);

            // when.
            EntityExchangeResult<Void> response = restClient
                    .asEditor()
                    .post()
                    .uri("/api/external/quartz/{instanceId}/modify/interval", instanceId)
                    .body(payload)
                    .exchange()
                    .returnResult(Void.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(server.getRequestCount()).isZero();
        }
    }

    @ParameterizedTest
    @MethodSource("endpointRequests")
    void shouldRejectUnknownInstance(String path, HttpMethod method, Object payload) {
        // given.
        String unknownInstanceId = UUID.randomUUID().toString();

        // when.
        var spec = restClient.asEditor().method(method).uri("/api/external" + path, unknownInstanceId);
        if (payload != null) {
            spec.body(payload);
        }
        EntityExchangeResult<String> response = spec.exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(server.getRequestCount()).isZero();
    }

    @ParameterizedTest
    @MethodSource("endpointRequests")
    void shouldHandleUnavailableInstance(String path, HttpMethod method, Object payload) throws IOException {
        // given.
        server.shutdown();

        // when.
        var spec = restClient.asEditor().method(method).uri("/api/external" + path, instanceId);
        if (payload != null) {
            spec.body(payload);
        }
        EntityExchangeResult<String> response = spec.exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @ParameterizedTest
    @MethodSource("managementErrors")
    void shouldHandleManagementError(String path, Object payload, int status) {
        // given.
        server.enqueue(new MockResponse().setResponseCode(status));

        // when.
        EntityExchangeResult<String> response = restClient
                .asEditor()
                .post()
                .uri("/api/external" + path, instanceId)
                .body(payload)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus())
                .isEqualTo(status == 400 ? HttpStatus.BAD_REQUEST : HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @ParameterizedTest
    @MethodSource("quartzAuthorities")
    void shouldAllowQuartzAuthority(String path, Object payload, MasterWebEndpoint target, String roleName) {
        // given.
        Authority authority = roleService.findByName(roleName).orElseThrow().getEffectiveAuthorities().stream()
                .filter(value -> value.getName().equals("quartz:write"))
                .findFirst()
                .orElseThrow();
        IdentityAwareRestTestClient editor = restClient.withRole(new DefaultRole("QUARTZ_ONLY", Set.of(authority)));
        server.enqueue(new MockResponse().setResponseCode(204));

        // when.
        EntityExchangeResult<Void> response = editor.post()
                .uri("/api/external" + path, instanceId)
                .body(payload)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertSuccessfulCallback(target, editor.getActor());
    }

    @ParameterizedTest
    @MethodSource("managementRequests")
    void shouldRejectScheduledTasksAuthority(String path, Object payload, MasterWebEndpoint target) {
        // given.
        Authority authority = roleService.findByName("EDITOR").orElseThrow().getEffectiveAuthorities().stream()
                .filter(value -> value.getName().equals("scheduled-tasks:write"))
                .findFirst()
                .orElseThrow();
        IdentityAwareRestTestClient editor = restClient.withRole(new DefaultRole("SCHEDULED_ONLY", Set.of(authority)));

        // when.
        EntityExchangeResult<Void> response = editor.post()
                .uri("/api/external" + path, instanceId)
                .body(payload)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(server.getRequestCount()).isZero();
        assertAccessDenied(target);
    }

    static Stream<Arguments> historyFilters() {
        Instant startedAt = Instant.parse("2026-11-26T08:00:00Z");
        return Stream.of(
                Arguments.of("&type=MANUAL", 5L, List.of(startedAt.plusSeconds(4))),
                Arguments.of("&triggerName=cron&triggerGroup=triggers", 4L, List.of(startedAt.plusSeconds(2))),
                Arguments.of("&failedOnly=true", 5L, List.of(startedAt.plusSeconds(4))),
                Arguments.of(
                        "&type=MANUAL&triggerName=cron&triggerGroup=triggers&failedOnly=true", 2L, List.of(startedAt)),
                Arguments.of("&failedOnly=false", 6L, List.of(startedAt.plusSeconds(4))),
                Arguments.of("&triggerName=missing&triggerGroup=triggers", 0L, List.of()));
    }

    static Stream<Arguments> missingTriggerRequestFields() {
        return Stream.of("executeTrigger", "validateTriggerParameters")
                .flatMap(operation -> Stream.of("schedulerName", "triggerName", "triggerGroup", "parameters")
                        .map(field -> Arguments.of(operation, field)));
    }

    static Stream<Arguments> jobsRequests() {
        return Stream.of("quartzScheduler", "night shift", "night%20shift").flatMap(name -> {
            List<Double> successRates = name.equals("quartzScheduler")
                    ? Arrays.asList(50.0, 0.0, 100.0, null)
                    : Arrays.asList(null, null, null, null);
            return Stream.of(
                    Arguments.of(JOBS_JSON, name, successRates),
                    Arguments.of("{\"jobs\":[],\"executions\":[]}", name, List.of()));
        });
    }

    static Stream<Arguments> endpointRequests() {
        return Stream.concat(
                Stream.of(
                        Arguments.of("/quartz/{instanceId}", HttpMethod.GET, null),
                        Arguments.of(
                                "/quartz/{instanceId}/jobs",
                                HttpMethod.POST,
                                new QuartzJobsRequest().schedulerName("quartzScheduler")),
                        Arguments.of(
                                "/quartz/{instanceId}/validateTriggerParameters",
                                HttpMethod.POST,
                                new QuartzTriggerExecuteRequest()
                                        .schedulerName("quartzScheduler")
                                        .triggerName("cron")
                                        .triggerGroup("triggers")
                                        .parameters(Map.of())),
                        Arguments.of(
                                "/quartz/{instanceId}/validateCronExpression",
                                HttpMethod.POST,
                                new QuartzCronExpressionValidationRequest().cronExpression("0 0 12 * * ? 2027"))),
                managementRequests()
                        .map(arguments -> Arguments.of(
                                arguments.get()[0], HttpMethod.POST, arguments.get()[1])));
    }

    static Stream<Arguments> managementRequests() {
        return Stream.of(
                Arguments.of(
                        "/quartz/{instanceId}/modify/cron-expression",
                        new QuartzTriggerCronExpressionModifyRequest()
                                .schedulerName("quartzScheduler")
                                .triggerName("cron")
                                .triggerGroup("triggers")
                                .cronExpression("0/10 * * * * ?"),
                        MasterWebEndpoints.QUARTZ_TRIGGER_CRON_EXPRESSION_MODIFY),
                Arguments.of(
                        "/quartz/{instanceId}/modify/interval",
                        new QuartzTriggerIntervalModifyRequest()
                                .schedulerName("quartzScheduler")
                                .triggerName("simple")
                                .triggerGroup("triggers")
                                .intervalMillis(60000L),
                        MasterWebEndpoints.QUARTZ_TRIGGER_INTERVAL_MODIFY),
                Arguments.of(
                        "/quartz/{instanceId}/execute",
                        new QuartzJobExecuteRequest()
                                .schedulerName("quartzScheduler")
                                .jobName("job")
                                .jobGroup("jobs"),
                        MasterWebEndpoints.QUARTZ_JOB_EXECUTE),
                Arguments.of(
                        "/quartz/{instanceId}/executeTrigger",
                        new QuartzTriggerExecuteRequest()
                                .schedulerName("quartzScheduler")
                                .triggerName("cron")
                                .triggerGroup("triggers")
                                .parameters(Map.of()),
                        MasterWebEndpoints.QUARTZ_TRIGGER_EXECUTE),
                Arguments.of(
                        "/quartz/{instanceId}/pauseJob",
                        new QuartzJobPauseRequest()
                                .schedulerName("quartzScheduler")
                                .jobName("job")
                                .jobGroup("jobs"),
                        MasterWebEndpoints.QUARTZ_JOB_PAUSE),
                Arguments.of(
                        "/quartz/{instanceId}/resumeJob",
                        new QuartzJobResumeRequest()
                                .schedulerName("quartzScheduler")
                                .jobName("job")
                                .jobGroup("jobs"),
                        MasterWebEndpoints.QUARTZ_JOB_RESUME),
                Arguments.of(
                        "/quartz/{instanceId}/pauseTrigger",
                        new QuartzTriggerPauseRequest()
                                .schedulerName("quartzScheduler")
                                .triggerName("cron")
                                .triggerGroup("triggers"),
                        MasterWebEndpoints.QUARTZ_TRIGGER_PAUSE),
                Arguments.of(
                        "/quartz/{instanceId}/resumeTrigger",
                        new QuartzTriggerResumeRequest()
                                .schedulerName("quartzScheduler")
                                .triggerName("cron")
                                .triggerGroup("triggers"),
                        MasterWebEndpoints.QUARTZ_TRIGGER_RESUME));
    }

    static Stream<Arguments> quartzAuthorities() {
        return managementRequests()
                .flatMap(arguments -> Stream.of("EDITOR", "ADMIN")
                        .map(roleName -> Arguments.of(
                                arguments.get()[0],
                                arguments.get()[1],
                                arguments.get()[2],
                                roleName)));
    }

    static Stream<Arguments> managementErrors() {
        return managementRequests()
                .flatMap(arguments -> Stream.of(400, 404, 500)
                        .map(status ->
                                Arguments.of(arguments.get()[0], arguments.get()[1], status)));
    }

    private QuartzExecutionResult history(
            String id, Instant startedAt, boolean success, QuartzJobExecutionType type, String jobGroup) {
        return history(id, startedAt, success, type, jobGroup, "cron", "triggers");
    }

    private QuartzExecutionResult history(
            String id,
            Instant startedAt,
            boolean success,
            QuartzJobExecutionType type,
            String jobGroup,
            String triggerName,
            String triggerGroup) {
        return new QuartzExecutionResult(
                id,
                "com.axelixlabs",
                "test-object-factory-app",
                instanceId,
                "test-instance",
                "quartzScheduler",
                "sample",
                jobGroup,
                triggerName,
                triggerGroup,
                startedAt,
                100,
                success,
                success ? null : "IllegalStateException",
                success ? null : "boom",
                type);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_TRIGGER_CRON_EXPRESSION_MODIFY,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/modify/cron-expression"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_TRIGGER_INTERVAL_MODIFY,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/modify/interval"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_SCHEDULERS_READ,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_EXECUTION_HISTORY_READ,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/history?schedulerName=quartzScheduler&jobName=job&jobGroup=jobs"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_EXECUTION_HISTORY_DELETE,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/history?schedulerName=quartzScheduler&jobName=job&jobGroup=jobs"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_JOBS_READ,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/jobs"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_JOB_EXECUTE,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/execute"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_TRIGGER_EXECUTE,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/executeTrigger"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_JOB_PAUSE,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/pauseJob"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_JOB_RESUME,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/resumeJob"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_TRIGGER_PAUSE,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/pauseTrigger"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_TRIGGER_RESUME,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/resumeTrigger"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_TRIGGER_PARAMETERS_VALIDATE,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/validateTriggerParameters"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.QUARTZ_CRON_EXPRESSION_VALIDATE,
                        "/api/external/quartz/00000000-0000-0000-0000-000000000001/validateCronExpression"));
    }
}
