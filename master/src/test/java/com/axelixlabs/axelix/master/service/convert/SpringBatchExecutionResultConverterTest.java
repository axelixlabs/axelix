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
package com.axelixlabs.axelix.master.service.convert;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.axelixlabs.axelix.common.contract.metadata.BatchJobExecution;
import com.axelixlabs.axelix.common.contract.metadata.BatchStepExecution;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult.StepExecution;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringBatchExecutionResultConverter}.
 *
 * @author Nikita Kirillov
 */
class SpringBatchExecutionResultConverterTest {

    private final SpringBatchExecutionResultConverter subject = new SpringBatchExecutionResultConverter();

    @Test
    void shouldConvertTheReportedJobAndStepExecutions() {
        // given.
        Instance instance = TestInstanceFactory.create("replica-1", "org.springframework.samples", "petclinic");
        BatchJobExecution execution = new BatchJobExecution()
                .observationId("observation-1")
                .beanName("importJob")
                .jobName("import")
                .executionId(42L)
                .jobInstanceId(7L)
                .status("COMPLETED")
                .exitCode("COMPLETED")
                .exitDescription("")
                .createdAt("2026-09-27T10:00:00")
                .startedAt("2026-09-27T10:00:01")
                .endedAt("2026-09-27T10:00:02")
                .stepExecutionCount(1)
                .steps(List.of(new BatchStepExecution()
                        .executionId(43L)
                        .name("read")
                        .status("COMPLETED")
                        .exitCode("COMPLETED")
                        .exitDescription("")
                        .startedAt("2026-09-27T10:00:01")
                        .endedAt("2026-09-27T10:00:02")
                        .readCount(10L)
                        .writeCount(9L)
                        .filterCount(1L)
                        .readSkipCount(0L)
                        .processSkipCount(0L)
                        .writeSkipCount(0L)
                        .commitCount(1L)
                        .rollbackCount(0L)));

        // when.
        List<SpringBatchExecutionResult> results = subject.convert(instance, List.of(execution));

        // then.
        assertThat(results).singleElement().satisfies(result -> {
            assertThat(result.observationId()).isEqualTo("observation-1");
            assertThat(result.groupId()).isEqualTo("org.springframework.samples");
            assertThat(result.artifactId()).isEqualTo("petclinic");
            assertThat(result.instanceId()).isEqualTo("replica-1");
            assertThat(result.instanceName()).isEqualTo("test-object-factory-instance");
            assertThat(result.beanName()).isEqualTo("importJob");
            assertThat(result.jobName()).isEqualTo("import");
            assertThat(result.executionId()).isEqualTo(42L);
            assertThat(result.jobInstanceId()).isEqualTo(7L);
            assertThat(result.status()).isEqualTo("COMPLETED");
            assertThat(result.exitCode()).isEqualTo("COMPLETED");
            assertThat(result.exitDescription()).isEmpty();
            assertThat(result.createdAt()).isEqualTo("2026-09-27T10:00:00");
            assertThat(result.startedAt()).isEqualTo("2026-09-27T10:00:01");
            assertThat(result.endedAt()).isEqualTo("2026-09-27T10:00:02");
            assertThat(result.stepExecutionCount()).isEqualTo(1);
            assertThat(result.steps())
                    .containsExactly(new StepExecution(
                            43L,
                            "read",
                            "COMPLETED",
                            "COMPLETED",
                            "",
                            "2026-09-27T10:00:01",
                            "2026-09-27T10:00:02",
                            10L,
                            9L,
                            1L,
                            0L,
                            0L,
                            0L,
                            1L,
                            0L));
        });
    }

    @Test
    void shouldReturnEmptyHistoryWhenExecutionsAreAbsent() {
        // given.
        Instance instance = TestInstanceFactory.create("replica-1", "group", "app");

        // when / then.
        assertThat(subject.convert(instance, null)).isEmpty();
        assertThat(subject.convert(instance, List.of())).isEmpty();
    }
}
