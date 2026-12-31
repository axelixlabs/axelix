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
import { ESpringBatchStatus } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    status: string;
}

const STATUS_CLASS_NAMES: Partial<Record<string, string>> = {
    [ESpringBatchStatus.COMPLETED]: styles.Success,
    [ESpringBatchStatus.STARTING]: styles.Active,
    [ESpringBatchStatus.STARTED]: styles.Active,
    [ESpringBatchStatus.STOPPING]: styles.Warning,
    [ESpringBatchStatus.STOPPED]: styles.Warning,
    [ESpringBatchStatus.FAILED]: styles.Error,
    [ESpringBatchStatus.ABANDONED]: styles.Error,
    [ESpringBatchStatus.UNKNOWN]: styles.Neutral,
    EXECUTING: styles.Active,
    NOOP: styles.Neutral,
};

export const ExecutionStatus = ({ status }: IProps) => {
    const className = STATUS_CLASS_NAMES[status];

    return (
        <span className={`${styles.Status} ${className ?? styles.Neutral}`}>
            {className ? status.charAt(0) + status.slice(1).toLowerCase() : status}
        </span>
    );
};
