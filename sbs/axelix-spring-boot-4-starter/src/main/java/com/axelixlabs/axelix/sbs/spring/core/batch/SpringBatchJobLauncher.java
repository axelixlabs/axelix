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

import java.util.concurrent.CompletableFuture;

import org.jspecify.annotations.Nullable;

import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.batch.core.launch.support.TaskExecutorJobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Launches local job beans asynchronously using their own Batch repository.
 *
 * @author Nikita Kirillov
 */
public final class SpringBatchJobLauncher implements DisposableBean {

    private final ThreadLocal<@Nullable JobExecution> manualExecution = new ThreadLocal<>();
    private final ThreadPoolTaskExecutor executor;

    public SpringBatchJobLauncher() {
        // Run jobs without a queue so shutdown cannot discard a queued job that Batch already recorded.
        // When all workers are busy, reject the launch before Batch writes to the repository.
        // This lets users retry with the same parameters even for jobs that cannot be restarted.
        this.executor = new ThreadPoolTaskExecutor();
        this.executor.setCorePoolSize(4);
        this.executor.setMaxPoolSize(4);
        this.executor.setQueueCapacity(0);
        this.executor.setThreadNamePrefix("axelix-batch-launch-");
        this.executor.initialize();
    }

    /**
     * Submits the job for asynchronous execution.
     *
     * @throws InvalidSpringBatchJobParametersException if the job rejects the parameters
     * @throws SpringBatchJobLaunchConflictException if the job instance is already running, has completed, or cannot be restarted
     * @throws SpringBatchLaunchRejectedException if a worker cannot be reserved before creating the execution
     */
    public void launch(Job job, JobRepository repository, JobParameters parameters)
            throws InvalidSpringBatchJobParametersException, SpringBatchJobLaunchConflictException,
                    SpringBatchLaunchRejectedException {
        CompletableFuture<Runnable> launchTask = new CompletableFuture<>();
        try {
            executor.execute(() -> launchTask.join().run());
        } catch (TaskRejectedException e) {
            throw new SpringBatchLaunchRejectedException("The Spring Batch executor rejected the launch", e);
        }

        try {
            TaskExecutorJobOperator jobOperator = createOperator(repository, launchTask::complete);
            jobOperator.start(job, parameters);
        } catch (InvalidJobParametersException e) {
            throw new InvalidSpringBatchJobParametersException("The job rejected the parameters", e);
        } catch (JobExecutionAlreadyRunningException | JobInstanceAlreadyCompleteException | JobRestartException e) {
            throw new SpringBatchJobLaunchConflictException("The job cannot run with these parameters", e);
        } finally {
            // Release the reserved worker if Batch could not produce a task.
            launchTask.complete(() -> {});
        }
    }

    boolean isManualExecution(JobExecution execution) {
        return manualExecution.get() == execution;
    }

    @Override
    public void destroy() {
        executor.destroy();
    }

    private TaskExecutorJobOperator createOperator(JobRepository repository, TaskExecutor reservedWorker) {
        TaskExecutorJobOperator operator = new TaskExecutorJobOperator() {
            @Override
            protected void launchJobExecution(Job job, JobExecution execution) {
                reservedWorker.execute(() -> {
                    manualExecution.set(execution);
                    try {
                        super.launchJobExecution(job, execution);
                    } finally {
                        manualExecution.remove();
                    }
                });
            }
        };
        operator.setJobRepository(repository);
        operator.setJobRegistry(new MapJobRegistry());
        try {
            operator.afterPropertiesSet();
        } catch (Exception e) {
            throw new IllegalStateException("Could not initialize the Spring Batch job operator", e);
        }
        return operator;
    }
}
