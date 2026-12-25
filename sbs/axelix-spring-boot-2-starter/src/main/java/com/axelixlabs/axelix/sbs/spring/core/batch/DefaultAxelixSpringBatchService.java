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

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.StepExecution;

import com.axelixlabs.axelix.common.contract.batch.BatchJob;
import com.axelixlabs.axelix.common.contract.batch.BatchJobCurrentExecution;
import com.axelixlabs.axelix.common.contract.batch.InstanceSpringBatchJobs;

/**
 * Default implementation of {@link AxelixSpringBatchService}.
 *
 * @author Nikita Kirillov
 */
public final class DefaultAxelixSpringBatchService implements AxelixSpringBatchService<JobExecution> {

    private static final Logger log = LoggerFactory.getLogger(DefaultAxelixSpringBatchService.class);

    private final Map<String, TrackedJob> jobs;
    private final SpringBatchExecutionHistory history;

    public DefaultAxelixSpringBatchService(SpringBatchExecutionHistory batchExecutionHistory) {
        this.jobs = new ConcurrentHashMap<>();
        this.history = batchExecutionHistory;
    }

    @Override
    public void register(BatchJob definition) {
        jobs.compute(
                definition.getBeanName(),
                (beanName, previous) -> new TrackedJob(
                        definition, previous == null ? ConcurrentHashMap.newKeySet() : previous.runningExecutions));
    }

    @Override
    public void started(String beanName, JobExecution execution) {
        TrackedJob job = jobs.get(beanName);
        if (job != null) {
            job.runningExecutions.add(new RunningExecution(Instant.now(), System.nanoTime(), execution));
        }
    }

    @Override
    public void finished(String beanName, JobExecution execution) {
        TrackedJob job = jobs.get(beanName);
        if (job != null) {
            RunningExecution running = job.runningExecutions.stream()
                    .filter(candidate -> candidate.execution == execution)
                    .findFirst()
                    .orElse(null);
            if (running != null && job.runningExecutions.remove(running)) {
                long durationMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - running.startedAtNanos);
                history.record(SpringBatchExecutionMapper.toJobExecution(
                        beanName, execution, running.startedAt, durationMillis));
                return;
            }
        }

        log.warn("No start time was captured for Spring Batch job execution {}", execution.getId());
        history.record(SpringBatchExecutionMapper.toJobExecution(beanName, execution, null, null));
    }

    @Override
    public InstanceSpringBatchJobs getBatchJobs() {
        List<TrackedJob> trackedJobs = jobs.values().stream()
                .sorted(Comparator.comparing(job -> job.definition.getBeanName()))
                .collect(Collectors.toUnmodifiableList());

        return new InstanceSpringBatchJobs()
                .jobs(trackedJobs.stream().map(job -> job.definition).collect(Collectors.toUnmodifiableList()))
                .executions(trackedJobs.stream()
                        .flatMap(DefaultAxelixSpringBatchService::describeRunningExecutions)
                        .collect(Collectors.toUnmodifiableList()));
    }

    private static Stream<BatchJobCurrentExecution> describeRunningExecutions(TrackedJob job) {
        Set<RunningExecution> runningExecutions = job.runningExecutions;
        String beanName = job.definition.getBeanName();
        return runningExecutions.stream()
                .map(running -> running.execution)
                .flatMap(execution -> {
                    BatchStatus status = execution.getStatus();
                    return status.isRunning() || status == BatchStatus.STOPPING
                            ? Stream.of(describeExecution(beanName, execution, status))
                            : Stream.empty();
                })
                .sorted(Comparator.comparing(BatchJobCurrentExecution::getExecutionId));
    }

    private static BatchJobCurrentExecution describeExecution(
            String beanName, JobExecution execution, BatchStatus status) {
        return new BatchJobCurrentExecution()
                .beanName(beanName)
                .jobName(execution.getJobInstance().getJobName())
                .executionId(execution.getId())
                .jobInstanceId(execution.getJobInstance().getId())
                .status(status.name())
                .startedAt(SpringBatchExecutionMapper.format(execution.getStartTime()))
                .runningStepNames(execution.getStepExecutions().stream()
                        .filter(step -> {
                            BatchStatus stepStatus = step.getStatus();
                            return stepStatus == BatchStatus.STARTED || stepStatus == BatchStatus.STOPPING;
                        })
                        .map(StepExecution::getStepName)
                        .collect(Collectors.toUnmodifiableList()));
    }

    private static final class TrackedJob {

        private final BatchJob definition;
        private final Set<RunningExecution> runningExecutions;

        private TrackedJob(BatchJob definition, Set<RunningExecution> runningExecutions) {
            this.definition = definition;
            this.runningExecutions = runningExecutions;
        }
    }

    // Execution IDs can be reused by Spring Batch repositories.
    private static final class RunningExecution {

        private final Instant startedAt;
        private final long startedAtNanos;
        private final JobExecution execution;

        private RunningExecution(Instant startedAt, long startedAtNanos, JobExecution execution) {
            this.startedAt = startedAt;
            this.startedAtNanos = startedAtNanos;
            this.execution = execution;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof RunningExecution && execution == ((RunningExecution) other).execution;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(execution);
        }
    }
}
