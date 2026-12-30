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
import type { EQuartzLaunchType } from "../enums/quartz";
import type { ESpringBatchLaunchType } from "../enums/springBatch";

export interface IExecutionHistorySummary {
    /**
     * The start of the most recent execution
     */
    lastRunAt: string;

    /**
     * The number of all recorded executions
     */
    totalRuns: number;

    /**
     * The number of the failed executions
     */
    failedRuns: number;

    /**
     * The share of the succeeded executions in percent (0-100)
     */
    successRate: number;

    /**
     * The average duration in milliseconds
     */
    averageDurationMillis: number;

    /** The median duration when supplied by the scheduler. */
    medianDurationMillis?: number;

    /**
     * The 95th percentile of the duration in milliseconds
     */
    p95DurationMillis: number;

    /**
     * The maximum duration in milliseconds
     */
    maxDurationMillis: number;
}

export interface IExecutionHistoryRecord {
    /**
     * The start of the execution
     */
    startedAt: string;

    /**
     * The id of the instance that ran the execution
     */
    instanceId: string;

    /**
     * The name of the instance that ran the execution
     */
    instanceName: string;

    /**
     * The duration of the execution in milliseconds
     */
    durationMillis: number;

    /**
     * Whether the execution succeeded
     */
    success: boolean;

    /**
     * How Quartz or Spring Batch launched the execution, when applicable
     */
    type?: EQuartzLaunchType | ESpringBatchLaunchType;

    /**
     * The simple name of the class of the exception, null when the execution succeeded
     */
    errorType: string | null;

    /**
     * The message of the exception, null when the execution succeeded or the exception has no message
     */
    errorMessage: string | null;
}
