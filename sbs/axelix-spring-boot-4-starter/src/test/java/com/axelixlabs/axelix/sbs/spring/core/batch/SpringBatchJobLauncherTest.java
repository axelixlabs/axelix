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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link SpringBatchJobLauncher}.
 *
 * @author Nikita Kirillov
 */
class SpringBatchJobLauncherTest {

    @Test
    void shouldOnlyMarkTheLaunchedExecutionAsManualOnTheWorkerThread() throws Exception {
        // given.
        SpringBatchJobLauncher launcher = new SpringBatchJobLauncher();
        Job job = mock(Job.class, CALLS_REAL_METHODS);
        when(job.getName()).thenReturn("testJob");
        JobParameters parameters = new JobParameters();
        JobInstance instance = new JobInstance(1L, "testJob");
        JobExecution manual = new JobExecution(1L, instance, parameters);
        JobExecution nested = new JobExecution(1L, new JobInstance(2L, "nestedJob"), parameters);
        JobRepository repository = mock(JobRepository.class);
        when(repository.createJobInstance("testJob", parameters)).thenReturn(instance);
        when(repository.createJobExecution(any(JobInstance.class), any(JobParameters.class), any()))
                .thenReturn(manual);
        CompletableFuture<List<JobExecution>> manualExecutions = new CompletableFuture<>();
        doAnswer(invocation -> {
                    manualExecutions.complete(List.of(manual, nested).stream()
                            .filter(launcher::isManualExecution)
                            .toList());
                    return null;
                })
                .when(job)
                .execute(manual);

        try {
            // when.
            launcher.launch(job, repository, parameters);

            // then.
            assertThat(manualExecutions.get(5, TimeUnit.SECONDS))
                    .singleElement()
                    .isSameAs(manual);
            assertThat(manual.getExecutionContext().isEmpty()).isTrue();
        } finally {
            launcher.destroy();
        }
    }

    /**
     * @see SpringBatchJobLauncher#SpringBatchJobLauncher()
     */
    @Test
    void shouldRejectLaunchBeforeAccessingRepositoryWhenAllWorkersAreBusy() throws Exception {
        // given.
        SpringBatchJobLauncher launcher = new SpringBatchJobLauncher();
        CountDownLatch workersStarted = new CountDownLatch(4);
        CountDownLatch releaseWorkers = new CountDownLatch(1);
        Job job = mock(Job.class, CALLS_REAL_METHODS);
        when(job.getName()).thenReturn("testJob");
        when(job.isRestartable()).thenReturn(false);
        doAnswer(invocation -> {
                    workersStarted.countDown();
                    releaseWorkers.await(10, TimeUnit.SECONDS);
                    return null;
                })
                .when(job)
                .execute(any(JobExecution.class));

        AtomicLong ids = new AtomicLong();
        JobRepository repository = mock(JobRepository.class);
        when(repository.createJobInstance(anyString(), any(JobParameters.class)))
                .thenAnswer(
                        invocation -> new JobInstance(ids.incrementAndGet(), invocation.getArgument(0, String.class)));
        when(repository.createJobExecution(any(JobInstance.class), any(JobParameters.class), any()))
                .thenAnswer(invocation ->
                        new JobExecution(ids.incrementAndGet(), invocation.getArgument(0), invocation.getArgument(1)));

        try {
            for (long runId = 1; runId <= 4; runId++) {
                launcher.launch(
                        job,
                        repository,
                        new JobParametersBuilder().addLong("runId", runId).toJobParameters());
            }
            assertThat(workersStarted.await(5, TimeUnit.SECONDS)).isTrue();
            clearInvocations(repository);
            JobParameters parameters =
                    new JobParametersBuilder().addLong("runId", 5L).toJobParameters();

            // when / then.
            assertThatThrownBy(() -> launcher.launch(job, repository, parameters))
                    .isInstanceOf(SpringBatchLaunchRejectedException.class);
            verifyNoInteractions(repository);
        } finally {
            releaseWorkers.countDown();
            launcher.destroy();
        }
    }
}
