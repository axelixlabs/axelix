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
package com.axelixlabs.axelix.master.api.external.response.springbatch;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * A page of Spring Batch job executions across the instances of an application.
 *
 * @param summary         statistics across the full job history, {@code null} when the job has no executions.
 * @param executions      the job executions on the requested page, most recent first.
 * @param totalExecutions the number of matching job executions across all pages.
 * @param page            the zero-based page number.
 * @param size            the maximum number of job executions on a page.
 *
 * @author Nikita Kirillov
 */
public record SpringBatchExecutionHistoryResponse(
        @Nullable Summary summary, List<JobExecution> executions, long totalExecutions, int page, int size) {

    /**
     * Statistics calculated across the full job history, not only the requested page.
     * Duration metrics use only executions with a monotonic-clock duration; legacy executions without one are
     * excluded, and metrics are zero when no durations are available.
     *
     * @param lastRunAt              the start of the most recent job execution, or its creation time if it did not
     *                                start.
     * @param totalRuns              the total number of job executions.
     * @param failedRuns             the number of executions whose status is not {@code COMPLETED}.
     * @param successRate            the share of completed executions, in percent.
     * @param averageDurationMillis the average duration in milliseconds, rounded to the nearest millisecond.
     * @param medianDurationMillis  the median duration in milliseconds.
     * @param p95DurationMillis the 95th percentile of the duration in milliseconds.
     * @param maxDurationMillis the maximum duration in milliseconds.
     */
    public record Summary(
            String lastRunAt,
            long totalRuns,
            long failedRuns,
            double successRate,
            long averageDurationMillis,
            double medianDurationMillis,
            long p95DurationMillis,
            long maxDurationMillis) {}

    /**
     * A reported Spring Batch job execution and its recorded steps.
     *
     * @param observationId      the stable ID of this reported observation.
     * @param beanName           the name of the Spring bean that defines the job.
     * @param jobName            the Spring Batch job name.
     * @param instanceId         the ID of the instance that reported the execution.
     * @param instanceName       the name of the instance that reported the execution.
     * @param executionId        the Spring Batch execution ID.
     * @param jobInstanceId      the Spring Batch job-instance ID.
     * @param status             the Spring Batch execution status.
     * @param exitCode           the execution exit code.
     * @param exitDescription    the execution exit description.
     * @param createdAt          the timestamp when Spring Batch created the execution.
     * @param startedAt          the UTC start instant for new reports, or a legacy local timestamp.
     * @param durationMillis     the elapsed duration measured with a monotonic clock, or {@code null} for legacy data.
     * @param stepExecutionCount the number of steps in the execution.
     * @param steps              the recorded step executions.
     */
    public record JobExecution(
            String observationId,
            String beanName,
            String jobName,
            String instanceId,
            String instanceName,
            long executionId,
            long jobInstanceId,
            String status,
            String exitCode,
            String exitDescription,
            String createdAt,
            @Nullable String startedAt,
            @Nullable Long durationMillis,
            int stepExecutionCount,
            List<Step> steps) {}

    /**
     * A step execution reported as part of a Spring Batch job execution.
     *
     * @param executionId      the Spring Batch step-execution ID.
     * @param name             the step name.
     * @param status           the Spring Batch step status.
     * @param exitCode         the step exit code.
     * @param exitDescription  the step exit description.
     * @param startedAt        the timestamp when the step started, or {@code null} if it did not start.
     * @param endedAt          the timestamp when the step ended, or {@code null} if it has not ended.
     * @param readCount        the number of items read.
     * @param writeCount       the number of items written.
     * @param filterCount      the number of items filtered.
     * @param readSkipCount    the number of read skips.
     * @param processSkipCount the number of process skips.
     * @param writeSkipCount   the number of write skips.
     * @param commitCount      the number of commits.
     * @param rollbackCount    the number of rollbacks.
     */
    public record Step(
            long executionId,
            String name,
            String status,
            String exitCode,
            String exitDescription,
            @Nullable String startedAt,
            @Nullable String endedAt,
            long readCount,
            long writeCount,
            long filterCount,
            long readSkipCount,
            long processSkipCount,
            long writeSkipCount,
            long commitCount,
            long rollbackCount) {}
}
