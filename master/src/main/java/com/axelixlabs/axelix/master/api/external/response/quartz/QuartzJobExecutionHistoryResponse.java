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
package com.axelixlabs.axelix.master.api.external.response.quartz;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;

/**
 * A page of Quartz job executions across the instances of an application.
 *
 * @param summary         statistics across the full job history, absent when the job has no executions.
 * @param failuresByErrorType the failures across the full job history, grouped by error type.
 * @param executions      the executions on the requested page, most recent first.
 * @param totalExecutions the number of executions matching the filter across all pages.
 * @param page            the zero-based page number.
 * @param size            the maximum number of executions on a page.
 *
 * @author Nikita Kirillov
 */
public record QuartzJobExecutionHistoryResponse(
        @Nullable Summary summary,
        List<FailuresByErrorType> failuresByErrorType,
        List<Execution> executions,
        long totalExecutions,
        int page,
        int size) {

    public record Summary(
            Instant lastRunAt,
            long totalRuns,
            long failedRuns,
            double successRate,
            long averageDurationMillis,
            double medianDurationMillis,
            long p95DurationMillis,
            long maxDurationMillis) {}

    public record FailuresByErrorType(
            String errorType, long count, @Nullable String lastErrorMessage, Instant lastOccurredAt) {}

    public record Execution(
            Instant startedAt,
            String instanceId,
            String instanceName,
            String schedulerName,
            String jobName,
            String jobGroup,
            String triggerName,
            String triggerGroup,
            long durationMillis,
            boolean success,
            @Nullable String errorType,
            @Nullable String errorMessage,
            QuartzJobExecutionType type) {}
}
