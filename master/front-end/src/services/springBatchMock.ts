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
import {
    ESpringBatchJobType,
    ESpringBatchLaunchType,
    ESpringBatchParameterType,
    ESpringBatchStatus,
    ESpringBatchStepType,
    type ISpringBatchJob,
    type ISpringBatchJobExecution,
    type ISpringBatchJobExecutionRecord,
    type ISpringBatchJobHistoryResponseBody,
    type ISpringBatchJobParameter,
    type ISpringBatchJobsResponseBody,
    type ISpringBatchLaunchRequestBody,
    type ISpringBatchStep,
    type ISpringBatchStepExecution,
} from "@/models";

const runId = (value: number): ISpringBatchJobParameter => ({
    name: "run.id",
    type: ESpringBatchParameterType.LONG,
    value: String(value),
    identifying: true,
});

const date = (value: string): ISpringBatchJobParameter => ({
    name: "date",
    type: ESpringBatchParameterType.LOCAL_DATE,
    value: value,
    identifying: true,
});

const text = (name: string, value: string): ISpringBatchJobParameter => ({
    name: name,
    type: ESpringBatchParameterType.STRING,
    value: value,
    identifying: true,
});

const secondsAgo = (seconds: number): string => new Date(Date.now() - seconds * 1000).toISOString();

const runningExecution = (
    executionId: number,
    startedSecondsAgo: number,
    runningStepNames: string[],
    readCount: number,
    writeCount: number,
    updatedSecondsAgo: number,
): ISpringBatchJobExecution => ({
    executionId: executionId,
    status: ESpringBatchStatus.STARTED,
    startedAt: secondsAgo(startedSecondsAgo),
    runningStepNames: runningStepNames,
    progress: {
        readCount: readCount,
        writeCount: writeCount,
        skipCount: 0,
        lastUpdatedAt: secondsAgo(updatedSecondsAgo),
    },
});

const chunkStep = (name: string): ISpringBatchStep => ({
    name: name,
    type: ESpringBatchStepType.CHUNK,
    startLimit: null,
    allowStartIfComplete: false,
});

const taskletStep = (name: string): ISpringBatchStep => ({
    ...chunkStep(name),
    type: ESpringBatchStepType.TASKLET,
});

const twentySteps = (firstSteps: ISpringBatchStep[], lastStep: ISpringBatchStep): ISpringBatchStep[] => [
    ...firstSteps,
    ...Array.from({ length: 19 - firstSteps.length }, (_, index) => chunkStep(`processPartition${index + 1}Step`)),
    lastStep,
];

const SIMPLE_JOB = {
    className: "org.springframework.batch.core.job.SimpleJob",
    type: ESpringBatchJobType.SIMPLE,
    restartable: true,
    incrementer: "RunIdIncrementer",
    validator: null,
};

const FLOW_JOB = {
    ...SIMPLE_JOB,
    className: "org.springframework.batch.core.job.flow.FlowJob",
    type: ESpringBatchJobType.FLOW,
};

const jobs: ISpringBatchJob[] = [
    {
        ...SIMPLE_JOB,
        name: "dailySettlementJob",
        beanName: "settlementJob",
        successRate: 92,
        validator: "DefaultJobParametersValidator",
        steps: twentySteps(
            [
                chunkStep("loadTransactionsStep"),
                { ...chunkStep("settleStep"), startLimit: 3 },
                { ...taskletStep("notifyStep"), allowStartIfComplete: true },
                chunkStep("reconcileStep"),
                chunkStep("exportReportStep"),
            ],
            taskletStep("cleanupTempStep"),
        ),
        nextParameters: [
            date("2026-12-18"),
            runId(413),
            { name: "dryRun", type: ESpringBatchParameterType.BOOLEAN, value: "false", identifying: false },
        ],
        runningExecutions: [],
    },
    {
        ...SIMPLE_JOB,
        name: "customerReportJob",
        beanName: "customerReportJob",
        successRate: 100,
        restartable: false,
        incrementer: null,
        steps: [taskletStep("buildReportStep")],
        nextParameters: [text("week", "2026-W51")],
        runningExecutions: [],
    },
    {
        ...SIMPLE_JOB,
        name: "invoiceGenerationJob",
        beanName: "com.axelixlabs.playground.batch.InvoiceJobConfig",
        successRate: 100,
        steps: twentySteps([chunkStep("collectUsageStep")], chunkStep("renderInvoicesStep")),
        nextParameters: [runId(97)],
        runningExecutions: [],
    },
    {
        ...SIMPLE_JOB,
        name: "dataCleanupJob",
        beanName: "dataCleanupJob",
        successRate: 87,
        steps: [taskletStep("purgeExpiredSessionsStep")],
        nextParameters: [runId(532)],
        runningExecutions: [],
    },
    {
        ...FLOW_JOB,
        name: "importOrdersJob",
        beanName:
            "com.axelixlabs.playground.batch.OrderImportJobConfig$KafkaImportConfiguration$ImportOrdersJobConfiguration",
        successRate: 100,
        steps: [chunkStep("readOrdersStep"), chunkStep("enrichOrdersStep")],
        nextParameters: [runId(2918)],
        runningExecutions: [runningExecution(3105, 192, ["enrichOrdersStep"], 5400, 5200, 5)],
    },
    {
        ...FLOW_JOB,
        name: "paymentReconciliationJob",
        beanName: "org.springframework.boot.autoconfigure.batch.BatchAutoConfiguration$ReconciliationConfiguration",
        successRate: 96,
        steps: twentySteps(
            [taskletStep("fetchBankStatementsStep"), chunkStep("matchPaymentsStep")],
            chunkStep("reportMismatchesStep"),
        ),
        nextParameters: [runId(414)],
        runningExecutions: [
            runningExecution(413, 8, ["fetchBankStatementsStep"], 0, 0, 2),
            runningExecution(
                412,
                46,
                ["matchPaymentsStep", ...Array.from({ length: 17 }, (_, index) => `processPartition${index + 1}Step`)],
                4600,
                4580,
                3,
            ),
        ],
    },
    {
        ...FLOW_JOB,
        name: "userSyncJob",
        beanName: "userSyncJob",
        successRate: 93.75,
        steps: twentySteps([chunkStep("readLdapUsersStep")], chunkStep("updateProfilesStep")),
        nextParameters: [runId(77)],
        runningExecutions: [],
    },
    {
        ...FLOW_JOB,
        name: "archiveLogsJob",
        beanName: "archiveLogsJob",
        successRate: null,
        steps: [chunkStep("archiveStep")],
        nextParameters: [runId(1)],
        runningExecutions: [],
    },
    {
        ...SIMPLE_JOB,
        name: "ledgerExportJob",
        beanName: "ledgerExportJob",
        className: "com.axelixlabs.playground.batch.PartitionedExportJob",
        type: ESpringBatchJobType.OTHER,
        successRate: 100,
        steps: twentySteps([chunkStep("exportLedgerStep")], taskletStep("writeArchiveStep")),
        nextParameters: [runId(41)],
        runningExecutions: [],
    },
    {
        ...SIMPLE_JOB,
        name: "legacyMigrationJob",
        beanName: "legacyMigrationJob",
        className: "com.axelixlabs.playground.batch.LegacyMigrationJob",
        type: ESpringBatchJobType.OTHER,
        successRate: 50,
        incrementer: null,
        steps: [chunkStep("migrateCustomersStep")],
        nextParameters: [text("source", "crm-v1")],
        runningExecutions: [],
    },
    {
        ...SIMPLE_JOB,
        name: "customerTransactionsWarehouseSynchronizationJob",
        beanName: "customerTransactionsWarehouseSynchronizationJob",
        successRate: 100,
        steps: [chunkStep("synchronizeCustomerTransactionsWithRegionalDataWarehousePartitionsStep")],
        nextParameters: [runId(6)],
        runningExecutions: [
            runningExecution(
                5,
                266_400,
                ["synchronizeCustomerTransactionsWithRegionalDataWarehousePartitionsStep"],
                128_456_789_000,
                128_456_123_000,
                7200,
            ),
        ],
    },
];

const MINUTE = 60_000;
const DAY = 24 * 60 * MINUTE;

const INTERRUPTED = { errorType: "JobInterruptedException", errorMessage: "Stopped" };

const getStatus = (errorType?: string | null): ESpringBatchStatus => {
    if (!errorType) {
        return ESpringBatchStatus.COMPLETED;
    }

    return errorType === INTERRUPTED.errorType ? ESpringBatchStatus.STOPPED : ESpringBatchStatus.FAILED;
};

const getLaunchType = (executionId: number): ESpringBatchLaunchType =>
    executionId % 6 === 0 ? ESpringBatchLaunchType.MANUAL : ESpringBatchLaunchType.EXECUTE;

const splitEvenly = (total: number, parts: number, index: number): number =>
    Math.floor(total / parts) + (index < total % parts ? 1 : 0);

const withStepExecutions = (
    execution: Omit<ISpringBatchJobExecutionRecord, "stepExecutions">,
    steps: ISpringBatchStep[],
    firstStepName = steps[0].name,
): ISpringBatchJobExecutionRecord => {
    const { stepName, startedAt, durationMillis, itemCounts, success, errorType, attempt } = execution;
    const names = steps.map(({ name }) => name);
    const reachedSteps = steps.slice(names.indexOf(firstStepName), names.indexOf(stepName!) + 1);
    const chunkSteps = reachedSteps.filter(({ type }) => type === ESpringBatchStepType.CHUNK);
    const itemSteps = chunkSteps.length > 0 ? chunkSteps : reachedSteps;
    const stepDuration = Math.floor(durationMillis / reachedSteps.length);

    return {
        ...execution,
        stepExecutions: reachedSteps.map((step, index): ISpringBatchStepExecution => {
            const itemIndex = itemSteps.indexOf(step);
            const readCount = itemIndex < 0 ? 0 : splitEvenly(itemCounts.readCount, itemSteps.length, itemIndex);
            const skipCount = itemIndex === itemSteps.length - 1 ? itemCounts.skipCount : 0;
            const last = index === reachedSteps.length - 1;
            const status = getStatus(last ? errorType : null);

            return {
                name: step.name,
                startedAt: new Date(new Date(startedAt).getTime() + index * stepDuration).toISOString(),
                durationMillis: stepDuration,
                status: status,
                success: success || !last,
                exitCode: status,
                attempt: step.name === firstStepName ? attempt : 1,
                itemCounts: {
                    readCount: readCount,
                    writeCount: readCount - skipCount,
                    skipCount: skipCount,
                    filterCount: 0,
                    commitCount: splitEvenly(itemCounts.commitCount, reachedSteps.length, index),
                    rollbackCount: last ? itemCounts.rollbackCount : 0,
                },
            };
        }),
    };
};

const executionRecord = (
    executionId: number,
    startedAt: string,
    durationMillis: number,
    stepName: string,
    failure?: Pick<ISpringBatchJobExecutionRecord, "errorType" | "errorMessage">,
): ISpringBatchJobExecutionRecord => {
    const { steps, nextParameters } = jobs.find((job) => job.steps.some(({ name }) => name === stepName))!;
    const readCount = Math.round(durationMillis / 10);
    const skipCount = executionId % 5 === 0 ? 3 : 0;

    const status = getStatus(failure?.errorType);

    const execution = {
        executionId: executionId,
        status: status,
        type: getLaunchType(executionId),
        jobInstanceId: executionId,
        createdAt: new Date(new Date(startedAt).getTime() - 40 * (executionId % 4)).toISOString(),
        attempt: 1,
        attemptCount: 1,
        restartOf: null,
        stepCount: steps.length,
        failedStepCount: status === ESpringBatchStatus.FAILED ? 1 : 0,
        parameters: nextParameters.map((parameter) => {
            if (parameter.name === "run.id") {
                return runId(executionId);
            }

            return parameter.name === "date" ? date(startedAt.slice(0, 10)) : parameter;
        }),
        itemCounts: {
            readCount: readCount,
            writeCount: readCount - skipCount,
            skipCount: skipCount,
            filterCount: 0,
            commitCount: Math.ceil(readCount / 500),
            rollbackCount: failure ? 1 : 0,
        },
        startedAt: startedAt,
        instanceId: "boot-4-gradle-mvc",
        instanceName: "boot-4-gradle-mvc-5588ff8874-qqnzj",
        durationMillis: durationMillis,
        success: !failure,
        stepName: stepName,
        exitCode: status,
        errorType: failure?.errorType ?? null,
        errorMessage: failure?.errorMessage ?? null,
    };

    return withStepExecutions(execution, steps);
};

const finishedExecutions = (
    count: number,
    lastStartedAt: string,
    intervalMillis: number,
    averageSeconds: number,
    lastStepName: string,
    failures?: { indexes: number[]; stepName: string; errorType: string; errorMessage: string },
): ISpringBatchJobExecutionRecord[] =>
    Array.from({ length: count }, (_, index) => {
        const startedAt = new Date(new Date(lastStartedAt).getTime() - index * intervalMillis).toISOString();
        const durationMillis = Math.round(averageSeconds * (0.8 + ((index * 7) % 11) / 25)) * 1000;

        return failures?.indexes.includes(index)
            ? executionRecord(count - index, startedAt, durationMillis, failures.stepName, failures)
            : executionRecord(count - index, startedAt, durationMillis, lastStepName);
    });

const histories: Record<string, ISpringBatchJobExecutionRecord[]> = {
    settlementJob: finishedExecutions(138, "2026-12-18T03:12:00", DAY, 154, "cleanupTempStep", {
        indexes: [0, 4, 5, 12, 22, 40, 55, 70, 85, 100, 120],
        stepName: "settleStep",
        errorType: "DeadlockLoserDataAccessException",
        errorMessage: "Deadlock found when trying to get lock; try restarting transaction",
    }).map((execution, index, executions) => {
        if (index === 3) {
            const { executionId, jobInstanceId, startedAt, parameters, stepName } = executions[4];
            const restart = {
                ...execution,
                jobInstanceId: jobInstanceId,
                parameters: parameters,
                attempt: 2,
                attemptCount: 2,
                restartOf: { executionId: executionId, startedAt: startedAt },
            };

            return withStepExecutions(restart, jobs[0].steps, stepName!);
        }

        if (index === 4) {
            return { ...execution, attemptCount: 2 };
        }

        return index === 5
            ? withStepExecutions(
                  {
                      ...execution,
                      stepName: "notifyStep",
                      errorType: "SocketTimeoutException",
                      errorMessage: "Read timed out",
                  },
                  jobs[0].steps,
              )
            : execution;
    }),
    customerReportJob: finishedExecutions(30, "2026-12-18T13:30:00", 7 * DAY, 41, "buildReportStep").map(
        (execution, index) => (index === 2 ? { ...execution, exitCode: "NOOP" } : execution),
    ),
    "com.axelixlabs.playground.batch.InvoiceJobConfig": finishedExecutions(
        6,
        "2026-12-01T02:00:00",
        30 * DAY,
        614,
        "renderInvoicesStep",
    ),
    dataCleanupJob: finishedExecutions(31, "2026-12-18T15:00:00", 120 * MINUTE, 22, "purgeExpiredSessionsStep", {
        indexes: [1, 7, 16, 25],
        stepName: "purgeExpiredSessionsStep",
        errorType: "QueryTimeoutException",
        errorMessage: "Statement cancelled due to timeout",
    }),
    "com.axelixlabs.playground.batch.OrderImportJobConfig$KafkaImportConfiguration$ImportOrdersJobConfiguration":
        finishedExecutions(3104, "2026-12-18T15:37:00", 15 * MINUTE, 178, "enrichOrdersStep"),
    "org.springframework.boot.autoconfigure.batch.BatchAutoConfiguration$ReconciliationConfiguration":
        finishedExecutions(29, "2026-12-17T23:30:00", DAY, 95, "reportMismatchesStep", {
            indexes: [8],
            stepName: "fetchBankStatementsStep",
            errorType: "SocketTimeoutException",
            errorMessage: "Read timed out",
        }),
    userSyncJob: finishedExecutions(16, "2026-12-18T15:21:00", DAY, 261, "updateProfilesStep", {
        indexes: [0],
        stepName: "readLdapUsersStep",
        ...INTERRUPTED,
    }),
    archiveLogsJob: [],
    ledgerExportJob: finishedExecutions(5, "2026-12-21T01:00:00", 7 * DAY, 422, "writeArchiveStep"),
    legacyMigrationJob: finishedExecutions(2, "2026-12-09T11:20:00", 7 * DAY, 1000, "migrateCustomersStep", {
        indexes: [1],
        stepName: "migrateCustomersStep",
        errorType: "DataIntegrityViolationException",
        errorMessage: "Duplicate entry for key 'PRIMARY'",
    }),
    customerTransactionsWarehouseSynchronizationJob: finishedExecutions(
        4,
        "2026-12-14T02:00:00",
        7 * DAY,
        5400,
        "synchronizeCustomerTransactionsWithRegionalDataWarehousePartitionsStep",
    ),
};

export const getMockJobHistory = (beanName: string): ISpringBatchJobHistoryResponseBody => {
    const executions = histories[beanName];

    if (executions.length === 0) {
        return { summary: null, failuresByErrorType: [], executions: [] };
    }

    const durations = executions.map(({ durationMillis }) => durationMillis).sort((a, b) => a - b);
    const failedRuns = executions.filter(({ success }) => !success).length;
    const failures = executions.filter(({ success, errorType }) => !success && errorType !== INTERRUPTED.errorType);

    return {
        summary: {
            lastRunAt: executions[0].startedAt,
            totalRuns: executions.length,
            failedRuns: failedRuns,
            successRate: (100 * (executions.length - failedRuns)) / executions.length,
            averageDurationMillis: Math.round(durations.reduce((sum, value) => sum + value, 0) / durations.length),
            medianDurationMillis: durations[Math.floor(durations.length / 2)],
            p95DurationMillis: durations[Math.ceil(durations.length * 0.95) - 1],
            maxDurationMillis: durations[durations.length - 1],
        },
        failuresByErrorType: [...new Set(failures.map(({ errorType }) => errorType!))]
            .map((type) => {
                const typeFailures = failures.filter(({ errorType }) => errorType === type);
                const { stepName, errorMessage, startedAt } = typeFailures[0];

                return {
                    errorType: type,
                    count: typeFailures.length,
                    lastStepName: stepName,
                    lastErrorMessage: errorMessage,
                    lastOccurredAt: startedAt,
                };
            })
            .sort((a, b) => b.count - a.count),
        executions: [...executions],
    };
};

export const deleteMockJobHistory = (beanName: string): void => {
    const job = jobs.find((item) => item.beanName === beanName)!;

    histories[beanName] = [];
    job.successRate = null;
};

export const getMockJobs = (): ISpringBatchJobsResponseBody => structuredClone({ jobs: jobs });

export const launchMockJob = ({ beanName, parameters }: ISpringBatchLaunchRequestBody): void => {
    const job = jobs.find((item) => item.beanName === beanName)!;

    job.runningExecutions.unshift(runningExecution(Date.now(), 0, [job.steps[0].name], 0, 0, 0));
    job.nextParameters = parameters.map((parameter) =>
        parameter.name === "run.id" ? runId(Number(parameter.value) + 1) : parameter,
    );
};
