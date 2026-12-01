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

import {
    HEALTHY_SUCCESS_RATE,
    SelectableListItem,
    type TSelectableListItemStatus,
    getSuccessRateClass,
} from "@/components";
import { getPausedTriggersCount, getQuartzJobSuccessRate, getSimpleClassName, isQuartzJobFullyPaused } from "@/helpers";
import type { IQuartzJob, IQuartzJobExecution, IQuartzJobsSuccessRatesResponseBody } from "@/models";

import shared from "../../shared.module.css";
import styles from "../styles.module.css";

import { RunningDuration } from "./RunningDuration";

interface IProps {
    job: IQuartzJob;
    successRates: IQuartzJobsSuccessRatesResponseBody | null;
    execution?: IQuartzJobExecution;
    selected: boolean;
    onSelect: () => void;
}

const getDotStatus = (successRate: number | null, fullyPaused: boolean): TSelectableListItemStatus => {
    if (fullyPaused) {
        return "off";
    }

    if (successRate === null) {
        return "empty";
    }

    return successRate >= HEALTHY_SUCCESS_RATE ? "ok" : "bad";
};

export const JobListItem = ({ job, successRates, execution, selected, onSelect }: IProps) => {
    const { t } = useTranslation();

    const pausedCount = getPausedTriggersCount(job);
    const isFullyPaused = isQuartzJobFullyPaused(job);
    const successRate = getQuartzJobSuccessRate(successRates, job);
    const triggersCount = t("Quartz.triggersCount", { count: job.triggers.length });

    const description = execution ? (
        <span className={`${styles.Mono} ${styles.ClassName}`}>
            {t("Quartz.startedAt", { time: dayjs(execution.startedAt).format("HH:mm:ss") })}
        </span>
    ) : (
        <span className={`${styles.Mono} ${styles.ClassName}`}>{getSimpleClassName(job.className)}</span>
    );

    return (
        <SelectableListItem
            status={execution ? "ok" : getDotStatus(successRate, isFullyPaused)}
            label={
                <span className={styles.JobLabel}>
                    <span className={`${styles.Mono} ${styles.JobName}`}>{job.name}</span>
                    <span className={styles.TriggersCount} title={triggersCount} aria-label={triggersCount}>
                        · {job.triggers.length}
                    </span>
                </span>
            }
            description={description}
            aside={
                execution ? (
                    <RunningDuration startedAt={execution.startedAt} />
                ) : (
                    <span className={styles.Aside}>
                        <span
                            className={`${styles.Mono} ${styles.Rate} ${getSuccessRateClass(successRate, !isFullyPaused)}`}
                        >
                            {successRate === null ? "—" : `${successRate}%`}
                        </span>
                        {pausedCount > 0 && (
                            <span className={shared.Badge}>
                                {isFullyPaused
                                    ? t("Quartz.paused")
                                    : t("Quartz.partiallyPaused", { paused: pausedCount, total: job.triggers.length })}
                            </span>
                        )}
                    </span>
                )
            }
            tooltip={job.className}
            selected={selected}
            onSelect={onSelect}
        />
    );
};
