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

import { formatRelativeTime, formatTransactionDuration } from "@/helpers";

import styles from "./styles.module.css";
import { getSuccessRateClass } from "./successRate";
import successRateStyles from "./successRate.module.css";

interface ISummary {
    lastRunAt: string;
    failedRuns: number;
    successRate: number;
    averageDurationMillis: number;
    medianDurationMillis?: number;
    p95DurationMillis: number;
}

interface IProps {
    summary: ISummary | null;
    enabled: boolean;
    withMedian?: boolean;
    dark?: boolean;
}

interface IStat {
    labelKey: string;
    value?: string;
    valueClass?: string;
}

const STAT_LABEL_KEYS = {
    lastRun: "ExecutionHistory.statLastRun",
    success: "ExecutionHistory.statSuccess",
    failed: "ExecutionHistory.statFailed",
    avg: "ExecutionHistory.statAvg",
    median: "ExecutionHistory.statMedian",
    p95: "ExecutionHistory.statP95",
};

const formatOptionalDuration = (durationMillis?: number): string | undefined =>
    durationMillis === undefined ? undefined : formatTransactionDuration(durationMillis);

const getStats = (summary: ISummary, enabled: boolean, language: string): IStat[] => {
    const successRate = Math.floor(summary.successRate);

    return [
        { labelKey: STAT_LABEL_KEYS.lastRun, value: formatRelativeTime(summary.lastRunAt, language) },
        {
            labelKey: STAT_LABEL_KEYS.success,
            value: `${successRate}%`,
            valueClass: getSuccessRateClass(successRate, enabled),
        },
        {
            labelKey: STAT_LABEL_KEYS.failed,
            value: String(summary.failedRuns),
            valueClass: summary.failedRuns > 0 ? successRateStyles.RateBad : undefined,
        },
        { labelKey: STAT_LABEL_KEYS.avg, value: formatTransactionDuration(summary.averageDurationMillis) },
        { labelKey: STAT_LABEL_KEYS.median, value: formatOptionalDuration(summary.medianDurationMillis) },
        { labelKey: STAT_LABEL_KEYS.p95, value: formatTransactionDuration(summary.p95DurationMillis) },
    ];
};

const EMPTY_STATS: IStat[] = Object.values(STAT_LABEL_KEYS).map((labelKey) => ({ labelKey }));

export const ExecutionStats = ({ summary, enabled, withMedian, dark }: IProps) => {
    const { t, i18n } = useTranslation();

    const stats = (summary ? getStats(summary, enabled, i18n.language) : EMPTY_STATS).filter(
        ({ labelKey }) => withMedian || labelKey !== STAT_LABEL_KEYS.median,
    );

    return (
        <div
            className={`${styles.Stats} ${withMedian ? styles.StatsWithMedian : ""} ${dark ? `${styles.Dark} ${successRateStyles.Dark}` : ""}`}
        >
            {stats.map(({ labelKey, value, valueClass }) => (
                <div className={styles.Stat} key={labelKey}>
                    <span className={styles.StatLabel}>{t(labelKey)}</span>
                    <span
                        className={`${styles.Mono} ${styles.StatValue} ${value ? (valueClass ?? "") : styles.StatValueMuted}`}
                    >
                        {value ?? "—"}
                    </span>
                </div>
            ))}
        </div>
    );
};
