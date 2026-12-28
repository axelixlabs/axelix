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

import org.junit.jupiter.api.Test;

import org.springframework.batch.core.configuration.annotation.JobScope;
import org.springframework.batch.core.configuration.support.ScopeConfiguration;
import org.springframework.batch.core.job.SimpleJob;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.ResourcelessJobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.tasklet.TaskletStep;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.batch.infrastructure.support.transaction.ResourcelessTransactionManager;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link AxelixSpringBatchJobBeanPostProcessor}.
 *
 * @author Nikita Kirillov
 */
class AxelixSpringBatchJobBeanPostProcessorTest {

    @Test
    void shouldRegisterJobWhenStepRequiresAnActiveJobScope() {
        // given.
        DefaultAxelixSpringBatchService service =
                new DefaultAxelixSpringBatchService(new SpringBatchExecutionHistory(), mock(), mock());
        ApplicationContextRunner contextRunner = new ApplicationContextRunner()
                .withUserConfiguration(ScopeConfiguration.class, ScopedStepConfiguration.class)
                .withBean(
                        AxelixSpringBatchJobBeanPostProcessor.class,
                        () -> new AxelixSpringBatchJobBeanPostProcessor(service));

        // when.
        contextRunner.run(context -> {
            // then.
            assertThat(context).hasSingleBean(SimpleJob.class);
            assertThat(service.getBatchJobs().getJobs()).singleElement().satisfies(job -> {
                assertThat(job.getName()).isEqualTo("scopedJob");
                assertThat(job.getListenerAttached()).isTrue();
                assertThat(job.getSteps()).isNull();
            });
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class ScopedStepConfiguration {

        @Bean
        JobRepository jobRepository() {
            return new ResourcelessJobRepository();
        }

        @Bean
        @JobScope
        TaskletStep jobScopedStep(JobRepository jobRepository) {
            return new StepBuilder("scopedStep", jobRepository)
                    .tasklet((contribution, context) -> RepeatStatus.FINISHED, new ResourcelessTransactionManager())
                    .build();
        }

        @Bean
        SimpleJob scopedJob(JobRepository jobRepository, Step jobScopedStep) {
            SimpleJob job = new SimpleJob("scopedJob");
            job.setJobRepository(jobRepository);
            job.addStep(jobScopedStep);
            return job;
        }
    }
}
