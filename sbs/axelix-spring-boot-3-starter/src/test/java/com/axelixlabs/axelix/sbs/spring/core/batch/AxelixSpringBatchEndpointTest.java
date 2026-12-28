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

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;

import com.axelixlabs.axelix.common.contract.batch.BatchJob;
import com.axelixlabs.axelix.common.contract.batch.BatchJobType;
import com.axelixlabs.axelix.common.contract.batch.BatchStep;
import com.axelixlabs.axelix.common.contract.batch.BatchStepType;
import com.axelixlabs.axelix.common.contract.batch.InstanceSpringBatchJobs;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobExecuteRequest;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobParameter;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobParameterType;
import com.axelixlabs.axelix.common.domain.http.HttpMethod;
import com.axelixlabs.axelix.sbs.spring.core.utils.TestRestTemplateBuilder;
import com.axelixlabs.axelix.sbs.spring.core.utils.auth.ProtectedEndpointTests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Integration tests for {@link AxelixSpringBatchEndpoint}.
 *
 * @author Nikita Kirillov
 */
class AxelixSpringBatchEndpointTest extends AbstractSpringBatchSharedContextTest {

    private static final String ENDPOINT = "/actuator/axelix-spring-batch";
    private static final String EXECUTE_PATH = ENDPOINT + "/execute";

    @Nested
    class GetJobs {

        @ParameterizedTest
        @EnumSource(names = {"STARTED", "STOPPING"})
        void shouldReturnConfiguredAndRunningStepsDuringExecution(BatchStatus expectedStatus) throws Exception {
            // given.
            JobExecution execution = jobRepository.createJobExecution(
                    importJob.getName(),
                    new JobParametersBuilder()
                            .addString("status", expectedStatus.name())
                            .toJobParameters());
            AtomicReference<ResponseEntity<InstanceSpringBatchJobs>> response = new AtomicReference<>();
            when(observingTasklet.execute(any(), any())).thenAnswer(invocation -> {
                execution.createStepExecution("partition:queued").setId(100L);
                if (expectedStatus == BatchStatus.STOPPING) {
                    execution.setStatus(BatchStatus.STOPPING);
                }
                response.set(restTemplate.asMaster().getForEntity(ENDPOINT, InstanceSpringBatchJobs.class));
                return RepeatStatus.FINISHED;
            });

            // when.
            importJob.execute(execution);

            // then.
            assertThat(response.get().getStatusCode()).isEqualTo(HttpStatus.OK);
            InstanceSpringBatchJobs feed = response.get().getBody();
            assertThat(feed.getJobs()).singleElement().satisfies(job -> {
                assertThat(job)
                        .extracting(
                                BatchJob::getBeanName,
                                BatchJob::getName,
                                BatchJob::getType,
                                BatchJob::getListenerAttached)
                        .containsExactly("importJob", "dailyImport", BatchJobType.SIMPLE, true);
                assertThat(job.getSteps())
                        .extracting(
                                BatchStep::getName,
                                BatchStep::getType,
                                BatchStep::getAllowStartIfComplete,
                                BatchStep::getStartLimit)
                        .containsExactly(
                                tuple("load", BatchStepType.CHUNK, true, "3"),
                                tuple("observe", BatchStepType.TASKLET, false, "unlimited"));
            });
            assertThat(feed.getExecutions()).singleElement().satisfies(active -> {
                assertThat(active.getBeanName()).isEqualTo("importJob");
                assertThat(active.getStatus()).isEqualTo(expectedStatus.name());
                assertThat(active.getStartedAt()).isNotBlank();
                assertThat(active.getRunningStepNames()).containsExactly("observe");
            });
            InstanceSpringBatchJobs afterCompletion =
                    restTemplate.asMaster().getForObject(ENDPOINT, InstanceSpringBatchJobs.class);
            assertThat(afterCompletion.getExecutions()).isEmpty();
        }

        @ProtectedEndpointTests(method = HttpMethod.GET, path = ENDPOINT)
        void negativeAuthTests() {}
    }

    @Nested
    class ExecuteJob {

        @Test
        void shouldAcceptLaunchWithTypedParameters() throws Exception {
            // given.
            String runId = UUID.randomUUID().toString();
            JobParameters identifyingParameters =
                    new JobParametersBuilder().addString("runId", runId).toJobParameters();
            when(observingTasklet.execute(any(), any())).thenReturn(RepeatStatus.FINISHED);
            SpringBatchJobExecuteRequest request = new SpringBatchJobExecuteRequest()
                    .beanName("importJob")
                    .parameters(List.of(
                            new SpringBatchJobParameter().name("runId").value(runId),
                            new SpringBatchJobParameter()
                                    .name("cutoff")
                                    .value("2026-12-27")
                                    .type(SpringBatchJobParameterType.LOCAL_DATE)
                                    .identifying(false)));

            // when.
            ResponseEntity<String> response =
                    restTemplate.asMaster().postForEntity(EXECUTE_PATH, request, String.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(response.getBody()).isNull();
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                JobExecution execution = jobRepository.getLastJobExecution(importJob.getName(), identifyingParameters);
                assertThat(execution).isNotNull();
                assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
                assertThat(execution.getJobParameters().getLocalDate("cutoff")).isEqualTo(LocalDate.of(2026, 12, 27));
            });
        }

        @Test
        void shouldRejectInvalidDateParameter() {
            // given.
            SpringBatchJobExecuteRequest request = new SpringBatchJobExecuteRequest()
                    .beanName("importJob")
                    .parameters(List.of(new SpringBatchJobParameter()
                            .name("cutoff")
                            .value("2026-12-27")
                            .type(SpringBatchJobParameterType.DATE)));

            // when.
            ResponseEntity<Void> response = restTemplate.asMaster().postForEntity(EXECUTE_PATH, request, Void.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        void shouldRejectUnknownJobBean() {
            // given.
            SpringBatchJobExecuteRequest request = new SpringBatchJobExecuteRequest().beanName("missingJob");

            // when.
            ResponseEntity<Void> response = restTemplate.asMaster().postForEntity(EXECUTE_PATH, request, Void.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @ProtectedEndpointTests(method = HttpMethod.POST, path = EXECUTE_PATH)
        void negativeAuthTests() {}
    }

    @Nested
    @Import(SingletonJobLaunch.SingletonJobConfiguration.class)
    class SingletonJobLaunch {

        @Autowired
        private TestRestTemplateBuilder singletonJobRestTemplate;

        @Autowired
        private JobRepository repository;

        @Autowired
        private ConfigurableListableBeanFactory beanFactory;

        static Stream<Arguments> singletonJobs() {
            return Stream.of(
                    Arguments.of("factoryJob", "factoryBatchJob", true),
                    Arguments.of("lazyJob", "lazyBatchJob", false));
        }

        @ParameterizedTest
        @MethodSource("singletonJobs")
        void shouldLaunchSingletonJob(String beanName, String jobName, boolean initializedBeforeLaunch) {
            // given.
            assertThat(beanFactory.containsSingleton(beanName)).isEqualTo(initializedBeforeLaunch);
            String runId = UUID.randomUUID().toString();
            JobParameters parameters =
                    new JobParametersBuilder().addString("runId", runId).toJobParameters();
            SpringBatchJobExecuteRequest request = new SpringBatchJobExecuteRequest()
                    .beanName(beanName)
                    .parameters(
                            List.of(new SpringBatchJobParameter().name("runId").value(runId)));

            // when.
            ResponseEntity<Void> response =
                    singletonJobRestTemplate.asMaster().postForEntity(EXECUTE_PATH, request, Void.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            JobExecution execution = await().atMost(Duration.ofSeconds(5))
                    .until(
                            () -> repository.getLastJobExecution(jobName, parameters),
                            current -> current != null && current.getStatus() == BatchStatus.COMPLETED);
            execution.getStepExecutions().forEach(repository::deleteStepExecution);
            repository.deleteJobInstance(execution.getJobInstance());
        }

        @TestConfiguration
        static class SingletonJobConfiguration {

            @Bean
            FactoryBean<Job> factoryJob(JobRepository repository, PlatformTransactionManager transactionManager) {
                Job job = buildJob("factoryBatchJob", repository, transactionManager);
                return new FactoryBean<>() {
                    @Override
                    public Job getObject() {
                        return job;
                    }

                    @Override
                    public Class<?> getObjectType() {
                        return Job.class;
                    }
                };
            }

            @Bean
            @Lazy
            Job lazyJob(JobRepository repository, PlatformTransactionManager transactionManager) {
                return buildJob("lazyBatchJob", repository, transactionManager);
            }

            private static Job buildJob(
                    String name, JobRepository repository, PlatformTransactionManager transactionManager) {
                Step step = new StepBuilder("load", repository)
                        .tasklet((contribution, context) -> RepeatStatus.FINISHED, transactionManager)
                        .build();
                return new JobBuilder(name, repository).start(step).build();
            }
        }
    }
}
