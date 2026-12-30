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
import type {
    ESpringBatchJobType,
    ESpringBatchLaunchType,
    ESpringBatchParameterType,
    ESpringBatchStatus,
    ESpringBatchStepType,
} from "../enums/springBatch";

import type { IExecutionHistoryRecord, IExecutionHistorySummary } from "./executionHistory";

/**
 * A parameter of a Spring Batch job execution
 */
export interface ISpringBatchJobParameter {
    name: string;
    type: ESpringBatchParameterType;

    /**
     * The value in its string form, dates are in ISO-8601 format
     */
    value: string;

    /**
     * Whether the parameter is a part of the job instance identity
     */
    identifying: boolean;
}

/**
 * The progress of a running Spring Batch job execution
 */
export interface ISpringBatchExecutionProgress {
    readCount: number;
    writeCount: number;

    /**
     * The number of the items skipped on read, process and write
     */
    skipCount: number;

    /**
     * The last time the execution saved its progress, in ISO-8601 format
     */
    lastUpdatedAt: string;
}

/**
 * A running execution of a Spring Batch job
 */
export interface ISpringBatchJobExecution {
    executionId: number;
    status: ESpringBatchStatus;

    /**
     * The start time in ISO-8601 format
     */
    startedAt: string;

    /**
     * The names of the steps running right now, several when the steps run in parallel, empty when the execution has
     * not reached the first step yet
     */
    runningStepNames: string[];

    /**
     * Null when the execution has not reached the first step yet
     */
    progress: ISpringBatchExecutionProgress | null;
}

/**
 * A configured step of a Spring Batch job
 */
export interface ISpringBatchStep {
    name: string;
    type: ESpringBatchStepType;

    /**
     * How many times the step can be started within a job instance, null when unlimited
     */
    startLimit: number | null;

    /**
     * Whether the step runs again on a restart even if it has already completed
     */
    allowStartIfComplete: boolean;
}

/**
 * A Spring Batch job of the instance
 */
export interface ISpringBatchJob {
    name: string;

    /**
     * The name of the job bean, unique within the instance unlike the job name, may be a fully qualified class name
     */
    beanName: string;

    /**
     * The fully qualified name of the job implementation class
     */
    className: string;
    type: ESpringBatchJobType;

    /**
     * The share of the succeeded executions in percent (0-100), null when the job has never been executed
     */
    successRate: number | null;

    /**
     * Whether a failed or stopped execution can be restarted
     */
    restartable: boolean;

    /**
     * The simple class name of the parameters incrementer, null when none is set
     */
    incrementer: string | null;

    /**
     * The simple class name of the parameters validator, null when none is set
     */
    validator: string | null;

    /**
     * The configured steps, in the order they are defined
     */
    steps: ISpringBatchStep[];

    /**
     * The parameters suggested for the next launch: the ones of the last execution, advanced by the incrementer
     */
    nextParameters: ISpringBatchJobParameter[];

    /**
     * The executions in progress, the most recent first
     */
    runningExecutions: ISpringBatchJobExecution[];
}

/**
 * The Spring Batch jobs of the instance
 */
export interface ISpringBatchJobsResponseBody {
    jobs: ISpringBatchJob[];
}

/**
 * The earlier execution of the same job instance that an execution restarted
 */
export interface ISpringBatchRestartedExecution {
    /**
     * The id of the restarted execution
     */
    executionId: number;

    /**
     * The start time in ISO-8601 format
     */
    startedAt: string;
}

/**
 * The item counters of a job or a step execution
 */
export interface ISpringBatchItemCounts {
    /**
     * The number of the items read
     */
    readCount: number;

    /**
     * The number of the items written
     */
    writeCount: number;

    /**
     * The number of the items skipped on read, process and write
     */
    skipCount: number;

    /**
     * The number of the items the processor filtered out
     */
    filterCount: number;

    /**
     * The number of the committed transactions
     */
    commitCount: number;

    /**
     * The number of the rolled back transactions
     */
    rollbackCount: number;
}

/**
 * An execution of a step within a finished job execution
 */
export interface ISpringBatchStepExecution {
    /**
     * The name of the step
     */
    name: string;

    /**
     * The start time in ISO-8601 format
     */
    startedAt: string;

    /**
     * The duration of the step in milliseconds
     */
    durationMillis: number;

    /**
     * The status the step finished with
     */
    status: ESpringBatchStatus;

    /**
     * Whether the step succeeded
     */
    success: boolean;

    /**
     * The exit code of the step, COMPLETED unless the step failed, was stopped or sets a custom one
     */
    exitCode: string;

    /**
     * The ordinal number of the step start within the job instance, starting from 1
     */
    attempt: number;

    /**
     * The item counters of the step
     */
    itemCounts: ISpringBatchItemCounts;
}

/**
 * A finished execution of a Spring Batch job
 */
export interface ISpringBatchJobExecutionRecord extends IExecutionHistoryRecord {
    /**
     * The id Spring Batch assigned to the execution
     */
    executionId: number;

    /**
     * The status the execution finished with
     */
    status: ESpringBatchStatus;

    /**
     * MANUAL when launched from Axelix, EXECUTE when launched by the application itself
     */
    type: ESpringBatchLaunchType;

    /**
     * The id of the job instance, shared by the first execution and its restarts
     */
    jobInstanceId: number;

    /**
     * The time the execution was created, in ISO-8601 format. It starts later when it waits in a queue
     */
    createdAt: string;

    /**
     * The ordinal number of the execution within its job instance, starting from 1
     */
    attempt: number;

    /**
     * The number of all executions of the job instance
     */
    attemptCount: number;

    /**
     * Null when the execution is the first one of its job instance
     */
    restartOf: ISpringBatchRestartedExecution | null;

    /**
     * The number of all steps of the job
     */
    stepCount: number;

    /**
     * The number of the steps that failed in the execution
     */
    failedStepCount: number;

    /**
     * The parameters the execution was launched with
     */
    parameters: ISpringBatchJobParameter[];

    /**
     * The item counters of the whole execution
     */
    itemCounts: ISpringBatchItemCounts;

    /**
     * The executions of the steps the job reached, in the order they started
     */
    stepExecutions: ISpringBatchStepExecution[];

    /**
     * The name of the last step the execution reached, null when it ended before the first step
     */
    stepName: string | null;

    /**
     * The exit code of the execution, COMPLETED unless the job failed, was stopped or sets a custom one
     */
    exitCode: string;
}

/**
 * Failures of a Spring Batch job grouped by the error type
 */
export interface ISpringBatchJobFailuresByErrorType {
    /**
     * The simple name of the class of the exception
     */
    errorType: string;

    /**
     * The number of the failed executions with this error type
     */
    count: number;

    /**
     * The name of the step of the most recent failure with this error type, null when it failed outside of a step
     */
    lastStepName: string | null;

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
 * The execution history of a Spring Batch job
 */
export interface ISpringBatchJobHistoryResponseBody {
    /**
     * Absent when there are no finished executions
     */
    summary: IExecutionHistorySummary | null;

    /**
     * The failures grouped by the error type, the most frequent first, without the executions stopped on request
     */
    failuresByErrorType: ISpringBatchJobFailuresByErrorType[];

    /**
     * The finished executions, the most recent first
     */
    executions: ISpringBatchJobExecutionRecord[];
}

/**
 * Launches a Spring Batch job, or restarts its instance with the same identifying parameters
 */
export interface ISpringBatchLaunchRequestBody {
    beanName: string;
    parameters: ISpringBatchJobParameter[];
}
