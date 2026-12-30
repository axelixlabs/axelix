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

import { StyledBadge, StyledTag } from "@/components";
import { formatDateTime, formatTransactionDuration } from "@/helpers";
import { ESpringBatchLaunchType, type ISpringBatchJobExecutionRecord } from "@/models";

import shared from "../../../../shared.module.css";
import { ExecutionStatus } from "../ExecutionStatus";
import styles from "../styles.module.css";

interface IProps {
    execution: ISpringBatchJobExecutionRecord;
}

const DEFAULT_EXIT_CODE = "COMPLETED";

const LAUNCH_TYPE_TAG_COLORS: Record<ESpringBatchLaunchType, string> = {
    [ESpringBatchLaunchType.MANUAL]: "blue",
    [ESpringBatchLaunchType.EXECUTE]: "default",
};

export const ExecutionCells = ({ execution }: IProps) => {
    const { t, i18n } = useTranslation();

    const { startedAt, durationMillis, type, instanceName, status, success, exitCode } = execution;
    const finishedAt = dayjs(startedAt).add(durationMillis, "millisecond").toISOString();

    return (
        <>
            <span className={`${styles.Mono} ${styles.Times}`}>
                <span>{formatDateTime(startedAt, i18n.language)}</span>
                <span className={styles.Muted}>{formatDateTime(finishedAt, i18n.language)}</span>
            </span>
            <span>
                <StyledBadge>{formatTransactionDuration(durationMillis)}</StyledBadge>
            </span>
            <span>
                <StyledTag color={LAUNCH_TYPE_TAG_COLORS[type]} className={shared.Chip}>
                    {t(`ExecutionHistory.launchTypes.${type}`)}
                </StyledTag>
            </span>
            <span className={`${styles.Mono} ${styles.Muted}`}>{instanceName}</span>
            <span>
                <ExecutionStatus status={status} />
                {success && exitCode !== DEFAULT_EXIT_CODE && (
                    <span className={`${styles.Mono} ${styles.ExitCode}`}>
                        {t("SpringBatch.exitCode", { code: exitCode })}
                    </span>
                )}
            </span>
        </>
    );
};
