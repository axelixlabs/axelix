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

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.StepExecution;

import com.axelixlabs.axelix.common.contract.metadata.BatchJobExecution;
import com.axelixlabs.axelix.common.contract.metadata.BatchStepExecution;

/**
 * Copies Spring Batch execution state into the shared history models.
 *
 * @author Nikita Kirillov
 */
final class SpringBatchExecutionMapper {

    private static final int MAX_STEP_EXECUTIONS = 20;
    private static final int MAX_EXIT_DESCRIPTION_LENGTH = 1000;
    private static final DateTimeFormatter UTC_INSTANT_FORMATTER =
            new DateTimeFormatterBuilder().appendInstant(9).toFormatter();

    private SpringBatchExecutionMapper() {}

    static BatchJobExecution toJobExecution(
            String beanName, JobExecution execution, @Nullable Instant startedAt, @Nullable Long durationMillis) {
        Collection<StepExecution> steps = execution.getStepExecutions();
        return new BatchJobExecution()
                .observationId(UUID.randomUUID().toString())
                .beanName(beanName)
                .executionId(execution.getId())
                .jobInstanceId(execution.getJobInstance().getId())
                .jobName(execution.getJobInstance().getJobName())
                .status(execution.getStatus().name())
                .exitCode(execution.getExitStatus().getExitCode())
                .exitDescription(truncate(execution.getExitStatus().getExitDescription()))
                .createdAt(toLocalDateTime(execution.getCreateTime()).toString())
                .startedAt(startedAt == null ? format(execution.getStartTime()) : format(startedAt))
                .durationMillis(durationMillis)
                .stepExecutionCount(steps.size())
                .steps(selectSteps(steps)
                        .map(SpringBatchExecutionMapper::toStepExecution)
                        .collect(Collectors.toUnmodifiableList()));
    }

    private static Stream<StepExecution> selectSteps(Collection<StepExecution> steps) {
        if (steps.size() <= MAX_STEP_EXECUTIONS) {
            return steps.stream();
        }

        return Stream.concat(
                        steps.stream().filter(SpringBatchExecutionMapper::failed),
                        steps.stream().filter(step -> !failed(step)))
                .limit(MAX_STEP_EXECUTIONS);
    }

    private static boolean failed(StepExecution step) {
        return step.getStatus() == BatchStatus.FAILED
                || ExitStatus.FAILED.getExitCode().equals(step.getExitStatus().getExitCode());
    }

    private static BatchStepExecution toStepExecution(StepExecution step) {
        return new BatchStepExecution()
                .executionId(step.getId())
                .name(step.getStepName())
                .status(step.getStatus().name())
                .exitCode(step.getExitStatus().getExitCode())
                .exitDescription(truncate(step.getExitStatus().getExitDescription()))
                .startedAt(format(step.getStartTime()))
                .endedAt(format(step.getEndTime()))
                .readCount((long) step.getReadCount())
                .writeCount((long) step.getWriteCount())
                .filterCount((long) step.getFilterCount())
                .readSkipCount((long) step.getReadSkipCount())
                .processSkipCount((long) step.getProcessSkipCount())
                .writeSkipCount((long) step.getWriteSkipCount())
                .commitCount((long) step.getCommitCount())
                .rollbackCount((long) step.getRollbackCount());
    }

    static @Nullable String format(@Nullable Date value) {
        return value == null ? null : toLocalDateTime(value).toString();
    }

    private static String format(Instant value) {
        return UTC_INSTANT_FORMATTER.format(value);
    }

    private static LocalDateTime toLocalDateTime(Date value) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(value.getTime()), ZoneId.systemDefault());
    }

    private static String truncate(String value) {
        return value.substring(0, Math.min(value.length(), MAX_EXIT_DESCRIPTION_LENGTH));
    }
}
