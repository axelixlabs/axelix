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

import net.javacrumbs.jsonunit.assertj.JsonAssertions;
import org.junit.jupiter.api.Test;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.SimpleJob;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.ResourcelessJobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.batch.infrastructure.support.transaction.ResourcelessTransactionManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.axelixlabs.axelix.common.domain.http.HttpMethod;
import com.axelixlabs.axelix.sbs.spring.core.auth.JwtAuthTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.batch.AxelixSpringBatchEndpointTest.BatchTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.utils.TestRestTemplateBuilder;
import com.axelixlabs.axelix.sbs.spring.core.utils.auth.ProtectedEndpointTests;

import static org.assertj.core.api.Assertions.assertThat;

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

    @Autowired
    private TestRestTemplateBuilder restTemplate;

    @Test
    void shouldReturnJobAndStepDefinitionsBeforeExecution() {
        // when.
        ResponseEntity<String> response =
                restTemplate.asMaster().getForEntity("/actuator/axelix-spring-batch", String.class);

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

    @ProtectedEndpointTests(method = HttpMethod.GET, path = "/actuator/axelix-spring-batch")
    void negativeAuthTests() {}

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
        Job importJob() {
            JobRepository repository = new ResourcelessJobRepository();
            ResourcelessTransactionManager transactionManager = new ResourcelessTransactionManager();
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
}
