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

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.axelixlabs.axelix.common.contract.batch.BatchJob;
import com.axelixlabs.axelix.common.contract.batch.BatchJobType;
import com.axelixlabs.axelix.common.contract.batch.BatchStep;
import com.axelixlabs.axelix.common.contract.batch.BatchStepType;
import com.axelixlabs.axelix.common.contract.batch.InstanceSpringBatchJobs;
import com.axelixlabs.axelix.common.domain.http.HttpMethod;
import com.axelixlabs.axelix.sbs.spring.core.utils.auth.ProtectedEndpointTests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Integration tests for {@link AxelixSpringBatchEndpoint}.
 *
 * @author Nikita Kirillov
 */
class AxelixSpringBatchEndpointTest extends AbstractSpringBatchSharedContextTest {

    private static final String ENDPOINT = "/actuator/axelix-spring-batch";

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
                            BatchJob::getBeanName, BatchJob::getName, BatchJob::getType, BatchJob::getListenerAttached)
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
