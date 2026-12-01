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
import type { TFunction } from "i18next";
import { describe, expect, it } from "vitest";

import {
    filterQuartzJobs,
    formatQuartzFireTime,
    getMisfireInstructionName,
    getPausedTriggersCount,
    getQuartzJobExecutions,
    getQuartzJobKey,
    getQuartzResultingJobData,
    getQuartzSchedulerStatus,
    getQuartzTriggerSchedule,
    groupQuartzJobs,
    isQuartzJobFullyPaused,
    selectQuartzJob,
} from "@/helpers";
import {
    EQuartzMisfirePolicy,
    EQuartzTriggerState,
    EQuartzTriggerType,
    type IQuartzJob,
    type IQuartzJobExecution,
    type IQuartzRemovedJob,
    type IQuartzScheduler,
    type IQuartzTrigger,
} from "@/models";

const t = ((key: string, options?: Record<string, unknown>) =>
    options ? `${key} ${JSON.stringify(options)}` : key) as TFunction;

const trigger = (state: EQuartzTriggerState): IQuartzTrigger => ({
    name: "nightly",
    group: "DEFAULT",
    type: EQuartzTriggerType.CRON,
    state: state,
    misfirePolicy: EQuartzMisfirePolicy.SMART_POLICY,
});

const job = (name: string, group: string, triggers: IQuartzTrigger[] = []): IQuartzJob => ({
    name: name,
    group: group,
    className: `com.example.${name}Job`,
    concurrentExecutionDisallowed: false,
    requestsRecovery: false,
    durable: false,
    persistJobDataAfterExecution: false,
    triggers: triggers,
});

const scheduler = (started: boolean, inStandbyMode: boolean, shutdown: boolean): IQuartzScheduler => ({
    schedulerName: "QuartzScheduler",
    schedulerInstanceId: "NON_CLUSTERED",
    version: "2.5.0",
    schedulerClassName: "org.quartz.impl.StdScheduler",
    schedulerRemote: false,
    started: started,
    inStandbyMode: inStandbyMode,
    shutdown: shutdown,
    numberOfJobsExecuted: 0,
    jobStoreClassName: "org.quartz.simpl.RAMJobStore",
    jobStoreSupportsPersistence: false,
    jobStoreClustered: false,
    threadPoolClassName: "org.quartz.simpl.SimpleThreadPool",
    threadPoolSize: 10,
});

describe("getQuartzSchedulerStatus", () => {
    it.each([
        [true, false, false, "started"],
        [true, true, false, "standby"],
        [false, true, false, "standby"],
        [true, false, true, "shutdown"],
        [true, true, true, "shutdown"],
        [false, false, false, "notStarted"],
    ])("Started %s, standby %s, shutdown %s is %s", (started, inStandbyMode, shutdown, expected) => {
        // when.
        const result = getQuartzSchedulerStatus(scheduler(started, inStandbyMode, shutdown));

        // then.
        expect(result).toBe(expected);
    });
});

describe("getPausedTriggersCount", () => {
    it("Counts only the paused triggers", () => {
        // given.
        const triggers = [
            trigger(EQuartzTriggerState.PAUSED),
            trigger(EQuartzTriggerState.NORMAL),
            trigger(EQuartzTriggerState.PAUSED),
            trigger(EQuartzTriggerState.BLOCKED),
        ];

        // when.
        const result = getPausedTriggersCount(job("export", "reports", triggers));

        // then.
        expect(result).toBe(2);
    });
});

describe("isQuartzJobFullyPaused", () => {
    it.each([
        [[trigger(EQuartzTriggerState.PAUSED), trigger(EQuartzTriggerState.PAUSED)], true],
        [[trigger(EQuartzTriggerState.PAUSED), trigger(EQuartzTriggerState.NORMAL)], false],
        [[], false],
    ])("Tells whether every trigger of the job is paused", (triggers, expected) => {
        // when.
        const result = isQuartzJobFullyPaused(job("export", "reports", triggers));

        // then.
        expect(result).toBe(expected);
    });
});

describe("filterQuartzJobs", () => {
    it.each([
        ["dailyExport", true],
        ["DAILYEXPORTJOB", true],
        ["com.example", true],
        ["  daily  ", true],
        ["", true],
        ["reports", false],
        ["unrelated", false],
    ])("Filters by job and class names for search '%s'", (search, matches) => {
        // given.
        const jobs = [job("dailyExport", "reports")];

        // when.
        const result = filterQuartzJobs(jobs, search);

        // then.
        expect(result).toEqual(matches ? jobs : []);
    });
});

describe("groupQuartzJobs", () => {
    it("Groups the jobs by group, keeping their order", () => {
        // given.
        const export1 = job("export", "reports");
        const sync = job("sync", "sync");
        const export2 = job("ledger", "reports");

        // when.
        const result = groupQuartzJobs([export1, sync, export2]);

        // then.
        expect(Object.entries(result)).toEqual([
            ["reports", [export1, export2]],
            ["sync", [sync]],
        ]);
    });
});

describe("getQuartzJobExecutions", () => {
    it("Keeps only the executions of the job with the same name and group", () => {
        // given.
        const execution = (executionId: string, jobName: string, jobGroup: string): IQuartzJobExecution => ({
            executionId: executionId,
            jobName: jobName,
            jobGroup: jobGroup,
            triggerName: "trigger",
            triggerGroup: "DEFAULT",
            startedAt: "2026-11-30T10:41:03Z",
        });
        const own = execution("1", "export", "reports");
        const otherGroup = execution("2", "export", "sync");
        const otherName = execution("3", "ledger", "reports");

        // when.
        const result = getQuartzJobExecutions([own, otherGroup, otherName], job("export", "reports"));

        // then.
        expect(result).toEqual([own]);
    });
});

describe("getQuartzTriggerSchedule", () => {
    it("Describes a cron trigger by its expression", () => {
        // given.
        const cron = { ...trigger(EQuartzTriggerState.NORMAL), cronExpression: "0 0 2 * * ?" };

        // when.
        const result = getQuartzTriggerSchedule(cron, "en", t);

        // then.
        expect(result).toBe("At 02:00 AM");
    });

    it("Describes a repeating simple trigger by its interval", () => {
        // given.
        const simple = {
            ...trigger(EQuartzTriggerState.NORMAL),
            type: EQuartzTriggerType.SIMPLE,
            interval: 3600000,
            intervalUnit: "MILLISECOND",
            repeatCount: -1,
        };

        // when.
        const result = getQuartzTriggerSchedule(simple, "en", t);

        // then.
        expect(result).toBe('Quartz.every {"duration":"1 hr"}');
    });

    it("Describes a simple trigger without repeats as a single fire", () => {
        // given.
        const simple = {
            ...trigger(EQuartzTriggerState.NORMAL),
            type: EQuartzTriggerType.SIMPLE,
            interval: 0,
            intervalUnit: "MILLISECOND",
            repeatCount: 0,
        };

        // when.
        const result = getQuartzTriggerSchedule(simple, "en", t);

        // then.
        expect(result).toBe("Quartz.once");
    });

    it("Describes a calendar interval trigger in its own unit", () => {
        // given.
        const calendar = {
            ...trigger(EQuartzTriggerState.NORMAL),
            type: EQuartzTriggerType.CALENDAR_INTERVAL,
            interval: 1,
            intervalUnit: "MONTH",
        };

        // when.
        const result = getQuartzTriggerSchedule(calendar, "en", t);

        // then.
        expect(result).toBe('Quartz.every {"duration":"1 month"}');
    });

    it("Describes a daily time interval trigger with its window and days", () => {
        // given.
        const daily = {
            ...trigger(EQuartzTriggerState.NORMAL),
            type: EQuartzTriggerType.DAILY_TIME_INTERVAL,
            interval: 15,
            intervalUnit: "MINUTE",
            startTimeOfDay: "09:00",
            endTimeOfDay: "17:00",
            daysOfWeek: [2, 6],
        };

        // when.
        const result = getQuartzTriggerSchedule(daily, "en", t);

        // then.
        expect(result).toBe(
            'Quartz.dailyInterval {"duration":"15 minutes","from":"09:00","to":"17:00","days":"Mon, Fri"}',
        );
    });

    it("Does not describe a custom trigger", () => {
        // given.
        const custom = { ...trigger(EQuartzTriggerState.NORMAL), type: EQuartzTriggerType.CUSTOM };

        // when.
        const result = getQuartzTriggerSchedule(custom, "en", t);

        // then.
        expect(result).toBe("—");
    });
});

describe("getMisfireInstructionName", () => {
    it.each([
        [EQuartzMisfirePolicy.FIRE_ONCE_NOW, "MISFIRE_INSTRUCTION_FIRE_ONCE_NOW"],
        [EQuartzMisfirePolicy.SMART_POLICY, "MISFIRE_INSTRUCTION_SMART_POLICY"],
        [EQuartzMisfirePolicy.IGNORE_MISFIRES, "MISFIRE_INSTRUCTION_IGNORE_MISFIRE_POLICY"],
        [EQuartzMisfirePolicy.UNKNOWN, "UNKNOWN"],
    ])("Names the %s policy after its Quartz constant", (misfirePolicy, expected) => {
        // when.
        const result = getMisfireInstructionName(misfirePolicy);

        // then.
        expect(result).toBe(expected);
    });
});

describe("formatQuartzFireTime", () => {
    it("Shows a dash when there is no fire time", () => {
        // when.
        const result = formatQuartzFireTime(undefined, "en");

        // then.
        expect(result).toBe("—");
    });

    it("Shows the year only for a fire time outside the current year", () => {
        // when.
        const result = formatQuartzFireTime("2001-12-01T00:00:00Z", "en");

        // then.
        expect(result).toContain("2001");
    });
});

describe("getQuartzResultingJobData", () => {
    it("Marks stored, overridden and run-only values", () => {
        // given.
        const jobData = { target: "sftp://outbox", batchSize: "500", dateFrom: null };
        const parameters = { batchSize: "1000", dateTo: "2026-11-17" };

        // when.
        const result = getQuartzResultingJobData(jobData, parameters);

        // then.
        expect(result).toEqual([
            { key: "target", value: "sftp://outbox", source: "job" },
            { key: "batchSize", value: "1000", previousValue: "500", source: "overridden" },
            { key: "dateFrom", value: null, source: "job" },
            { key: "dateTo", value: "2026-11-17", source: "run" },
        ]);
    });
});

describe("getQuartzJobKey", () => {
    it("Distinguishes jobs whose group and name contain dots", () => {
        // when.
        const first = getQuartzJobKey(job("c", "a.b"));
        const second = getQuartzJobKey(job("b.c", "a"));

        // then.
        expect(first).not.toEqual(second);
    });
});

describe("selectQuartzJob", () => {
    const removedJob: IQuartzRemovedJob = {
        name: "weeklyDigest",
        group: "reports",
        className: "com.example.DigestJob",
        removedAt: "2026-11-12T10:00:00Z",
    };
    const jobs = [job("export", "reports"), job("ledger", "reports")];

    it.each([
        [getQuartzJobKey(jobs[1]), { job: jobs[1] }],
        [getQuartzJobKey(removedJob), { removedJob: removedJob }],
        [undefined, { job: jobs[0] }],
        [getQuartzJobKey(job("missing", "reports")), { job: jobs[0] }],
    ])("Selects the job with the key %s", (jobKey, expected) => {
        // when.
        const result = selectQuartzJob(jobs, [removedJob], jobKey);

        // then.
        expect(result).toEqual(expected);
    });
});
