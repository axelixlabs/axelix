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
import { AxiosHeaders, type AxiosResponse } from "axios";
import dayjs from "dayjs";

import {
    EQuartzLaunchType,
    EQuartzTriggerState,
    type IQuartzJob,
    type IQuartzJobActionRequestBody,
    type IQuartzJobDataResponseBody,
    type IQuartzJobExecuteWithParametersRequestBody,
    type IQuartzJobExecutionRecord,
    type IQuartzJobFailuresByErrorType,
    type IQuartzJobHistoryResponseBody,
    type IQuartzJobHistorySummary,
    type IQuartzJobsResponseBody,
    type IQuartzJobsSuccessRatesResponseBody,
    type IQuartzRemovedJobsResponseBody,
    type IQuartzSchedulersResponseBody,
    type IQuartzTrigger,
    type IQuartzTriggerActionRequestBody,
    type IQuartzTriggerPauseResponseBody,
    type IQuartzTriggerUpdateRequestBody,
} from "@/models";

import * as quartzApi from "./quartz";
import { createMockExecutions, createMockJobs, createMockSchedulers } from "./quartzMockData";

export { validateQuartzCronExpression, validateQuartzSimpleTriggerInterval } from "./quartz";

type TQuartzHistoryJob = Pick<IQuartzJob, "name" | "group" | "triggers">;

type TQuartzResponse<T> = Promise<AxiosResponse<T>>;

const HISTORY_DAYS = 30;
const DAY_MILLIS = 86400000;

const MANUAL_RUN_MILLIS = 30000;
const SWITCHABLE_STATES = [EQuartzTriggerState.NORMAL, EQuartzTriggerState.BLOCKED, EQuartzTriggerState.PAUSED];

const deletedHistories = new Set<string>();
const mockSchedulers = createMockSchedulers();
const mockJobs = createMockJobs();
const mockExecutions = createMockExecutions();

const MOCK_JOB_DATA: Record<string, string | null>[] = [
    {},
    { target: "sftp://reports/outbox", batchSize: "500", dateFrom: null },
    { tenant: "default", dryRun: "false" },
];
const FAILURE_RATES = [0, 0.02, 0.08, 0.35];

const NO_ERROR: Pick<IQuartzJobExecutionRecord, "errorType" | "errorMessage"> = { errorType: null, errorMessage: null };

const MOCK_ERRORS: Pick<IQuartzJobExecutionRecord, "errorType" | "errorMessage">[] = [
    { errorType: "SocketTimeoutException", errorMessage: "Read timed out" },
    { errorType: "DataAccessResourceFailureException", errorMessage: "Could not open JDBC Connection" },
    { errorType: "IllegalStateException", errorMessage: null },
];

const MOCK_PARAMETERS: Record<string, string>[] = [
    {},
    {},
    { batchSize: "1000" },
    { dateFrom: "2026-11-01", dateTo: "2026-11-17" },
];

const createRandom = (seed: string): (() => number) => {
    let state = [...seed].reduce((hash, char) => Math.imul(hash ^ char.charCodeAt(0), 16777619), 2166136261);

    return () => {
        state = (state + 0x6d2b79f5) | 0;
        let value = Math.imul(state ^ (state >>> 15), 1 | state);
        value ^= value + Math.imul(value ^ (value >>> 7), 61 | value);
        return ((value ^ (value >>> 14)) >>> 0) / 4294967296;
    };
};

const pick = <T>(items: T[], random: () => number): T => items[Math.floor(random() * items.length)];

const getLaunchType = (random: () => number): EQuartzLaunchType => {
    const value = random();

    if (value < 0.08) {
        return EQuartzLaunchType.MANUAL;
    }

    if (value < 0.11) {
        return EQuartzLaunchType.RECOVERY;
    }

    return value < 0.14 ? EQuartzLaunchType.RETRY : EQuartzLaunchType.SCHEDULED;
};

const createExecution = (
    instanceId: string,
    job: TQuartzHistoryJob,
    index: number,
    startedAt: string,
    baseDurationMillis: number,
    failureRate: number,
    random: () => number,
): IQuartzJobExecutionRecord => {
    const launchType = getLaunchType(random);
    const manual = launchType === EQuartzLaunchType.MANUAL;
    const triggers = job.triggers.length > 0 ? job.triggers : [{ name: `${job.name}Trigger`, group: "DEFAULT" }];
    const trigger = manual ? { name: `MT_${index}`, group: "DEFAULT" } : pick(triggers, random);
    const error = random() < failureRate ? pick(MOCK_ERRORS, random) : NO_ERROR;

    return {
        triggerName: trigger.name,
        triggerGroup: trigger.group,
        launchType: launchType,
        parameters: manual ? pick(MOCK_PARAMETERS, random) : {},
        startedAt: startedAt,
        durationMillis: Math.round(baseDurationMillis * (0.6 + random() * 0.8)),
        success: error === NO_ERROR,
        instanceId: instanceId,
        instanceName: instanceId,
        ...error,
    };
};

const getJobHistoryKey = (instanceId: string, schedulerName: string, { group, name }: TQuartzHistoryJob): string =>
    `${instanceId}.${schedulerName}.${group}.${name}`;

const createExecutions = (
    instanceId: string,
    schedulerName: string,
    job: TQuartzHistoryJob,
): IQuartzJobExecutionRecord[] => {
    const random = createRandom(`${schedulerName}.${job.group}.${job.name}`);

    if (random() < 0.2 || deletedHistories.has(getJobHistoryKey(instanceId, schedulerName, job))) {
        return [];
    }

    const count = 20 + Math.floor(random() * 40);
    const baseDurationMillis = 500 + Math.floor(random() * 90000);
    const failureRate = pick(FAILURE_RATES, random);
    const step = (HISTORY_DAYS * DAY_MILLIS) / count;
    const now = dayjs();

    return Array.from({ length: count }, (_, index) => {
        const startedAt = now.subtract(Math.floor(step * index + random() * step), "millisecond").toISOString();

        return createExecution(instanceId, job, index, startedAt, baseDurationMillis, failureRate, random);
    });
};

const getPercentile = (sortedValues: number[], percentile: number): number =>
    sortedValues[Math.min(sortedValues.length - 1, Math.floor((sortedValues.length * percentile) / 100))];

const createSummary = (executions: IQuartzJobExecutionRecord[]): IQuartzJobHistorySummary | null => {
    if (executions.length === 0) {
        return null;
    }

    const durations = executions.map(({ durationMillis }) => durationMillis).sort((left, right) => left - right);
    const failedRuns = executions.filter(({ success }) => !success).length;

    return {
        lastRunAt: executions[0].startedAt,
        totalRuns: executions.length,
        failedRuns: failedRuns,
        successRate: ((executions.length - failedRuns) / executions.length) * 100,
        averageDurationMillis: Math.round(durations.reduce((sum, value) => sum + value, 0) / durations.length),
        medianDurationMillis: getPercentile(durations, 50),
        p95DurationMillis: getPercentile(durations, 95),
        maxDurationMillis: durations[durations.length - 1],
    };
};

const groupFailures = (executions: IQuartzJobExecutionRecord[]): IQuartzJobFailuresByErrorType[] => {
    const failures = new Map<string, IQuartzJobFailuresByErrorType>();

    for (const { success, errorType, errorMessage, startedAt } of executions) {
        if (success || !errorType) {
            continue;
        }

        const failure = failures.get(errorType);

        if (failure) {
            failure.count++;
        } else {
            failures.set(errorType, {
                errorType: errorType,
                count: 1,
                lastErrorMessage: errorMessage,
                lastOccurredAt: startedAt,
            });
        }
    }

    return [...failures.values()].sort((left, right) => right.count - left.count);
};

const mockResponse = <T>(data: T): TQuartzResponse<T> =>
    Promise.resolve({
        data: data,
        status: 200,
        statusText: "OK",
        headers: {},
        config: { headers: new AxiosHeaders() },
    });

export const isMockQuartzScheduler = (schedulerName: string): boolean => schedulerName in mockJobs;

const getMockQuartzJobHistory = (instanceId: string, schedulerName: string, job: TQuartzHistoryJob) => {
    const executions = createExecutions(instanceId, schedulerName, job);

    return mockResponse<IQuartzJobHistoryResponseBody>({
        summary: createSummary(executions),
        failuresByErrorType: groupFailures(executions),
        executions: executions,
        retentionDays: HISTORY_DAYS,
    });
};

const getRealQuartzJobHistory = (instanceId: string, schedulerName: string, job: TQuartzHistoryJob) => {
    if (deletedHistories.has(getJobHistoryKey(instanceId, schedulerName, job))) {
        return mockResponse<IQuartzJobHistoryResponseBody>({
            summary: null,
            failuresByErrorType: [],
            executions: [],
            retentionDays: HISTORY_DAYS,
        });
    }

    return quartzApi
        .getQuartzJobHistory(instanceId, schedulerName, job)
        .then((response) => ({ ...response, data: { ...response.data, retentionDays: HISTORY_DAYS } }));
};

export const getQuartzJobHistory = (
    instanceId: string,
    schedulerName: string,
    job: TQuartzHistoryJob,
): TQuartzResponse<IQuartzJobHistoryResponseBody> =>
    isMockQuartzScheduler(schedulerName)
        ? getMockQuartzJobHistory(instanceId, schedulerName, job)
        : getRealQuartzJobHistory(instanceId, schedulerName, job);

export const deleteQuartzJobHistory = (instanceId: string, schedulerName: string, job: TQuartzHistoryJob) => {
    deletedHistories.add(getJobHistoryKey(instanceId, schedulerName, job));

    return mockResponse(null);
};

export const getQuartzJobsSuccessRates = (instanceId: string, schedulerName: string, jobs: IQuartzJob[]) =>
    mockResponse<IQuartzJobsSuccessRatesResponseBody>({
        jobs: jobs.map((job) => ({
            jobName: job.name,
            jobGroup: job.group,
            successRate: createSummary(createExecutions(instanceId, schedulerName, job))?.successRate ?? null,
        })),
    });

export const getQuartzJobData = (instanceId: string, schedulerName: string, { group, name }: IQuartzJob) => {
    const random = createRandom(`${schedulerName}.${group}.${name}.data`);

    return mockResponse<IQuartzJobDataResponseBody>({ jobData: pick(MOCK_JOB_DATA, random) });
};

export const executeQuartzJobWithParameters = (
    instanceId: string,
    { schedulerName, jobName, jobGroup }: IQuartzJobExecuteWithParametersRequestBody,
) => {
    if (!isMockQuartzScheduler(schedulerName)) {
        return quartzApi.executeQuartzJob(instanceId, {
            schedulerName: schedulerName,
            jobName: jobName,
            jobGroup: jobGroup,
        });
    }

    const startedAt = dayjs();

    mockExecutions.push({
        executionId: `MT_${startedAt.valueOf()}`,
        schedulerName: schedulerName,
        jobName: jobName,
        jobGroup: jobGroup,
        triggerName: `MT_${startedAt.valueOf()}`,
        triggerGroup: "DEFAULT",
        startedAt: startedAt.toISOString(),
        finishesAt: startedAt.add(MANUAL_RUN_MILLIS, "millisecond").toISOString(),
    });

    return mockResponse(null);
};

const findJob = ({ schedulerName, jobName, jobGroup }: IQuartzJobActionRequestBody): IQuartzJob | undefined =>
    mockJobs[schedulerName]?.find(({ name, group }) => name === jobName && group === jobGroup);

const findTrigger = ({
    schedulerName,
    triggerName,
    triggerGroup,
}: IQuartzTriggerActionRequestBody): IQuartzTrigger | undefined =>
    mockJobs[schedulerName]
        ?.flatMap(({ triggers }) => triggers)
        .find(({ name, group }) => name === triggerName && group === triggerGroup);

const setTriggerPaused = (trigger: IQuartzTrigger, paused: boolean): void => {
    if (SWITCHABLE_STATES.includes(trigger.state)) {
        trigger.state = paused ? EQuartzTriggerState.PAUSED : EQuartzTriggerState.NORMAL;
    }
};

export const getQuartzSchedulers = async (instanceId: string) => {
    const { data } = await quartzApi.getQuartzSchedulers(instanceId);

    return mockResponse<IQuartzSchedulersResponseBody>({
        schedulers: [...data.schedulers, ...mockSchedulers],
    });
};

export const getQuartzJobs = (instanceId: string, schedulerName: string): TQuartzResponse<IQuartzJobsResponseBody> => {
    if (!isMockQuartzScheduler(schedulerName)) {
        return quartzApi.getQuartzJobs(instanceId, schedulerName);
    }

    const now = dayjs();

    return mockResponse<IQuartzJobsResponseBody>({
        jobs: structuredClone(mockJobs[schedulerName] ?? []),
        executions: mockExecutions
            .filter((execution) => execution.schedulerName === schedulerName && now.isBefore(execution.finishesAt))
            .map(({ executionId, jobName, jobGroup, triggerName, triggerGroup, startedAt }) => ({
                executionId: executionId,
                jobName: jobName,
                jobGroup: jobGroup,
                triggerName: triggerName,
                triggerGroup: triggerGroup,
                startedAt: startedAt,
            })),
    });
};

export const pauseQuartzJob = (instanceId: string, body: IQuartzJobActionRequestBody) => {
    if (!isMockQuartzScheduler(body.schedulerName)) {
        return quartzApi.pauseQuartzJob(instanceId, body);
    }

    findJob(body)?.triggers.forEach((trigger) => setTriggerPaused(trigger, true));

    return mockResponse(null);
};

export const resumeQuartzJob = (instanceId: string, body: IQuartzJobActionRequestBody) => {
    if (!isMockQuartzScheduler(body.schedulerName)) {
        return quartzApi.resumeQuartzJob(instanceId, body);
    }

    findJob(body)?.triggers.forEach((trigger) => setTriggerPaused(trigger, false));

    return mockResponse(null);
};

export const pauseQuartzTrigger = (instanceId: string, body: IQuartzTriggerActionRequestBody) => {
    if (!isMockQuartzScheduler(body.schedulerName)) {
        return quartzApi.pauseQuartzTrigger(instanceId, body);
    }

    const trigger = findTrigger(body);

    if (trigger) {
        setTriggerPaused(trigger, true);
    }

    return mockResponse(null);
};

export const resumeQuartzTrigger = (instanceId: string, body: IQuartzTriggerActionRequestBody) => {
    if (!isMockQuartzScheduler(body.schedulerName)) {
        return quartzApi.resumeQuartzTrigger(instanceId, body);
    }

    const trigger = findTrigger(body);

    if (trigger) {
        setTriggerPaused(trigger, false);
    }

    return mockResponse(null);
};

export const updateQuartzTrigger = (
    instanceId: string,
    { cronExpression, interval, ...body }: IQuartzTriggerUpdateRequestBody,
) => {
    const trigger = findTrigger(body);

    if (trigger) {
        trigger.cronExpression = cronExpression ?? trigger.cronExpression;
        trigger.interval = interval ?? trigger.interval;
    }

    return mockResponse(null);
};

export const getQuartzTriggerPause = (instanceId: string, schedulerName: string, { group, name }: IQuartzTrigger) => {
    const random = createRandom(`${instanceId}.${schedulerName}.${group}.${name}.pause`);

    return mockResponse<IQuartzTriggerPauseResponseBody>({
        pausedAt: dayjs()
            .subtract(1 + Math.floor(random() * 48), "hour")
            .toISOString(),
        missedFires: Math.floor(random() * 6),
    });
};

export const getQuartzRemovedJobs = (instanceId: string, schedulerName: string) => {
    const random = createRandom(`${instanceId}.${schedulerName}.removed`);

    return mockResponse<IQuartzRemovedJobsResponseBody>({
        jobs: [
            {
                name: "weeklyDigest",
                group: "reports",
                className: "com.example.jobs.DigestJob",
                removedAt: dayjs()
                    .subtract(1 + Math.floor(random() * HISTORY_DAYS), "day")
                    .toISOString(),
            },
        ],
    });
};
