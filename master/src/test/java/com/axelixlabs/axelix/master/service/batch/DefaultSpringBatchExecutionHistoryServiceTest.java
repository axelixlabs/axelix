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
package com.axelixlabs.axelix.master.service.batch;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;

import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse.JobExecution;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse.Step;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse.Summary;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult.StepExecution;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.repository.SpringBatchExecutionResultRepository;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.database.DatabaseMatrixTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link DefaultSpringBatchExecutionHistoryService}.
 *
 * @author Nikita Kirillov
 */
@DatabaseMatrixTest
class DefaultSpringBatchExecutionHistoryServiceTest {

    private static final String INSTANCE_ID = UUID.randomUUID().toString();
    private static final String GROUP_ID = "com.axelixlabs";
    private static final String ARTIFACT_ID = "sample-app";
    private static final String BEAN_NAME = "importJob";
    private static final String JOB_NAME = "import";

    @Autowired
    private SpringBatchExecutionHistoryService subject;

    @Autowired
    private SpringBatchExecutionResultRepository repository;

    @Autowired
    private InstanceRegistry instanceRegistry;

    @BeforeEach
    void setUp() {
        instanceRegistry.register(TestInstanceFactory.create(INSTANCE_ID, GROUP_ID, ARTIFACT_ID));
    }

    @AfterEach
    void cleanup() {
        instanceRegistry.deRegister(InstanceId.of(INSTANCE_ID));
        repository.deleteAll();
    }

    @Test
    void appendHistory_shouldStoreOnlyNewObservations() {
        // given.
        SpringBatchExecutionResult stored = execution("stored");
        SpringBatchExecutionResult first = execution("first");
        SpringBatchExecutionResult duplicate = execution("first");
        SpringBatchExecutionResult newExecution = execution("new");
        subject.appendHistory(List.of(stored));

        // when.
        subject.appendHistory(List.of(stored, first, duplicate, newExecution));

        // then.
        assertThat(repository.findAll())
                .extracting(SpringBatchExecutionResult::observationId)
                .containsExactlyInAnyOrder("stored", "first", "new");
    }

    @Test
    void findHistory_shouldReturnTheNewestPageAcrossApplicationInstancesWithSteps() {
        // given.
        repository.saveAll(List.of(
                execution(
                        "old",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-1",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:00",
                        List.of()),
                execution(
                        "new",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-2",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:01:00",
                        List.of(step())),
                execution(
                        "other-bean",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-1",
                        "otherJob",
                        JOB_NAME,
                        "2026-09-27T10:02:00",
                        List.of()),
                execution(
                        "other-app",
                        GROUP_ID,
                        "other-app",
                        "replica-3",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:03:00",
                        List.of())));

        // when.
        SpringBatchExecutionHistoryResponse response =
                subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, 0, 1);

        // then.
        assertThat(response.totalExecutions()).isEqualTo(2);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isOne();
        assertThat(response.executions())
                .containsExactly(new JobExecution(
                        "new",
                        BEAN_NAME,
                        JOB_NAME,
                        "replica-2",
                        "instance-name",
                        1L,
                        1L,
                        "COMPLETED",
                        "COMPLETED",
                        "",
                        "2026-09-27T10:01:00",
                        null,
                        null,
                        1,
                        List.of(new Step(
                                2L,
                                "read",
                                "COMPLETED",
                                "COMPLETED",
                                "",
                                "2026-09-27T10:01:01",
                                "2026-09-27T10:01:02",
                                7L,
                                7L,
                                0L,
                                0L,
                                0L,
                                0L,
                                1L,
                                0L))));
    }

    @Test
    void findHistory_shouldSummarizeAllExecutionsAndUseAvailableDurations() {
        // given.
        repository.saveAll(List.of(
                execution(
                        "short",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-1",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:00",
                        "COMPLETED",
                        "2026-09-27T10:00:00",
                        10L,
                        List.of()),
                execution(
                        "medium",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-1",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:01",
                        "FAILED",
                        "2026-09-27T10:00:01",
                        100L,
                        List.of()),
                execution(
                        "long",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-2",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:02",
                        "COMPLETED",
                        "2026-09-27T10:00:02",
                        200L,
                        List.of()),
                execution(
                        "not-started",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-2",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:03",
                        "FAILED",
                        null,
                        null,
                        List.of())));

        // when.
        SpringBatchExecutionHistoryResponse response =
                subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, 0, 1);

        // then.
        assertThat(response.summary()).isEqualTo(new Summary("2026-09-27T10:00:03", 4, 2, 50.0, 103, 100.0, 200, 200));
        assertThat(response.totalExecutions()).isEqualTo(4);
        assertThat(response.executions()).hasSize(1);
    }

    @Test
    void findHistory_shouldReturnTheRequestedLaterPage() {
        // given.
        repository.saveAll(List.of(
                execution(
                        "old",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-1",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:00",
                        List.of()),
                execution(
                        "new",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-2",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:01:00",
                        List.of())));

        // when.
        SpringBatchExecutionHistoryResponse response =
                subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, 1, 1);

        // then.
        assertThat(response.totalExecutions()).isEqualTo(2);
        assertThat(response.page()).isOne();
        assertThat(response.executions())
                .extracting(JobExecution::observationId)
                .containsExactly("old");
    }

    @Test
    void findHistory_shouldOrderByUtcStartTimestampAcrossReplicas() {
        // given.
        repository.saveAll(List.of(
                execution(
                        "utc-replica",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-utc",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:00",
                        "COMPLETED",
                        "2026-09-27T10:00:00Z",
                        1_000L,
                        List.of()),
                execution(
                        "new-york-replica",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-new-york",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T06:01:00",
                        "COMPLETED",
                        "2026-09-27T10:01:00Z",
                        1_000L,
                        List.of())));

        // when.
        SpringBatchExecutionHistoryResponse response =
                subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, 0, 1);

        // then.
        assertThat(response.executions())
                .extracting(JobExecution::observationId)
                .containsExactly("new-york-replica");
    }

    @Test
    void findHistory_shouldOrderFractionalUtcStartTimesChronologically() {
        // given.
        repository.saveAll(List.of(
                execution(
                        "slightly-older",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-1",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:01:00",
                        "COMPLETED",
                        "2026-09-27T10:00:00.100000000Z",
                        1_000L,
                        List.of()),
                execution(
                        "slightly-newer",
                        GROUP_ID,
                        ARTIFACT_ID,
                        "replica-2",
                        BEAN_NAME,
                        JOB_NAME,
                        "2026-09-27T10:00:00",
                        "COMPLETED",
                        "2026-09-27T10:00:00.100001000Z",
                        1_000L,
                        List.of())));

        // when.
        SpringBatchExecutionHistoryResponse response =
                subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, 0, 1);

        // then.
        assertThat(response.executions())
                .extracting(JobExecution::observationId)
                .containsExactly("slightly-newer");
    }

    @Test
    void findHistory_shouldUseMonotonicDurationAcrossDaylightSavingTransition() {
        // given.
        repository.save(execution(
                "dst-overlap",
                GROUP_ID,
                ARTIFACT_ID,
                "replica-1",
                BEAN_NAME,
                JOB_NAME,
                "2026-11-01T01:59:00",
                "COMPLETED",
                "2026-11-01T01:59:00",
                120_000L,
                List.of()));

        // when.
        SpringBatchExecutionHistoryResponse response =
                subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, 0, 1);

        // then.
        assertThat(response.summary().averageDurationMillis()).isEqualTo(120_000L);
    }

    @Test
    void findHistory_shouldReturnAnEmptyResponseWhenThereAreNoMatchingExecutions() {
        // when.
        SpringBatchExecutionHistoryResponse response =
                subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, 0, 10);

        // then.
        assertThat(response).isEqualTo(new SpringBatchExecutionHistoryResponse(null, List.of(), 0, 0, 10));
    }

    @ParameterizedTest
    @CsvSource({"-1, 10", "0, 0"})
    void findHistory_shouldRejectInvalidPageRequests(int page, int size) {
        // when / then.
        assertThatThrownBy(() -> subject.findHistory(InstanceId.of(INSTANCE_ID), BEAN_NAME, JOB_NAME, page, size))
                .isInstanceOf(com.axelixlabs.axelix.master.service.transport.BadRequestException.class);
    }

    @Test
    void findHistory_shouldRejectAnUnknownInstance() {
        // when / then.
        assertThatThrownBy(() -> subject.findHistory(InstanceId.of("unknown-instance"), BEAN_NAME, JOB_NAME, 0, 10))
                .isInstanceOf(com.axelixlabs.axelix.master.exception.InstanceNotFoundException.class);
    }

    private static SpringBatchExecutionResult execution(String observationId) {
        return execution(
                observationId,
                GROUP_ID,
                ARTIFACT_ID,
                INSTANCE_ID,
                BEAN_NAME,
                JOB_NAME,
                "2026-09-27T10:00:00",
                List.of());
    }

    private static SpringBatchExecutionResult execution(
            String observationId,
            String groupId,
            String artifactId,
            String instanceId,
            String beanName,
            String jobName,
            String createdAt,
            List<StepExecution> steps) {
        return execution(
                observationId,
                groupId,
                artifactId,
                instanceId,
                beanName,
                jobName,
                createdAt,
                "COMPLETED",
                null,
                null,
                steps);
    }

    private static SpringBatchExecutionResult execution(
            String observationId,
            String groupId,
            String artifactId,
            String instanceId,
            String beanName,
            String jobName,
            String createdAt,
            String status,
            @Nullable String startedAt,
            List<StepExecution> steps) {
        return execution(
                observationId,
                groupId,
                artifactId,
                instanceId,
                beanName,
                jobName,
                createdAt,
                status,
                startedAt,
                null,
                steps);
    }

    private static SpringBatchExecutionResult execution(
            String observationId,
            String groupId,
            String artifactId,
            String instanceId,
            String beanName,
            String jobName,
            String createdAt,
            String status,
            @Nullable String startedAt,
            @Nullable Long durationMillis,
            List<StepExecution> steps) {
        return new SpringBatchExecutionResult(
                observationId,
                groupId,
                artifactId,
                instanceId,
                "instance-name",
                beanName,
                jobName,
                1L,
                1L,
                status,
                status,
                "",
                createdAt,
                startedAt,
                durationMillis,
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
                "2026-09-27T10:01:01",
                "2026-09-27T10:01:02",
                7L,
                7L,
                0L,
                0L,
                0L,
                0L,
                1L,
                0L);
    }
}
