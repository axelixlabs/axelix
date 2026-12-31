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
import { useTranslation } from "react-i18next";

import { formatDateTime, formatTransactionDuration } from "@/helpers";
import type { ISpringBatchStepExecution } from "@/models";

import { DetailFields } from "../../DetailFields";
import shared from "../../styles.module.css";
import styles from "../styles.module.css";

interface IProps {
    stepExecution: ISpringBatchStepExecution;
}

export const StepDetails = ({ stepExecution }: IProps) => {
    const { t, i18n } = useTranslation();

    const { startedAt, durationMillis, attempt, itemCounts } = stepExecution;
    const { commitCount, rollbackCount, filterCount } = itemCounts;

    const finishedAt = dayjs(startedAt).add(durationMillis, "millisecond").toISOString();

    return (
        <div className={`${shared.Sections} ${styles.StepInfo}`}>
            <DetailFields
                title={t("SpringBatch.execution")}
                fields={[
                    { label: t("ExecutionHistory.started"), value: formatDateTime(startedAt, i18n.language) },
                    { label: t("SpringBatch.finished"), value: formatDateTime(finishedAt, i18n.language) },
                    { label: t("ExecutionHistory.duration"), value: formatTransactionDuration(durationMillis) },
                    { label: t("SpringBatch.attempt"), value: attempt, highlighted: attempt > 1 },
                ]}
            />
            <DetailFields
                title={t("SpringBatch.items")}
                fields={[
                    { label: t("SpringBatch.commits"), value: commitCount.toLocaleString(i18n.language) },
                    {
                        label: t("SpringBatch.rollbacks"),
                        value: rollbackCount.toLocaleString(i18n.language),
                        highlighted: rollbackCount > 0,
                    },
                    { label: t("SpringBatch.filtered"), value: filterCount.toLocaleString(i18n.language) },
                ]}
            />
        </div>
    );
};
