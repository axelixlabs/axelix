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

import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;

import com.axelixlabs.axelix.sbs.spring.core.auth.JwtAuthTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.batch.AbstractSpringBatchSharedContextTest.BatchTestConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.utils.TestRestTemplateBuilder;

/**
 * Shared Spring context for Spring Batch integration tests.
 *
 * @author Nikita Kirillov
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.batch.job.enabled=false")
@Import({BatchTestConfiguration.class, JwtAuthTestConfiguration.class})
abstract class AbstractSpringBatchSharedContextTest {

    @Autowired
    protected TestRestTemplateBuilder restTemplate;

    @Autowired
    protected Job importJob;

    @Autowired
    protected JobRepository jobRepository;

    @MockBean
    protected Tasklet observingTasklet;

    @TestConfiguration
    static class BatchTestConfiguration {

        @Bean
        Job importJob(
                JobRepository repository, PlatformTransactionManager transactionManager, Tasklet observingTasklet) {
            Step load = new StepBuilder("load", repository)
                    .<String, String>chunk(5, transactionManager)
                    .reader(() -> null)
                    .writer(items -> {})
                    .allowStartIfComplete(true)
                    .startLimit(3)
                    .build();
            Step observe = new StepBuilder("observe", repository)
                    .tasklet(observingTasklet, transactionManager)
                    .build();
            return new JobBuilder("dailyImport", repository)
                    .start(load)
                    .next(observe)
                    .build();
        }
    }
}
