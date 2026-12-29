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
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import net.javacrumbs.jsonunit.assertj.JsonAssertions;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.SimpleJob;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.JdbcJobRepositoryFactoryBean;
import org.springframework.batch.core.repository.support.ResourcelessJobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.jdbc.support.JdbcTransactionManager;

import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobExecuteRequest;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobParameter;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobParameterType;
import com.axelixlabs.axelix.common.contract.metadata.BatchJobExecutionType;
import com.axelixlabs.axelix.common.domain.http.HttpMethod;
import com.axelixlabs.axelix.sbs.spring.core.auth.JwtAuthTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.batch.AxelixSpringBatchEndpointTest.BatchTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.utils.TestRestTemplateBuilder;
import com.axelixlabs.axelix.sbs.spring.core.utils.auth.ProtectedEndpointTests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Integration tests for {@link AxelixSpringBatchEndpoint}.
 *
 * @author Nikita Kirillov
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.endpoints.web.exposure.include=axelix-spring-batch")
@Import({BatchTestConfiguration.class, JwtAuthTestConfiguration.class})
class AxelixSpringBatchEndpointTest {

    private static final String FEED_PATH = "/actuator/axelix-spring-batch";
    private static final String EXECUTE_PATH = FEED_PATH + "/execute";

    @Autowired
    private TestRestTemplateBuilder restTemplate;

    @Nested
    class GetBatchJobs {

        @Test
        void shouldReturnJobAndStepDefinitionsBeforeExecution() {
            // when.
            ResponseEntity<String> response = restTemplate.asMaster().getForEntity(FEED_PATH, String.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            JsonAssertions.assertThatJson(response.getBody())
                    .isEqualTo(
                            // language=json
                            """
                            {
                              "jobs": [
                                {
                                  "beanName": "emptyJob",
                                  "name": "empty",
                                  "type": "SIMPLE",
                                  "restartable": true,
                                  "listenerAttached": true,
                                  "steps": []
                                },
                                {
                                  "beanName": "importJob",
                                  "name": "dailyImport",
                                  "type": "SIMPLE",
                                  "restartable": true,
                                  "listenerAttached": true,
                                  "steps": [
                                    {
                                      "name": "load",
                                      "type": "TASKLET",
                                      "allowStartIfComplete": true,
                                      "startLimit": "3"
                                    },
                                    {
                                      "name": "finish",
                                      "type": "TASKLET",
                                      "allowStartIfComplete": false,
                                      "startLimit": "unlimited"
                                    }
                                  ]
                                },
                                {
                                  "beanName": "opaqueJob",
                                  "name": "opaque",
                                  "type": "OTHER",
                                  "restartable": true,
                                  "listenerAttached": false,
                                  "steps": null
                                }
                              ],
                              "executions": []
                            }
                            """);
        }

        @ProtectedEndpointTests(method = HttpMethod.GET, path = FEED_PATH)
        void negativeAuthTests() {}
    }

    @Nested
    class ExecuteJob {

        @Autowired
        private SpringBatchExecutionHistory history;

        @Autowired
        private JobRepository repository;

        @Test
        void shouldLaunchJobWithTypedParameters() {
            // given.
            String runId = UUID.randomUUID().toString();
            SpringBatchJobExecuteRequest request = new SpringBatchJobExecuteRequest()
                    .beanName("importJob")
                    .parameters(List.of(
                            new SpringBatchJobParameter()
                                    .name("runId")
                                    .value(runId)
                                    .identifying(true),
                            new SpringBatchJobParameter()
                                    .name("sourceId")
                                    .value("42")
                                    .type(SpringBatchJobParameterType.LONG)
                                    .identifying(false),
                            new SpringBatchJobParameter()
                                    .name("cutoff")
                                    .value("2026-12-27T14:30:00+05:00")
                                    .type(SpringBatchJobParameterType.DATE)
                                    .identifying(false)));

            // when.
            ResponseEntity<String> response =
                    restTemplate.asMaster().postForEntity(EXECUTE_PATH, request, String.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            assertThat(response.getBody()).isNull();
            JobExecution execution = repository.getLastJobExecution(
                    "dailyImport",
                    new JobParametersBuilder().addString("runId", runId).toJobParameters());
            assertThat(execution).isNotNull();
            assertThat(execution.getJobParameters().getLong("sourceId")).isEqualTo(42L);
            assertThat(execution.getJobParameters().getDate("cutoff"))
                    .isEqualTo(Date.from(Instant.parse("2026-12-27T09:30:00Z")));
            assertThat(execution.getJobParameters().getIdentifyingParameters())
                    .extracting(parameter -> parameter.name())
                    .containsExactly("runId");
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                JobExecution currentExecution = repository.getJobExecution(execution.getId());
                assertThat(currentExecution).isNotNull();
                assertThat(currentExecution.isRunning()).isFalse();
                assertThat(history.getExecutions())
                        .filteredOn(saved -> saved.getExecutionId().equals(execution.getId()))
                        .singleElement()
                        .satisfies(saved -> assertThat(saved.getType()).isEqualTo(BatchJobExecutionType.MANUAL));
            });
        }

        @Test
        void shouldRejectDateParameterWithoutTime() {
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

        @ParameterizedTest
        @ValueSource(strings = {"{}", "{\"beanName\":null}", "{\"beanName\":\" \"}"})
        void shouldRejectRequestWithoutNonBlankBeanName(String body) {
            // given.
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> request = new HttpEntity<>(body, headers);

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

        @Test
        void shouldRejectJobWithResourcelessRepository() {
            // given.
            SpringBatchJobExecuteRequest request = new SpringBatchJobExecuteRequest().beanName("emptyJob");

            // when.
            ResponseEntity<Void> response = restTemplate.asMaster().postForEntity(EXECUTE_PATH, request, Void.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        }

        @ProtectedEndpointTests(method = HttpMethod.POST, path = EXECUTE_PATH)
        void negativeExecuteAuthTests() {}
    }

    @TestConfiguration
    static class BatchTestConfiguration {

        @Bean
        Job emptyJob() {
            SimpleJob job = new SimpleJob("empty");
            job.setJobRepository(new ResourcelessJobRepository());
            return job;
        }

        @Bean
        Job opaqueJob() {
            return new Job() {
                @Override
                public String getName() {
                    return "opaque";
                }

                @Override
                public void execute(JobExecution execution) {}
            };
        }

        @Bean
        EmbeddedDatabase batchTestDataSource() {
            return new EmbeddedDatabaseBuilder()
                    .generateUniqueName(true)
                    .setType(EmbeddedDatabaseType.H2)
                    .addScript("classpath:org/springframework/batch/core/schema-h2.sql")
                    .build();
        }

        @Bean
        JobRepository batchTestRepository(EmbeddedDatabase batchTestDataSource) throws Exception {
            JdbcJobRepositoryFactoryBean factory = new JdbcJobRepositoryFactoryBean();
            factory.setDataSource(batchTestDataSource);
            factory.setTransactionManager(new JdbcTransactionManager(batchTestDataSource));
            factory.afterPropertiesSet();
            return factory.getObject();
        }

        @Bean
        Job importJob(JobRepository repository, EmbeddedDatabase batchTestDataSource) {
            JdbcTransactionManager transactionManager = new JdbcTransactionManager(batchTestDataSource);
            Step load = new StepBuilder("load", repository)
                    .tasklet((contribution, context) -> RepeatStatus.FINISHED, transactionManager)
                    .allowStartIfComplete(true)
                    .startLimit(3)
                    .build();
            Step finish = new StepBuilder("finish", repository)
                    .tasklet((contribution, context) -> RepeatStatus.FINISHED, transactionManager)
                    .build();

            return new JobBuilder("dailyImport", repository)
                    .start(load)
                    .next(finish)
                    .build();
        }
    }

    @Nested
    @Import(FactoryJobLaunch.FactoryJobConfiguration.class)
    class FactoryJobLaunch {

        @Autowired
        private TestRestTemplateBuilder factoryJobRestTemplate;

        @Autowired
        private JobRepository repository;

        @Test
        void shouldLaunchJobProducedBySingletonFactoryBean() {
            // given.
            String runId = UUID.randomUUID().toString();
            JobParameters parameters =
                    new JobParametersBuilder().addString("runId", runId).toJobParameters();
            SpringBatchJobExecuteRequest request = new SpringBatchJobExecuteRequest()
                    .beanName("factoryJob")
                    .parameters(
                            List.of(new SpringBatchJobParameter().name("runId").value(runId)));

            // when.
            ResponseEntity<Void> response =
                    factoryJobRestTemplate.asMaster().postForEntity(EXECUTE_PATH, request, Void.class);

            // then.
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            JobExecution execution = await().atMost(Duration.ofSeconds(5))
                    .until(
                            () -> repository.getLastJobExecution("factoryBatchJob", parameters),
                            current -> current != null && current.getStatus() == BatchStatus.COMPLETED);
            execution.getStepExecutions().forEach(repository::deleteStepExecution);
            repository.deleteJobInstance(execution.getJobInstance());
        }

        @TestConfiguration
        static class FactoryJobConfiguration {

            @Bean
            FactoryBean<Job> factoryJob(JobRepository repository, EmbeddedDatabase batchTestDataSource) {
                JdbcTransactionManager transactionManager = new JdbcTransactionManager(batchTestDataSource);
                Step step = new StepBuilder("factoryStep", repository)
                        .tasklet((contribution, context) -> RepeatStatus.FINISHED, transactionManager)
                        .build();
                Job job = new JobBuilder("factoryBatchJob", repository)
                        .start(step)
                        .build();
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
        }
    }
}
