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

import {
    EQuartzMisfirePolicy,
    EQuartzTriggerState,
    EQuartzTriggerType,
    type IQuartzJob,
    type IQuartzScheduler,
    type IQuartzTrigger,
} from "@/models";

export interface IMockExecution {
    executionId: string;
    schedulerName: string;
    jobName: string;
    jobGroup: string;
    triggerName: string;
    triggerGroup: string;
    startedAt: string;
    finishesAt: string;
}

const at = (minutes: number): string => dayjs().add(minutes, "minute").second(0).millisecond(0).toISOString();

const cronTrigger = (
    name: string,
    cronExpression: string,
    state: EQuartzTriggerState,
    previousMinutes: number,
    nextMinutes: number,
): IQuartzTrigger => ({
    name: name,
    group: "DEFAULT",
    type: EQuartzTriggerType.CRON,
    state: state,
    misfirePolicy: EQuartzMisfirePolicy.FIRE_ONCE_NOW,
    previousFireTime: at(previousMinutes),
    nextFireTime: at(nextMinutes),
    cronExpression: cronExpression,
    timeZone: "Europe/Berlin",
});

const simpleTrigger = (
    name: string,
    interval: number,
    repeatCount: number,
    state: EQuartzTriggerState,
    misfirePolicy: EQuartzMisfirePolicy,
): IQuartzTrigger => ({
    name: name,
    group: "DEFAULT",
    type: EQuartzTriggerType.SIMPLE,
    state: state,
    misfirePolicy: misfirePolicy,
    previousFireTime: at(-Math.round(interval / 60000)),
    nextFireTime: state === EQuartzTriggerState.COMPLETE ? undefined : at(Math.round(interval / 60000)),
    interval: interval,
    repeatCount: repeatCount,
    intervalUnit: "MILLISECOND",
});

const job = (
    name: string,
    group: string,
    className: string,
    triggers: IQuartzTrigger[],
    flags: Partial<IQuartzJob> = {},
): IQuartzJob => ({
    name: name,
    group: group,
    className: className,
    concurrentExecutionDisallowed: false,
    requestsRecovery: false,
    durable: false,
    persistJobDataAfterExecution: false,
    triggers: triggers,
    ...flags,
});

export const createMockSchedulers = (): IQuartzScheduler[] => [
    {
        schedulerName: "mockBillingScheduler",
        schedulerInstanceId: "billing-service-7f9c6d4b8-2a1d",
        version: "2.5.0",
        schedulerClassName: "org.quartz.impl.StdScheduler",
        schedulerRemote: false,
        started: true,
        inStandbyMode: false,
        shutdown: false,
        startedAt: dayjs().subtract(3, "day").toISOString(),
        numberOfJobsExecuted: 18342,
        jobStoreClassName: "org.springframework.scheduling.quartz.LocalDataSourceJobStore",
        jobStoreSupportsPersistence: true,
        jobStoreClustered: true,
        threadPoolClassName: "org.quartz.simpl.SimpleThreadPool",
        threadPoolSize: 10,
    },
];

export const createMockJobs = (): Record<string, IQuartzJob[]> => ({
    mockBillingScheduler: [
        job(
            "dailyInvoiceExport",
            "reports",
            "com.acme.billing.reports.InvoiceExportJob",
            [
                cronTrigger("nightly", "0 0 2 * * ?", EQuartzTriggerState.BLOCKED, -500, 940),
                simpleTrigger(
                    "invoiceExportHourlyCatchUpForLateSettlementsTrigger",
                    3600000,
                    -1,
                    EQuartzTriggerState.PAUSED,
                    EQuartzMisfirePolicy.RESCHEDULE_NEXT_WITH_REMAINING_COUNT,
                ),
                cronTrigger("monthEnd", "0 30 23 L * ?", EQuartzTriggerState.NORMAL, -43000, 1300),
                cronTrigger("weekdayMorning", "0 15 7 ? * MON-FRI", EQuartzTriggerState.NORMAL, -200, 1240),
                simpleTrigger("oneTimeBackfill", 0, 0, EQuartzTriggerState.COMPLETE, EQuartzMisfirePolicy.FIRE_NOW),
            ],
            {
                description: "Exports yesterday's invoices to the accounting SFTP",
                concurrentExecutionDisallowed: true,
                requestsRecovery: true,
                durable: true,
            },
        ),
        job("monthlyLedger", "reports", "com.acme.billing.reports.LedgerJob", [
            cronTrigger("firstOfMonth", "0 0 4 1 * ?", EQuartzTriggerState.ERROR, -40000, 3000),
        ]),
        job(
            "taxSummary",
            "reports",
            "com.acme.billing.reports.TaxSummaryJob",
            [
                {
                    name: "quarterly",
                    group: "DEFAULT",
                    type: EQuartzTriggerType.CALENDAR_INTERVAL,
                    state: EQuartzTriggerState.NORMAL,
                    misfirePolicy: EQuartzMisfirePolicy.SMART_POLICY,
                    previousFireTime: at(-60000),
                    nextFireTime: at(70000),
                    interval: 3,
                    intervalUnit: "MONTH",
                    timeZone: "UTC",
                },
            ],
            { persistJobDataAfterExecution: true },
        ),
        job(
            "crmContacts",
            "sync",
            "com.acme.billing.sync.CrmContactsSyncJob",
            [
                simpleTrigger(
                    "everyFifteenMinutes",
                    900000,
                    -1,
                    EQuartzTriggerState.NORMAL,
                    EQuartzMisfirePolicy.RESCHEDULE_NEXT_WITH_REMAINING_COUNT,
                ),
            ],
            { concurrentExecutionDisallowed: true },
        ),
        job("inventorySync", "sync", "com.acme.billing.sync.InventorySyncJob", [
            {
                name: "businessHours",
                group: "DEFAULT",
                type: EQuartzTriggerType.DAILY_TIME_INTERVAL,
                state: EQuartzTriggerState.PAUSED,
                misfirePolicy: EQuartzMisfirePolicy.DO_NOTHING,
                previousFireTime: at(-1500),
                nextFireTime: at(30),
                interval: 30,
                intervalUnit: "MINUTE",
                daysOfWeek: [2, 3, 4, 5, 6],
                startTimeOfDay: "09:00:00",
                endTimeOfDay: "18:00:00",
            },
        ]),
        job("purgeTempFiles", "maintenance", "com.acme.platform.maintenance.PurgeTempFilesJob", [
            cronTrigger("hourly", "0 0 * * * ?", EQuartzTriggerState.NORMAL, -25, 35),
        ]),
        job("rebuildSearchIndex", "maintenance", "com.acme.platform.maintenance.SearchIndexJob", [], {
            durable: true,
            description: "Runs only on demand",
        }),
        job(
            "archiveExpiredCustomerSessionsAndRevokeStaleRefreshTokens",
            "maintenance",
            "com.acme.platform.security.sessions.cleanup.ExpiredCustomerSessionArchivingAndRefreshTokenRevocationJob",
            [
                {
                    ...cronTrigger("everyFiveMinutes", "0 0/5 * * * ?", EQuartzTriggerState.NORMAL, -3, 2),
                    misfirePolicy: EQuartzMisfirePolicy.UNKNOWN,
                },
            ],
            {
                description:
                    "Moves customer sessions that expired more than 30 days ago to the archive table and revokes refresh tokens that were not used since then",
            },
        ),
        job(
            "settlementReconciliation",
            "payments",
            "com.acme.billing.payments.SettlementReconciliationJob",
            [
                {
                    ...cronTrigger("usMarketClose", "0 30 16 ? * MON-FRI", EQuartzTriggerState.PAUSED, -2900, 600),
                    group: "payments",
                    timeZone: "America/New_York",
                },
                {
                    ...cronTrigger("euMarketClose", "0 0 18 ? * MON-FRI", EQuartzTriggerState.PAUSED, -3200, 300),
                    group: "payments",
                },
            ],
            { description: "Paused while the bank migrates its settlement API", requestsRecovery: true },
        ),
        job("chargeRetry", "payments", "com.acme.billing.payments.ChargeRetryJob", [
            {
                name: "dunningCalendar",
                group: "payments",
                type: EQuartzTriggerType.CUSTOM,
                state: EQuartzTriggerState.NONE,
                misfirePolicy: EQuartzMisfirePolicy.SMART_POLICY,
            },
        ]),
        job(
            "sendReminderEmails",
            "notifications",
            "com.acme.billing.notifications.ReminderEmailJob",
            [
                simpleTrigger(
                    "tenRetriesEveryFiveMinutes",
                    300000,
                    10,
                    EQuartzTriggerState.NORMAL,
                    EQuartzMisfirePolicy.IGNORE_MISFIRES,
                ),
            ],
            { concurrentExecutionDisallowed: true, persistJobDataAfterExecution: true },
        ),
    ],
});

export const createMockExecutions = (): IMockExecution[] => [
    {
        executionId: "NON_CLUSTERED1732960863001",
        schedulerName: "mockBillingScheduler",
        jobName: "dailyInvoiceExport",
        jobGroup: "reports",
        triggerName: "MT_manual_1",
        triggerGroup: "DEFAULT",
        startedAt: dayjs().subtract(48, "second").toISOString(),
        finishesAt: dayjs().add(20, "minute").toISOString(),
    },
    {
        executionId: "NON_CLUSTERED1732960863002",
        schedulerName: "mockBillingScheduler",
        jobName: "crmContacts",
        jobGroup: "sync",
        triggerName: "everyFifteenMinutes",
        triggerGroup: "DEFAULT",
        startedAt: dayjs().subtract(14, "minute").toISOString(),
        finishesAt: dayjs().add(30, "minute").toISOString(),
    },
    {
        executionId: "NON_CLUSTERED1732960863003",
        schedulerName: "mockBillingScheduler",
        jobName: "sendReminderEmails",
        jobGroup: "notifications",
        triggerName: "tenRetriesEveryFiveMinutes",
        triggerGroup: "DEFAULT",
        startedAt: dayjs().subtract(3, "hour").toISOString(),
        finishesAt: dayjs().add(1, "hour").toISOString(),
    },
];
