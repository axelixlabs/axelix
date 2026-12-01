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

import { ExecutionResult, StyledTag } from "@/components";
import { formatQuartzExecutionTime, formatTransactionDuration } from "@/helpers";
import { EQuartzLaunchType, type IQuartzJobExecutionRecord } from "@/models";

import shared from "../../../../shared.module.css";
import styles from "../styles.module.css";

interface IProps {
    execution: IQuartzJobExecutionRecord;
}

const LAUNCH_TYPE_TAG_COLORS: Record<EQuartzLaunchType, string> = {
    [EQuartzLaunchType.SCHEDULED]: "default",
    [EQuartzLaunchType.MANUAL]: "blue",
    [EQuartzLaunchType.RECOVERY]: "orange",
    [EQuartzLaunchType.RETRY]: "purple",
};

export const ExecutionCells = ({ execution }: IProps) => {
    const { t, i18n } = useTranslation();

    const finishedAt = dayjs(execution.startedAt).add(execution.durationMillis, "millisecond").toISOString();
    const parameters = Object.entries(execution.parameters ?? {});

    return (
        <>
            <span className={`${styles.Mono} ${styles.Times}`}>
                <span>{formatQuartzExecutionTime(execution.startedAt, i18n.language)}</span>
                <span className={styles.Muted}>{formatQuartzExecutionTime(finishedAt, i18n.language)}</span>
            </span>
            <span>
                <span className={shared.Badge}>{formatTransactionDuration(execution.durationMillis)}</span>
            </span>
            <span>
                {execution.launchType ? (
                    <StyledTag color={LAUNCH_TYPE_TAG_COLORS[execution.launchType]} className={shared.Chip}>
                        {t(`Quartz.launchType.${execution.launchType}`)}
                    </StyledTag>
                ) : (
                    <span className={styles.Muted}>—</span>
                )}
            </span>
            {execution.launchType === EQuartzLaunchType.MANUAL ? (
                <span className={styles.Trigger}>
                    <span className={styles.Muted}>{t("Quartz.runNowTrigger")}</span>
                    {parameters.length > 0 && (
                        <span
                            className={styles.Parameters}
                            title={parameters.map(([key, value]) => `${key} = ${value}`).join(" · ")}
                        >
                            <StyledTag color="blue" className={shared.Chip}>
                                {t("Quartz.parametersCount", { count: parameters.length })}
                            </StyledTag>
                        </span>
                    )}
                </span>
            ) : (
                <span className={shared.TriggerTitle}>
                    <span className={`${styles.Mono} ${styles.TriggerName}`}>{execution.triggerName}</span>
                    <span className={shared.TriggerGroup}>{execution.triggerGroup}</span>
                </span>
            )}
            <span className={`${styles.Mono} ${styles.Muted} ${styles.Instance}`}>{execution.instanceName}</span>
            <ExecutionResult
                success={execution.success}
                errorType={execution.errorType}
                errorMessage={execution.errorMessage}
            />
        </>
    );
};
