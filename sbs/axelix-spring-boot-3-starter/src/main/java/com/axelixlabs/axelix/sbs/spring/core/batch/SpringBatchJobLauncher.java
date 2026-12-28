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

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobInstance;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersIncrementer;
import org.springframework.batch.core.JobParametersInvalidException;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.JobRestartException;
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

    private static final int INSTANCE_PAGE_SIZE = 20;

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
     * Submits the job to the executor and returns the execution created by Batch.
     *
     * @throws InvalidSpringBatchJobParametersException if the job rejects the parameters
     * @throws SpringBatchJobLaunchConflictException if the job instance is already running, has completed, or cannot be restarted
     * @throws SpringBatchLaunchRejectedException if a worker cannot be reserved before creating the execution
     */
    public JobExecution launch(Job job, JobRepository repository, JobParameters parameters)
            throws InvalidSpringBatchJobParametersException, SpringBatchJobLaunchConflictException,
                    SpringBatchLaunchRejectedException {
        CompletableFuture<Runnable> launchTask = new CompletableFuture<>();
        try {
            executor.execute(() -> launchTask.join().run());
        } catch (TaskRejectedException e) {
            throw new SpringBatchLaunchRejectedException("The Spring Batch executor rejected the launch", e);
        }

        try {
            JobParametersIncrementer incrementer = job.getJobParametersIncrementer();
            JobParameters launchParameters = incrementer == null
                    ? parameters
                    : incrementer.getNext(findLastParameters(job.getName(), repository));
            return createLauncher(repository, launchTask::complete).run(job, launchParameters);
        } catch (JobParametersInvalidException e) {
            throw new InvalidSpringBatchJobParametersException("The job rejected the parameters", e);
        } catch (JobExecutionAlreadyRunningException | JobInstanceAlreadyCompleteException | JobRestartException e) {
            throw new SpringBatchJobLaunchConflictException("The job cannot run with these parameters", e);
        } finally {
            // Release the reserved worker if Batch could not produce a task.
            launchTask.complete(() -> {});
        }
    }

    @Override
    public void destroy() {
        executor.destroy();
    }

    private static JobParameters findLastParameters(String jobName, JobRepository repository) {
        // Batch 5.0 looks up instances by a name pattern, so verify the exact name.
        int offset = 0;
        List<JobInstance> instances;
        do {
            instances = repository.findJobInstancesByName(jobName, offset, INSTANCE_PAGE_SIZE);
            for (JobInstance instance : instances) {
                if (jobName.equals(instance.getJobName())) {
                    return repository.findJobExecutions(instance).stream()
                            .findFirst()
                            .map(JobExecution::getJobParameters)
                            .orElseGet(JobParameters::new);
                }
            }
            offset += INSTANCE_PAGE_SIZE;
        } while (instances.size() == INSTANCE_PAGE_SIZE);
        return new JobParameters();
    }

    private TaskExecutorJobLauncher createLauncher(JobRepository repository, TaskExecutor taskExecutor) {
        TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();
        launcher.setJobRepository(repository);
        launcher.setTaskExecutor(taskExecutor);
        try {
            launcher.afterPropertiesSet();
        } catch (Exception e) {
            throw new IllegalStateException("Could not initialize the Spring Batch job launcher", e);
        }
        return launcher;
    }
}
