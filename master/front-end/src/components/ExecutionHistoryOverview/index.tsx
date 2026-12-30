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
import type { IExecutionHistoryRecord, IExecutionHistorySummary } from "@/models";

import { DurationChart } from "./DurationChart";
import { ExecutionStats } from "./ExecutionStats";
import styles from "./styles.module.css";

interface IProps {
    summary: IExecutionHistorySummary | null;
    executions: IExecutionHistoryRecord[];
    enabled: boolean;
    durationHint: string;
    successLabel?: string;
}

export const ExecutionHistoryOverview = ({ summary, executions, enabled, durationHint, successLabel }: IProps) => (
    <div className={styles.Panel}>
        <ExecutionStats summary={summary} enabled={enabled} />
        {summary && <DurationChart executions={executions} durationHint={durationHint} successLabel={successLabel} />}
    </div>
);
