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
import dayjs from "dayjs";
import type { TFunction } from "i18next";

import {
    EQuartzMisfirePolicy,
    EQuartzTriggerState,
    EQuartzTriggerType,
    type IQuartzJob,
    type IQuartzJobExecution,
    type IQuartzJobsSuccessRatesResponseBody,
    type IQuartzRemovedJob,
    type IQuartzScheduler,
    type IQuartzTrigger,
    type TQuartzJobDataEntry,
    type TQuartzSchedulerStatus,
} from "@/models";

import { formatInterval, getCronDescription } from "./scheduledTasks";

export const getSimpleClassName = (className: string): string => className.slice(className.lastIndexOf(".") + 1);

export const getQuartzJobKey = ({ group, name }: Pick<IQuartzJob, "group" | "name">): string =>
    JSON.stringify([group, name]);

export const findQuartzJob = <T extends Pick<IQuartzJob, "group" | "name">>(
    jobs: T[],
    jobKey?: string,
): T | undefined => jobs.find((job) => getQuartzJobKey(job) === jobKey);

export const selectQuartzJob = (
    jobs: IQuartzJob[],
    removedJobs: IQuartzRemovedJob[],
    jobKey?: string,
): { job?: IQuartzJob; removedJob?: IQuartzRemovedJob } => {
    const removedJob = findQuartzJob(removedJobs, jobKey);

    return removedJob ? { removedJob: removedJob } : { job: findQuartzJob(jobs, jobKey) ?? jobs[0] };
};

export const isQuartzRemovedJob = (job: IQuartzJob | IQuartzRemovedJob): job is IQuartzRemovedJob => "removedAt" in job;

export const getQuartzJobExecutions = (
    executions: IQuartzJobExecution[],
    { name, group }: IQuartzJob,
): IQuartzJobExecution[] => executions.filter(({ jobName, jobGroup }) => jobName === name && jobGroup === group);

export const getQuartzSchedulerStatus = ({
    started,
    inStandbyMode,
    shutdown,
}: IQuartzScheduler): TQuartzSchedulerStatus => {
    if (shutdown) {
        return "shutdown";
    }

    if (inStandbyMode) {
        return "standby";
    }

    return started ? "started" : "notStarted";
};

export const getPausedTriggersCount = ({ triggers }: IQuartzJob): number =>
    triggers.filter(({ state }) => state === EQuartzTriggerState.PAUSED).length;

export const isQuartzJobFullyPaused = (job: IQuartzJob): boolean => {
    const pausedCount = getPausedTriggersCount(job);

    return pausedCount > 0 && pausedCount === job.triggers.length;
};

export const getQuartzJobSuccessRate = (
    successRates: IQuartzJobsSuccessRatesResponseBody | null,
    { name, group }: IQuartzJob,
): number | null => {
    const successRate = successRates?.jobs.find(
        ({ jobName, jobGroup }) => jobName === name && jobGroup === group,
    )?.successRate;

    return successRate === undefined || successRate === null ? null : Math.floor(successRate);
};

export const filterQuartzJobs = <T extends Pick<IQuartzJob, "name" | "className">>(jobs: T[], search: string): T[] => {
    const formattedSearch = search.toLowerCase().trim();

    return jobs.filter(({ name, className }) => `${name} ${className}`.toLowerCase().includes(formattedSearch));
};

export const groupQuartzJobs = <T extends Pick<IQuartzJob, "group">>(jobs: T[]): Record<string, T[]> =>
    jobs.reduce<Record<string, T[]>>((groups, job) => {
        (groups[job.group] ??= []).push(job);
        return groups;
    }, {});

const SUNDAY = Date.UTC(2023, 0, 1);
const DAY_MILLIS = 86400000;

const formatQuartzInterval = (interval: number, intervalUnit: string, language: string): string =>
    intervalUnit === "MILLISECOND"
        ? formatInterval(interval, language)
        : new Intl.NumberFormat(language, {
              style: "unit",
              unit: intervalUnit.toLowerCase(),
              unitDisplay: "long",
          }).format(interval);

const formatDaysOfWeek = (daysOfWeek: number[], language: string): string => {
    const formatter = new Intl.DateTimeFormat(language, { weekday: "short", timeZone: "UTC" });

    return daysOfWeek.map((day) => formatter.format(SUNDAY + (day - 1) * DAY_MILLIS)).join(", ");
};

export const getQuartzTriggerSchedule = (trigger: IQuartzTrigger, language: string, t: TFunction): string => {
    const { type, cronExpression, interval, intervalUnit, repeatCount } = trigger;

    if (type === EQuartzTriggerType.CRON && cronExpression) {
        return getCronDescription(cronExpression, language, t);
    }

    if (type === EQuartzTriggerType.CUSTOM || interval === undefined || intervalUnit === undefined) {
        return "—";
    }

    if (type === EQuartzTriggerType.SIMPLE && repeatCount === 0) {
        return t("Quartz.once");
    }

    const duration = formatQuartzInterval(interval, intervalUnit, language);

    if (type === EQuartzTriggerType.DAILY_TIME_INTERVAL) {
        return t("Quartz.dailyInterval", {
            duration: duration,
            from: trigger.startTimeOfDay,
            to: trigger.endTimeOfDay,
            days: formatDaysOfWeek(trigger.daysOfWeek ?? [], language),
        });
    }

    return t("Quartz.every", { duration: duration });
};

export const getMisfireInstructionName = (misfirePolicy: EQuartzMisfirePolicy): string => {
    if (misfirePolicy === EQuartzMisfirePolicy.UNKNOWN) {
        return misfirePolicy;
    }

    return misfirePolicy === EQuartzMisfirePolicy.IGNORE_MISFIRES
        ? "MISFIRE_INSTRUCTION_IGNORE_MISFIRE_POLICY"
        : `MISFIRE_INSTRUCTION_${misfirePolicy}`;
};

export const formatQuartzFireTime = (fireTime: string | undefined, language: string): string => {
    if (!fireTime) {
        return "—";
    }

    return new Intl.DateTimeFormat(language, {
        day: "numeric",
        month: "short",
        year: dayjs(fireTime).isSame(dayjs(), "year") ? undefined : "numeric",
        hour: "2-digit",
        minute: "2-digit",
    }).format(new Date(fireTime));
};

export const formatQuartzExecutionTime = (time: string, language: string): string =>
    new Intl.DateTimeFormat(language, {
        day: "numeric",
        month: "short",
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit",
    }).format(new Date(time));

export const getQuartzResultingJobData = (
    jobData: Record<string, string | null>,
    parameters: Record<string, string>,
): TQuartzJobDataEntry[] => [
    ...Object.entries(jobData).map(([key, value]): TQuartzJobDataEntry =>
        key in parameters
            ? { key: key, value: parameters[key], previousValue: value, source: "overridden" }
            : { key: key, value: value, source: "job" },
    ),
    ...Object.entries(parameters)
        .filter(([key]) => !(key in jobData))
        .map(([key, value]): TQuartzJobDataEntry => ({ key: key, value: value, source: "run" })),
];
