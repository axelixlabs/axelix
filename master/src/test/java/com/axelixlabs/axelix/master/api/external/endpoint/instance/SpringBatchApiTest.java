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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse.Summary;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult.StepExecution;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.repository.SpringBatchExecutionResultRepository;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link SpringBatchApi}.
 *
 * @author Nikita Kirillov
 */
class SpringBatchApiTest extends AbstractProtectedEndpointTest {

    private static final String BATCH_JOBS_JSON = "{\"jobs\":[],\"executions\":[]}";
    private static final String GROUP_ID = "com.axelixlabs";
    private static final String ARTIFACT_ID = "sample-app";
    private static final String BEAN_NAME = "importJob";
    private static final String JOB_NAME = "import";

    private final String instanceId = UUID.randomUUID().toString();
    private final List<String> storedObservationIds = new ArrayList<>();

    @Autowired
    private RestTestClientBuilder restClient;

    @Autowired
    private InstanceRegistry registry;

    @Autowired
    private SpringBatchExecutionResultRepository executionResultRepository;

    private MockWebServer server;

    @BeforeEach
    void prepare() throws IOException {
        server = new MockWebServer();
        server.start();
        registry.register(TestInstanceFactory.withApplicationId(
                instanceId, server.url("/actuator").toString(), ApplicationId.of(GROUP_ID, ARTIFACT_ID)));
    }

    @AfterEach
    void cleanup() throws IOException {
        registry.deRegister(InstanceId.of(instanceId));
        executionResultRepository.deleteAllById(storedObservationIds);
        storedObservationIds.clear();
        server.shutdown();
    }

    @Nested
    class GetJobs {

        @Test
        void shouldProxyTheJobsAndCurrentExecutions() throws InterruptedException {
            // given.
            server.enqueue(new MockResponse().setBody(BATCH_JOBS_JSON).addHeader("Content-Type", "application/json"));
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<String> response = viewer.get()
                    .uri("/api/external/spring-batch/{instanceId}/jobs", instanceId)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
            assertThat(response.getResponseBody()).isEqualTo(BATCH_JOBS_JSON);
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertThat(request.getMethod()).isEqualTo("GET");
            assertThat(request.getPath()).isEqualTo("/actuator/axelix-spring-batch");
            assertThat(request.getHeader("Authorization")).startsWith("Bearer ");
            assertSuccessfulCallback(MasterWebEndpoints.SPRING_BATCH_JOBS_READ, viewer.getActor());
        }
    }

    @Nested
    class GetExecutionHistory {

        @Test
        void shouldReturnThePagedJobHistoryIncludingStepExecutions() {
            // given.
            saveAll(List.of(
                    execution("older", "replica-1", "2026-09-27T10:00:00", List.of()),
                    execution("newer", "replica-2", "2026-09-27T10:01:00", List.of(step()))));
            IdentityAwareRestTestClient viewer = restClient.asViewer();

            // when.
            EntityExchangeResult<SpringBatchExecutionHistoryResponse> response = viewer.get()
                    .uri(
                            "/api/external/spring-batch/{instanceId}/history?beanName={beanName}&jobName={jobName}&page=0&size=1",
                            instanceId,
                            BEAN_NAME,
                            JOB_NAME)
                    .exchange()
                    .returnResult(SpringBatchExecutionHistoryResponse.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            SpringBatchExecutionHistoryResponse body = response.getResponseBody();
            assertThat(body.summary())
                    .isEqualTo(new Summary("2026-09-27T10:01:00Z", 2, 0, 100.0, 60_000, 60_000.0, 60_000, 60_000));
            assertThat(body.totalExecutions()).isEqualTo(2);
            assertThat(body.page()).isZero();
            assertThat(body.size()).isOne();
            assertThat(body.executions()).singleElement().satisfies(execution -> {
                assertThat(execution.observationId()).isEqualTo("newer");
                assertThat(execution.instanceId()).isEqualTo("replica-2");
                assertThat(execution.createdAt()).isEqualTo("2026-09-27T10:01:00");
                assertThat(execution.startedAt()).isEqualTo("2026-09-27T10:01:00Z");
                assertThat(execution.durationMillis()).isEqualTo(60_000L);
                assertThat(execution.steps()).hasSize(1);
                assertThat(execution.steps().getFirst().name()).isEqualTo("read");
                assertThat(execution.steps().getFirst().readCount()).isEqualTo(7L);
            });
            assertSuccessfulCallback(MasterWebEndpoints.SPRING_BATCH_EXECUTION_HISTORY_READ, viewer.getActor());
        }

        @Test
        void shouldReturnAnEmptyHistoryWithDefaultPagination() {
            // when.
            IdentityAwareRestTestClient viewer = restClient.asViewer();
            EntityExchangeResult<SpringBatchExecutionHistoryResponse> response = viewer.get()
                    .uri(
                            "/api/external/spring-batch/{instanceId}/history?beanName={beanName}&jobName={jobName}",
                            instanceId,
                            BEAN_NAME,
                            JOB_NAME)
                    .exchange()
                    .returnResult(SpringBatchExecutionHistoryResponse.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
            assertThat(response.getResponseBody())
                    .isEqualTo(new SpringBatchExecutionHistoryResponse(null, List.of(), 0, 0, 30));
            assertSuccessfulCallback(MasterWebEndpoints.SPRING_BATCH_EXECUTION_HISTORY_READ, viewer.getActor());
        }

        @ParameterizedTest
        @CsvSource({"-1, 30", "0, 0"})
        void shouldRejectInvalidPageRequests(int page, int size) {
            // when.
            EntityExchangeResult<String> response = restClient
                    .asViewer()
                    .get()
                    .uri(
                            "/api/external/spring-batch/{instanceId}/history?beanName={beanName}&jobName={jobName}&page={page}&size={size}",
                            instanceId,
                            BEAN_NAME,
                            JOB_NAME,
                            page,
                            size)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        void shouldRejectAnUnknownInstance() {
            // when.
            EntityExchangeResult<String> response = restClient
                    .asViewer()
                    .get()
                    .uri(
                            "/api/external/spring-batch/{instanceId}/history?beanName={beanName}&jobName={jobName}",
                            "unknown-instance",
                            BEAN_NAME,
                            JOB_NAME)
                    .exchange()
                    .returnResult(String.class);

            // then.
            assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    private void saveAll(List<SpringBatchExecutionResult> executions) {
        storedObservationIds.addAll(executions.stream()
                .map(SpringBatchExecutionResult::observationId)
                .toList());
        executionResultRepository.saveAll(executions);
    }

    private static SpringBatchExecutionResult execution(
            String observationId, String reportedInstanceId, String createdAt, List<StepExecution> steps) {
        return new SpringBatchExecutionResult(
                observationId,
                GROUP_ID,
                ARTIFACT_ID,
                reportedInstanceId,
                reportedInstanceId,
                BEAN_NAME,
                JOB_NAME,
                1L,
                1L,
                "COMPLETED",
                "COMPLETED",
                "",
                createdAt,
                createdAt + "Z",
                60_000L,
                1L,
                steps.size(),
                steps);
    }

    private static StepExecution step() {
        return new StepExecution(
                2L,
                "read",
                "COMPLETED",
                "COMPLETED",
                "",
                "2026-09-27T10:01:00",
                "2026-09-27T10:02:00",
                7L,
                7L,
                0L,
                0L,
                0L,
                0L,
                1L,
                0L);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.SPRING_BATCH_JOBS_READ,
                        "/api/external/spring-batch/00000000-0000-0000-0000-000000000001/jobs"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.SPRING_BATCH_EXECUTION_HISTORY_READ,
                        "/api/external/spring-batch/00000000-0000-0000-0000-000000000001/history"
                                + "?beanName=importJob&jobName=import"));
    }
}
