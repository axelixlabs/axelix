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
import type { EQuartzLaunchType, EQuartzMisfirePolicy, EQuartzTriggerState, EQuartzTriggerType } from "../enums/quartz";

/**
 * The runtime settings and counters of a single Quartz scheduler instance
 */
export interface IQuartzScheduler {
    schedulerName: string;
    schedulerInstanceId: string;

    /**
     * The version of Quartz used by the scheduler
     */
    version: string;

    /**
     * The fully qualified name of the scheduler implementation class
     */
    schedulerClassName: string;

    /**
     * Whether the scheduler is accessed remotely through RMI
     */
    schedulerRemote: boolean;

    /**
     * Whether the scheduler has been started, it may still be in standby or shut down
     */
    started: boolean;
    inStandbyMode: boolean;
    shutdown: boolean;

    /**
     * The timestamp the scheduler first started at, absent when it has never started
     */
    startedAt?: string;

    /**
     * The number of job executions on this scheduler instance since it started
     */
    numberOfJobsExecuted: number;

    /**
     * The fully qualified name of the JobStore implementation class
     */
    jobStoreClassName: string;
    jobStoreSupportsPersistence: boolean;

    /**
     * Whether the JobStore is configured for clustering, this does not indicate cluster health
     */
    jobStoreClustered: boolean;

    /**
     * The fully qualified name of the thread pool implementation class
     */
    threadPoolClassName: string;

    /**
     * The size of the worker thread pool on this node
     */
    threadPoolSize: number;
}

/**
 * The Quartz schedulers of the instance
 */
export interface IQuartzSchedulersResponseBody {
    schedulers: IQuartzScheduler[];
}

/**
 * A Quartz trigger with its state and schedule
 */
export interface IQuartzTrigger {
    name: string;
    group: string;
    type: EQuartzTriggerType;
    state: EQuartzTriggerState;

    /**
     * The policy applied when the trigger misses a scheduled firing
     */
    misfirePolicy: EQuartzMisfirePolicy;

    /**
     * The previous fire time in ISO-8601 format, absent before the first firing
     */
    previousFireTime?: string;

    /**
     * The next fire time in ISO-8601 format, absent when no firing is scheduled
     */
    nextFireTime?: string;

    /**
     * The cron expression of a cron trigger
     */
    cronExpression?: string;

    /**
     * The time zone id of a cron or calendar interval trigger
     */
    timeZone?: string;

    /**
     * The repeat interval, expressed in intervalUnit
     */
    interval?: number;

    /**
     * The number of repeats after the first firing, -1 means indefinite repetition
     */
    repeatCount?: number;

    /**
     * The repeat interval unit (MILLISECOND, SECOND, MINUTE, HOUR, DAY, WEEK, MONTH or YEAR)
     */
    intervalUnit?: string;

    /**
     * The daily interval trigger's firing days, from 1 (Sunday) to 7 (Saturday)
     */
    daysOfWeek?: number[];

    /**
     * The daily interval trigger's start time in ISO local time format
     */
    startTimeOfDay?: string;

    /**
     * The daily interval trigger's end time in ISO local time format
     */
    endTimeOfDay?: string;
}

/**
 * A Quartz job and its triggers
 */
export interface IQuartzJob {
    name: string;
    group: string;

    /**
     * The fully qualified name of the job class
     */
    className: string;

    /**
     * The job description, absent when none is set
     */
    description?: string;
    concurrentExecutionDisallowed: boolean;

    /**
     * Whether the job requests recovery after a scheduler failure
     */
    requestsRecovery: boolean;

    /**
     * Whether the job remains stored when it has no associated triggers
     */
    durable: boolean;

    /**
     * Whether changes to the job data map are persisted after execution
     */
    persistJobDataAfterExecution: boolean;
    triggers: IQuartzTrigger[];
}

/**
 * A job execution currently running on a single scheduler instance
 */
export interface IQuartzJobExecution {
    /**
     * The Quartz fire instance id of the execution
     */
    executionId: string;
    jobName: string;
    jobGroup: string;

    /**
     * The name of the trigger that fired the job
     */
    triggerName: string;
    triggerGroup: string;

    /**
     * The actual fire time reported by Quartz, in ISO-8601 format
     */
    startedAt: string;
}

/**
 * The jobs of a Quartz scheduler and its currently running executions
 */
export interface IQuartzJobsResponseBody {
    jobs: IQuartzJob[];

    /**
     * The executions currently running on this scheduler instance, not across the cluster
     */
    executions: IQuartzJobExecution[];
}

/**
 * Identifies a Quartz job to execute, pause or resume
 */
export interface IQuartzJobActionRequestBody {
    /**
     * The name of the scheduler that owns the job
     */
    schedulerName: string;
    jobName: string;
    jobGroup: string;
}

/**
 * Identifies a Quartz trigger to pause or resume
 */
export interface IQuartzTriggerActionRequestBody {
    /**
     * The name of the scheduler that owns the trigger
     */
    schedulerName: string;
    triggerName: string;
    triggerGroup: string;
}

/**
 * Aggregated statistics over all recorded executions of a Quartz job
 */
export interface IQuartzJobHistorySummary {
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

    /**
     * The median duration in milliseconds, not provided by Axelix Master
     */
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

/**
 * Failures of a Quartz job grouped by the error type
 */
export interface IQuartzJobFailuresByErrorType {
    /**
     * The simple name of the class of the exception
     */
    errorType: string;

    /**
     * The number of the failed executions with this error type
     */
    count: number;

    /**
     * The message of the most recent failure with this error type
     */
    lastErrorMessage: string | null;

    /**
     * The start of the most recent failed execution with this error type
     */
    lastOccurredAt: string;
}

/**
 * A single recorded execution of a Quartz job
 */
export interface IQuartzJobExecutionRecord {
    /**
     * The name of the trigger that fired the job
     */
    triggerName: string;
    triggerGroup: string;

    /**
     * How the execution was launched, not provided by Axelix Master
     */
    launchType?: EQuartzLaunchType;

    /**
     * The job data values the execution was launched with, empty when the stored job data was used,
     * not provided by Axelix Master
     */
    parameters?: Record<string, string>;

    /**
     * The actual fire time reported by Quartz, in ISO-8601 format
     */
    startedAt: string;

    /**
     * The duration of the execution in milliseconds
     */
    durationMillis: number;

    /**
     * Whether the execution completed without a Quartz job exception
     */
    success: boolean;

    /**
     * The id of the instance that ran the execution
     */
    instanceId: string;

    /**
     * The name of the instance that ran the execution
     */
    instanceName: string;

    /**
     * The simple name of the class of the exception, null when the execution succeeded
     */
    errorType: string | null;

    /**
     * The message of the exception, null when the execution succeeded or the exception has no message
     */
    errorMessage: string | null;
}

/**
 * The execution history of a Quartz job
 */
export interface IQuartzJobHistoryResponseBody {
    /**
     * Absent when there are no executions
     */
    summary: IQuartzJobHistorySummary | null;

    /**
     * The failures grouped by the error type, the most frequent first
     */
    failuresByErrorType: IQuartzJobFailuresByErrorType[];

    /**
     * The executions, the most recent first
     */
    executions: IQuartzJobExecutionRecord[];

    /**
     * The number of days Axelix Master keeps the execution history for
     */
    retentionDays: number;
}

/**
 * The success rate of a single Quartz job
 */
export interface IQuartzJobSuccessRate {
    jobName: string;
    jobGroup: string;

    /**
     * The share of the succeeded executions in percent (0-100), null when the job has no recorded executions
     */
    successRate: number | null;
}

/**
 * The success rates of the jobs of a Quartz scheduler
 */
export interface IQuartzJobsSuccessRatesResponseBody {
    jobs: IQuartzJobSuccessRate[];
}

/**
 * The result of validating a trigger schedule
 */
export interface IQuartzTriggerValidationResponseBody {
    valid: boolean;
}

/**
 * The job data of a Quartz job
 */
export interface IQuartzJobDataResponseBody {
    /**
     * The job data values by key, null when the key is declared without a value
     */
    jobData: Record<string, string | null>;
}

/**
 * Executes a Quartz job once with job data values that apply to this run only
 */
export interface IQuartzJobExecuteWithParametersRequestBody extends IQuartzJobActionRequestBody {
    /**
     * The job data values to add or override for this run
     */
    parameters: Record<string, string>;
}

/**
 * Changes the schedule of a cron or simple Quartz trigger
 */
export interface IQuartzTriggerUpdateRequestBody extends IQuartzTriggerActionRequestBody {
    /**
     * The new cron expression of a cron trigger
     */
    cronExpression?: string;

    /**
     * The new repeat interval of a simple trigger in milliseconds
     */
    interval?: number;
}

/**
 * The pause details of a paused Quartz trigger
 */
export interface IQuartzTriggerPauseResponseBody {
    /**
     * The timestamp the trigger was paused at, in ISO-8601 format
     */
    pausedAt: string;

    /**
     * The number of fires the trigger missed while paused
     */
    missedFires: number;
}

/**
 * A Quartz job that no longer exists in the scheduler but still has recorded executions
 */
export interface IQuartzRemovedJob {
    name: string;
    group: string;

    /**
     * The fully qualified name of the job class
     */
    className: string;

    /**
     * The timestamp the job was removed at, in ISO-8601 format
     */
    removedAt: string;
}

/**
 * The removed jobs of a Quartz scheduler
 */
export interface IQuartzRemovedJobsResponseBody {
    jobs: IQuartzRemovedJob[];
}
