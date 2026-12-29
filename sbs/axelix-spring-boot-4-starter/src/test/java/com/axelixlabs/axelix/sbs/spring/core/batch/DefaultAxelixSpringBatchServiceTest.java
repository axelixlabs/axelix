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
package com.axelixlabs.axelix.sbs.spring.core.batch;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.step.StepExecution;

import com.axelixlabs.axelix.common.contract.batch.BatchJob;
import com.axelixlabs.axelix.common.contract.batch.BatchJobCurrentExecution;
import com.axelixlabs.axelix.common.contract.batch.BatchJobType;
import com.axelixlabs.axelix.common.contract.batch.InstanceSpringBatchJobs;
import com.axelixlabs.axelix.common.contract.metadata.BatchJobExecutionType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

/**
 * Unit tests for {@link DefaultAxelixSpringBatchService}.
 *
 * @author Nikita Kirillov
 */
class DefaultAxelixSpringBatchServiceTest {

    private static final String BEAN_NAME = "importJob";
    private static final String JOB_NAME = "dailyImport";
    private static final LocalDateTime STARTED_AT = LocalDateTime.of(2026, 12, 23, 12, 30);

    private final SpringBatchExecutionHistory history = new SpringBatchExecutionHistory();
    private final AxelixSpringBatchService<JobExecution> service =
            new DefaultAxelixSpringBatchService(history, mock(), mock());

    @Nested
    class JobDefinitions {

        @Test
        void shouldReturnEmptyFeedWhenNoJobsAreRegistered() {
            // when.
            InstanceSpringBatchJobs feed = service.getBatchJobs();

            // then.
            assertThat(feed.getJobs()).isEmpty();
            assertThat(feed.getExecutions()).isEmpty();
        }

        @Test
        void shouldRefreshDefinitionWithoutLosingActiveExecutions() {
            // given.
            service.register(definition());
            service.started(BEAN_NAME, execution(1L, 10L));
            BatchJob refreshed = definition().restartable(false);

            // when.
            service.register(refreshed);

            // then.
            InstanceSpringBatchJobs feed = service.getBatchJobs();
            assertThat(feed.getJobs()).containsExactly(refreshed);
            assertThat(feed.getExecutions())
                    .extracting(BatchJobCurrentExecution::getExecutionId)
                    .containsExactly(1L);
        }
    }

    @Nested
    class ActiveExecutions {

        @Test
        void shouldReportTheCapturedStatusWhenTheExecutionCompletesDuringFeedAssembly() {
            // given.
            service.register(definition());
            JobExecution execution = spy(execution(1L, 10L));
            doAnswer(invocation -> {
                        execution.setStatus(BatchStatus.COMPLETED);
                        return STARTED_AT;
                    })
                    .when(execution)
                    .getStartTime();
            service.started(BEAN_NAME, execution);

            // when.
            InstanceSpringBatchJobs feed = service.getBatchJobs();

            // then.
            assertThat(feed.getExecutions())
                    .extracting(BatchJobCurrentExecution::getStatus)
                    .containsExactly("STARTED");
        }

        @Test
        void shouldDescribeActiveExecutionWithOnlyRunningStepsThatHaveStarted() {
            // given.
            service.register(definition());
            JobExecution execution = execution(1L, 10L);
            addStep(execution, "load", BatchStatus.STARTED, STARTED_AT);
            addStep(execution, "flush", BatchStatus.STOPPING, STARTED_AT);
            StepExecution queued = new StepExecution("queued", execution);
            execution.addStepExecution(queued);
            addStep(execution, "validate", BatchStatus.COMPLETED, STARTED_AT);
            service.started(BEAN_NAME, execution);

            // when.
            InstanceSpringBatchJobs feed = service.getBatchJobs();

            // then.
            assertThat(feed.getExecutions())
                    .containsExactly(new BatchJobCurrentExecution()
                            .beanName(BEAN_NAME)
                            .jobName(JOB_NAME)
                            .executionId(1L)
                            .jobInstanceId(10L)
                            .status("STARTED")
                            .startedAt(STARTED_AT.toString())
                            .runningStepNames(List.of("load", "flush")));
        }

        @Test
        void shouldFinishOnlyTheExecutionThatMatchesByIdentity() {
            // given.
            service.register(definition());
            JobExecution first = execution(1L, 10L);
            JobExecution second = execution(1L, 20L);
            service.started(BEAN_NAME, first);
            service.started(BEAN_NAME, second);

            // when.
            service.finished(BEAN_NAME, first);

            // then.
            assertThat(service.getBatchJobs().getExecutions())
                    .extracting(BatchJobCurrentExecution::getJobInstanceId)
                    .containsExactly(20L);
            assertThat(history.getExecutions()).hasSize(1);
        }

        @Test
        void shouldRecordTrackedExecutionWithFixedWidthUtcStartTime() {
            // given.
            service.register(definition());
            JobExecution execution = execution(1L, 10L);
            service.started(BEAN_NAME, execution);

            // when.
            service.finished(BEAN_NAME, execution);

            // then.
            assertThat(history.getExecutions()).singleElement().satisfies(saved -> {
                assertThat(saved.getType()).isEqualTo(BatchJobExecutionType.EXTERNAL);
                assertThat(saved.getStartedAt()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{9}Z");
                assertThat(saved.getDurationMillis()).isNotNull();
            });
        }

        @Test
        void shouldRecordExecutionWhenNoTimingWasTracked() {
            // given.
            service.register(definition());

            // when.
            service.finished(BEAN_NAME, execution(1L, 10L));

            // then.
            assertThat(history.getExecutions()).singleElement().satisfies(saved -> {
                assertThat(saved.getType()).isEqualTo(BatchJobExecutionType.EXTERNAL);
                assertThat(saved.getStartedAt()).isEqualTo(STARTED_AT.toString());
                assertThat(saved.getDurationMillis()).isNull();
            });
        }

        @Test
        void shouldIncludeStoppingExecutionWithEndTimeAndOmitCompletedExecution() {
            // given.
            service.register(definition());
            JobExecution stopping = execution(1L, 10L);
            stopping.setStatus(BatchStatus.STOPPING);
            stopping.setEndTime(STARTED_AT.plusMinutes(1));
            JobExecution completed = execution(2L, 20L);
            completed.setStatus(BatchStatus.COMPLETED);
            completed.setEndTime(STARTED_AT.plusMinutes(1));
            service.started(BEAN_NAME, stopping);
            service.started(BEAN_NAME, completed);

            // when.
            InstanceSpringBatchJobs feed = service.getBatchJobs();

            // then.
            assertThat(feed.getExecutions())
                    .extracting(BatchJobCurrentExecution::getExecutionId)
                    .containsExactly(1L);
        }
    }

    private static BatchJob definition() {
        return new BatchJob()
                .beanName(BEAN_NAME)
                .name(JOB_NAME)
                .type(BatchJobType.SIMPLE)
                .restartable(true)
                .listenerAttached(true)
                .steps(List.of());
    }

    private static JobExecution execution(long executionId, long instanceId) {
        JobExecution execution =
                new JobExecution(executionId, new JobInstance(instanceId, JOB_NAME), new JobParameters());
        execution.setStatus(BatchStatus.STARTED);
        execution.setStartTime(STARTED_AT);
        return execution;
    }

    private static void addStep(JobExecution jobExecution, String name, BatchStatus status, LocalDateTime startedAt) {
        StepExecution step = new StepExecution(name, jobExecution);
        step.setStatus(status);
        step.setStartTime(startedAt);
        jobExecution.addStepExecution(step);
    }
}
