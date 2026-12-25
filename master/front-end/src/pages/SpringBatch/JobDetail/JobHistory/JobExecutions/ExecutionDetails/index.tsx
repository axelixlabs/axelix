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
import { Progress, Tabs } from "antd";
import dayjs from "dayjs";
import { useTranslation } from "react-i18next";

import { formatDateTime, formatTransactionDuration } from "@/helpers";
import type { ISpringBatchJobExecutionRecord } from "@/models";

import { DetailFields } from "./DetailFields";
import styles from "./styles.module.css";

interface IProps {
    execution: ISpringBatchJobExecutionRecord;
}

export const ExecutionDetails = ({ execution }: IProps) => {
    const { t, i18n } = useTranslation();

    const {
        executionId,
        jobInstanceId,
        createdAt,
        startedAt,
        attempt,
        attemptCount,
        restartOf,
        stepCount,
        failedStepCount,
        parameters,
        itemCounts,
    } = execution;
    const { readCount, writeCount, skipCount, filterCount, commitCount, rollbackCount } = itemCounts;

    const formatCount = (count: number): string => count.toLocaleString(i18n.language);

    const executionFields = [
        {
            label: t("SpringBatch.steps"),
            value: (
                <span className={styles.Steps}>
                    {t("SpringBatch.failedSteps", { count: failedStepCount })}
                    <Progress
                        className={styles.StepsBar}
                        percent={(100 * failedStepCount) / Math.max(1, stepCount)}
                        showInfo={false}
                        size="small"
                        strokeColor="var(--axelix-red-500)"
                    />
                    <span className={styles.Secondary}>{t("SpringBatch.ofSteps", { count: stepCount })}</span>
                </span>
            ),
        },
        { label: t("SpringBatch.executionId"), value: `#${executionId}` },
        { label: t("SpringBatch.jobInstanceId"), value: `#${jobInstanceId}` },
        {
            label: t("SpringBatch.attempt"),
            value: t("SpringBatch.attemptOf", { attempt: attempt, total: attemptCount }),
            highlighted: attemptCount > 1,
        },
        { label: t("SpringBatch.queued"), value: formatTransactionDuration(dayjs(startedAt).diff(createdAt)) },
    ];

    if (restartOf) {
        executionFields.push({
            label: t("SpringBatch.restartOf"),
            value: `#${restartOf.executionId} (${formatDateTime(restartOf.startedAt, i18n.language)})`,
            highlighted: true,
        });
    }

    const itemFields = [
        { label: t("SpringBatch.read"), value: formatCount(readCount) },
        { label: t("SpringBatch.written"), value: formatCount(writeCount) },
        { label: t("SpringBatch.skipped"), value: formatCount(skipCount), highlighted: skipCount > 0 },
        { label: t("SpringBatch.filtered"), value: formatCount(filterCount) },
        { label: t("SpringBatch.commits"), value: formatCount(commitCount) },
        { label: t("SpringBatch.rollbacks"), value: formatCount(rollbackCount), highlighted: rollbackCount > 0 },
    ];

    const parameterFields = parameters.map(({ name, value, type, identifying }) => ({
        label: <span className={styles.ParameterName}>{name}</span>,
        value: (
            <>
                {value}{" "}
                <span className={styles.Secondary}>
                    {identifying ? `${type} · ${t("SpringBatch.identifyingParameter")}` : type}
                </span>
            </>
        ),
    }));

    return (
        <div className={styles.MainWrapper}>
            <Tabs
                size="small"
                classNames={{ body: styles.TabBody }}
                items={[
                    {
                        key: "execution",
                        label: t("SpringBatch.execution"),
                        children: <DetailFields fields={executionFields} />,
                    },
                    {
                        key: "items",
                        label: t("SpringBatch.items"),
                        children: <DetailFields fields={itemFields} />,
                    },
                    {
                        key: "parameters",
                        label: t("SpringBatch.jobParameters"),
                        children:
                            parameters.length > 0 ? (
                                <DetailFields fields={parameterFields} />
                            ) : (
                                t("SpringBatch.noParameters")
                            ),
                    },
                ]}
            />
        </div>
    );
};
