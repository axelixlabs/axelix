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

import { formatTransactionDuration } from "@/helpers";
import type { IExecutionHistoryRecord } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    run: IExecutionHistoryRecord;
    launchType?: string;
    successLabel?: string;
}

export const ExecutionBarHint = ({ run, launchType, successLabel }: IProps) => {
    const { t } = useTranslation();

    return (
        <dl className={styles.Details}>
            <dt>{t("ExecutionHistory.when")}</dt>
            <dd>{dayjs(run.startedAt).format("DD.MM HH:mm:ss")}</dd>
            {launchType && (
                <>
                    <dt>{t("ExecutionHistory.launchType")}</dt>
                    <dd>{launchType}</dd>
                </>
            )}
            <dt>{t("ExecutionHistory.howLong")}</dt>
            <dd>{formatTransactionDuration(run.durationMillis)}</dd>
            <dt>{t("ExecutionHistory.result")}</dt>
            <dd>
                {run.success
                    ? (successLabel ?? t("ExecutionHistory.succeeded"))
                    : (run.errorType ?? t("ExecutionHistory.failed"))}
            </dd>
        </dl>
    );
};
