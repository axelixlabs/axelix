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

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.job.AbstractJob;
import org.springframework.batch.core.launch.NoSuchJobException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.util.ReflectionUtils;

import com.axelixlabs.axelix.common.contract.batch.BatchJob;
import com.axelixlabs.axelix.common.contract.batch.BatchJobCurrentExecution;
import com.axelixlabs.axelix.common.contract.batch.InstanceSpringBatchJobs;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobExecuteRequest;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobParameter;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobParameterType;

/**
 * Default implementation of {@link AxelixSpringBatchService}.
 *
 * @author Nikita Kirillov
 */
public final class DefaultAxelixSpringBatchService implements AxelixSpringBatchService<JobExecution> {

    private static final Logger log = LoggerFactory.getLogger(DefaultAxelixSpringBatchService.class);

    private static final @Nullable Method GET_JOB_REPOSITORY =
            ReflectionUtils.findMethod(AbstractJob.class, "getJobRepository");

    private final Map<String, TrackedJob> jobs;
    private final SpringBatchExecutionHistory history;
    private final ConfigurableListableBeanFactory beanFactory;
    private final SpringBatchJobLauncher jobLauncher;

    public DefaultAxelixSpringBatchService(
            SpringBatchExecutionHistory batchExecutionHistory,
            ConfigurableListableBeanFactory beanFactory,
            SpringBatchJobLauncher jobLauncher) {
        this.jobs = new ConcurrentHashMap<>();
        this.history = batchExecutionHistory;
        this.beanFactory = beanFactory;
        this.jobLauncher = jobLauncher;
    }

    public void executeJob(SpringBatchJobExecuteRequest request) throws NoSuchJobException {
        Job job = findJob(request.getBeanName());
        JobRepository repository = findRepository(job);
        if (repository == null) {
            throw new UnsupportedSpringBatchJobRepositoryException("The job does not have a supported repository");
        }
        jobLauncher.launch(job, repository, toJobParameters(request.getParameters()));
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

    private Job findJob(@Nullable String beanName) throws NoSuchJobException {
        if (beanName == null || beanName.isBlank()) {
            throw new InvalidSpringBatchJobParametersException("Job bean name is required");
        }
        Object singleton = beanFactory.getSingleton(beanName);
        if (singleton instanceof FactoryBean<?>
                && beanFactory.isSingleton(beanName)
                && beanFactory.isTypeMatch(beanName, Job.class)) {
            singleton = beanFactory.getBean(beanName);
        }
        if (singleton instanceof Job) {
            return (Job) singleton;
        }
        throw new NoSuchJobException("Job bean not found");
    }

    private static @Nullable JobRepository findRepository(Job job) {
        Job target = AxelixSpringBatchJobBeanPostProcessor.findJobDelegate(job);
        if (target instanceof AbstractJob && GET_JOB_REPOSITORY != null) {
            ReflectionUtils.makeAccessible(GET_JOB_REPOSITORY);
            return (JobRepository) ReflectionUtils.invokeMethod(GET_JOB_REPOSITORY, target);
        }
        return null;
    }

    private static JobParameters toJobParameters(@Nullable List<SpringBatchJobParameter> parameters) {
        JobParametersBuilder builder = new JobParametersBuilder();
        if (parameters == null) {
            return builder.toJobParameters();
        }

        Set<String> names = new HashSet<>();
        for (SpringBatchJobParameter parameter : parameters) {
            if (parameter == null) {
                throw new InvalidSpringBatchJobParametersException("Parameter entries are required");
            }
            String name = requireUniqueParameterName(parameter.getName(), names);
            String value = parameter.getValue();
            if (value == null) {
                throw new InvalidSpringBatchJobParametersException("Parameter values are required");
            }
            SpringBatchJobParameterType type =
                    Objects.requireNonNullElse(parameter.getType(), SpringBatchJobParameterType.STRING);
            boolean identifying = !Boolean.FALSE.equals(parameter.getIdentifying());
            try {
                addTypedParameter(builder, name, value, type, identifying);
            } catch (IllegalArgumentException | DateTimeParseException e) {
                throw new InvalidSpringBatchJobParametersException("Parameter value does not match its type", e);
            }
        }
        return builder.toJobParameters();
    }

    private static String requireUniqueParameterName(@Nullable String name, Set<String> names) {
        if (name == null || name.isBlank() || !names.add(name)) {
            throw new InvalidSpringBatchJobParametersException("Parameter names must be nonempty and unique");
        }
        return name;
    }

    private static void addTypedParameter(
            JobParametersBuilder builder,
            String name,
            String value,
            SpringBatchJobParameterType type,
            boolean identifying) {
        switch (type) {
            case STRING:
                builder.addString(name, value, identifying);
                break;
            case LONG:
                builder.addLong(name, Long.valueOf(value), identifying);
                break;
            case DOUBLE:
                builder.addDouble(name, Double.valueOf(value), identifying);
                break;
            case DATE:
                builder.addDate(name, Date.from(Instant.parse(value)), identifying);
                break;
            default:
                throw new InvalidSpringBatchJobParametersException("Parameter type is not supported by Spring Batch 4");
        }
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
