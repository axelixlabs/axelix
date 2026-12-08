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
    type IQuartzScheduler,
    type IQuartzTrigger,
    type TQuartzSchedulerStatus,
} from "@/models";

import { formatInterval, getCronDescription } from "./scheduledTasks";

export const getSimpleClassName = (className: string): string => className.slice(className.lastIndexOf(".") + 1);

const INTEGER_WIDTHS = new Map([
    ["java.lang.Byte", 8],
    ["java.lang.Short", 16],
    ["java.lang.Integer", 32],
    ["java.lang.Long", 64],
]);

// Float.valueOf and Double.valueOf accept decimal and hexadecimal literals, type suffixes and Java trim whitespace.
const JAVA_FLOAT =
    /^[+-]?(?:NaN|Infinity|(?:(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)(?:[eE][+-]?[0-9]+)?|0[xX](?:[a-fA-F0-9]+(?:\.[a-fA-F0-9]*)?|\.[a-fA-F0-9]+)[pP][+-]?[0-9]+)[fFdD]?)$/;

export const isQuartzParameterValueValid = (className: string | null | undefined, value: string): boolean => {
    if (className === "java.lang.String") {
        return true;
    }
    if (className === "java.lang.Boolean") {
        return /^(true|false)$/iu.test(value);
    }
    if (className === "java.lang.Float" || className === "java.lang.Double") {
        // eslint-disable-next-line no-control-regex -- Java String.trim() removes U+0000 through U+0020.
        return JAVA_FLOAT.test(value.replace(/^[\x00-\x20]+|[\x00-\x20]+$/g, ""));
    }

    const bits = INTEGER_WIDTHS.get(className ?? "");
    if (!bits || !/^[+-]?[\p{Nd}]+$/u.test(value) || /[\uD800-\uDFFF]/.test(value)) {
        return false;
    }

    // Java parses decimal digits one UTF-16 character at a time. BigInt needs ASCII digits.
    const normalized = value.replace(/(?![0-9])\p{Nd}/gu, (digit) => {
        const code = digit.charCodeAt(0);
        let zero = code;
        while (/\p{Nd}/u.test(String.fromCharCode(zero - 1))) {
            zero--;
        }
        return String((code - zero) % 10);
    });
    const integer = BigInt(normalized);
    return BigInt.asIntN(bits, integer) === integer;
};

export const getQuartzJobKey = ({ group, name }: Pick<IQuartzJob, "group" | "name">): string =>
    JSON.stringify([group, name]);

export const selectQuartzJob = (jobs: IQuartzJob[], jobKey?: string): IQuartzJob | undefined =>
    jobs.find((job) => getQuartzJobKey(job) === jobKey) ?? jobs[0];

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
