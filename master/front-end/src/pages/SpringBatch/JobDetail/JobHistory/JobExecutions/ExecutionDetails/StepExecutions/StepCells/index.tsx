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
import { useTranslation } from "react-i18next";

import { StyledBadge } from "@/components";
import { formatItemCounts, formatTransactionDuration } from "@/helpers";
import type { ISpringBatchStepExecution } from "@/models";

import { ExecutionStatus } from "../../../ExecutionStatus";
import styles from "../styles.module.css";

interface IProps {
    stepExecution: ISpringBatchStepExecution;
}

export const StepCells = ({ stepExecution }: IProps) => {
    const { i18n } = useTranslation();

    const { name, durationMillis, itemCounts, exitCode, status } = stepExecution;

    return (
        <>
            <span className={`${styles.Mono} ${styles.Name}`}>{name}</span>
            <span>
                <StyledBadge>{formatTransactionDuration(durationMillis)}</StyledBadge>
            </span>
            <span className={styles.Mono}>{formatItemCounts(itemCounts, i18n.language)}</span>
            <span>
                <ExecutionStatus status={exitCode} />
            </span>
            <span>
                <ExecutionStatus status={status} />
            </span>
        </>
    );
};
