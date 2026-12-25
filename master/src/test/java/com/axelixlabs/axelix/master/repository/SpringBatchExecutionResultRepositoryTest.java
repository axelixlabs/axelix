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
package com.axelixlabs.axelix.master.repository;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import com.axelixlabs.axelix.common.contract.metadata.BatchJobExecution;
import com.axelixlabs.axelix.common.contract.metadata.BatchStepExecution;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult.StepExecution;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.service.batch.SpringBatchExecutionHistoryService;
import com.axelixlabs.axelix.master.service.convert.SpringBatchExecutionResultConverter;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.database.DatabaseMatrixTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Integration tests for storing Spring Batch history on the supported databases.
 *
 * @author Nikita Kirillov
 */
@DatabaseMatrixTest
class SpringBatchExecutionResultRepositoryTest {

    @Autowired
    private SpringBatchExecutionResultRepository subject;

    @Autowired
    private SpringBatchExecutionHistoryService springBatchExecutionHistoryService;

    @Autowired
    private SpringBatchExecutionResultConverter converter;

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void cleanup() {
        subject.deleteAll();
    }

    @Test
    void append_shouldDeduplicateObservationsAndKeepExecutionsWithTheSameBatchId() {
        // given.
        Instance first = TestInstanceFactory.create("replica-1", "group", "app");
        Instance second = TestInstanceFactory.create("replica-2", "group", "app");
        BatchJobExecution firstRun = execution("importJob", "2026-09-27T10:00:00")
                .stepExecutionCount(1)
                .addStepsItem(step("read"));
        BatchJobExecution secondRun = execution("importJob", "2026-09-27T10:00:00");

        // when.
        appendHistory(first, List.of(firstRun, firstRun));
        appendHistory(first, List.of(firstRun.addStepsItem(step("unexpected"))));
        appendHistory(second, List.of(secondRun));

        // then.
        assertThat(subject.findAll())
                .extracting(
                        SpringBatchExecutionResult::observationId,
                        SpringBatchExecutionResult::instanceId,
                        SpringBatchExecutionResult::executionId,
                        SpringBatchExecutionResult::jobInstanceId,
                        SpringBatchExecutionResult::status,
                        SpringBatchExecutionResult::stepExecutionCount)
                .containsExactlyInAnyOrder(
                        tuple(firstRun.getObservationId(), "replica-1", 1L, 1L, "COMPLETED", 1),
                        tuple(secondRun.getObservationId(), "replica-2", 1L, 1L, "COMPLETED", 0));
        StepExecution expectedStep =
                new StepExecution(1L, "read", "COMPLETED", "COMPLETED", "", null, null, 7L, 7L, 0L, 0L, 0L, 0L, 1L, 0L);
        assertThat(subject.findById(firstRun.getObservationId()))
                .hasValueSatisfying(result -> assertThat(result.steps()).containsExactly(expectedStep));
    }

    @Test
    void append_shouldIgnoreAbsentOrEmptyHistory() {
        // given.
        Instance instance = TestInstanceFactory.create("replica-1", "group", "app");

        // when.
        appendHistory(instance, null);
        appendHistory(instance, List.of());

        // then.
        assertThat(storedIds()).isEmpty();
    }

    @Test
    void deleteAllButLatest_shouldKeepTheLatestRunPerJobAcrossReplicas() {
        // given.
        Instance first = TestInstanceFactory.create("replica-1", "group", "app");
        Instance second = TestInstanceFactory.create("replica-2", "group", "app");
        Instance otherApp = TestInstanceFactory.create("replica-3", "group", "other-app");
        BatchJobExecution oldRun = execution("importJob", "2026-09-27T10:01:00")
                .startedAt("2026-09-27T10:00:00.100000000Z")
                .addStepsItem(step("read"));
        BatchJobExecution newRun = execution("importJob", "2026-09-27T10:00:00")
                .startedAt("2026-09-27T10:00:00.100001000Z")
                .addStepsItem(step("read"));
        BatchJobExecution otherJobRun = execution("ImportJob", "2026-09-27T10:00:00");
        BatchJobExecution otherAppRun = execution("importJob", "2026-09-27T10:00:00");
        appendHistory(second, List.of(newRun));
        appendHistory(first, List.of(oldRun, otherJobRun));
        appendHistory(otherApp, List.of(otherAppRun));

        // when.
        subject.deleteAllButLatest(1);

        // then.
        assertThat(storedIds())
                .containsExactlyInAnyOrder(
                        newRun.getObservationId(), otherJobRun.getObservationId(), otherAppRun.getObservationId());
        assertThat(storedStepParents()).containsExactly(newRun.getObservationId());
    }

    @Test
    void deleteReceivedBefore_shouldUseFirstReceiptEvenAfterAnObservationIsReportedAgain() {
        // given.
        Instance instance = TestInstanceFactory.create("replica-1", "group", "app");
        BatchJobExecution expired =
                execution("importJob", "2026-09-27T10:00:00").addStepsItem(step("read"));
        BatchJobExecution fresh = execution("importJob", "2026-09-27T10:00:00");
        appendHistory(instance, List.of(expired, fresh));
        jdbc.update(
                "UPDATE spring_batch_execution_results SET received_at_millis = 0 WHERE observation_id = ?",
                expired.getObservationId());
        appendHistory(instance, List.of(expired));

        // when.
        subject.deleteReceivedBefore(1L);

        // then.
        assertThat(storedIds()).containsExactly(fresh.getObservationId());
        assertThat(storedStepParents()).isEmpty();
    }

    @Test
    void append_shouldRollBackTheJobWhenStepStorageFails() {
        // given.
        Instance instance = TestInstanceFactory.create("replica-1", "group", "app");
        BatchJobExecution execution = execution("importJob", "2026-09-27T10:00:00")
                .addStepsItem(step("read").exitDescription(null));

        // when / then.
        assertThatThrownBy(() -> appendHistory(instance, List.of(execution)))
                .hasRootCauseInstanceOf(SQLException.class);
        assertThat(storedIds()).isEmpty();
    }

    private void appendHistory(Instance instance, @Nullable List<BatchJobExecution> executions) {
        springBatchExecutionHistoryService.appendHistory(converter.convert(instance, executions));
    }

    private List<String> storedStepParents() {
        return jdbc.queryForList("SELECT observation_id FROM spring_batch_step_execution_results", String.class);
    }

    private static BatchStepExecution step(String name) {
        return new BatchStepExecution()
                .name(name)
                .executionId(1L)
                .status("COMPLETED")
                .exitCode("COMPLETED")
                .exitDescription("")
                .readCount(7L)
                .writeCount(7L)
                .filterCount(0L)
                .readSkipCount(0L)
                .processSkipCount(0L)
                .writeSkipCount(0L)
                .commitCount(1L)
                .rollbackCount(0L);
    }

    private List<String> storedIds() {
        return subject.findAll().stream()
                .map(SpringBatchExecutionResult::observationId)
                .toList();
    }

    private static BatchJobExecution execution(String beanName, String createdAt) {
        return new BatchJobExecution()
                .observationId(UUID.randomUUID().toString())
                .beanName(beanName)
                .jobName("import")
                .executionId(1L)
                .jobInstanceId(1L)
                .status("COMPLETED")
                .exitCode("COMPLETED")
                .exitDescription("")
                .createdAt(createdAt)
                .stepExecutionCount(0);
    }
}
