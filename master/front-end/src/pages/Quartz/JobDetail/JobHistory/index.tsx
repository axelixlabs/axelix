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
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import {
    DurationChart,
    EmptyExecutionHistory,
    EmptyHandler,
    ExecutionStats,
    FailuresByType,
    Loader,
} from "@/components";
import { fetchData } from "@/helpers";
import { type IQuartzJob, type IQuartzJobHistoryResponseBody, StatefulRequest } from "@/models";
import { deleteQuartzJobHistory, getQuartzJobHistory } from "@/services";

import { HistoryFooter } from "./HistoryFooter";
import { JobExecutions } from "./JobExecutions";
import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    job: Pick<IQuartzJob, "name" | "group" | "triggers">;
    enabled: boolean;
    onChange?: () => Promise<void>;
}

export const JobHistory = ({ schedulerName, job, enabled, onChange }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();

    const [history, setHistory] = useState(StatefulRequest.loading<IQuartzJobHistoryResponseBody>());

    const loadHistory = (): Promise<void> =>
        fetchData(setHistory, () => getQuartzJobHistory(instanceId!, schedulerName, job));

    useEffect(() => {
        loadHistory();
    }, []);

    if (history.loading) {
        return <Loader />;
    }

    if (history.error) {
        return <EmptyHandler isEmpty />;
    }

    const { summary, failuresByErrorType, executions, retentionDays } = history.response!;

    return (
        <>
            <div className={styles.Panel}>
                <ExecutionStats
                    summary={summary}
                    enabled={enabled}
                    withMedian={summary?.medianDurationMillis !== undefined}
                    dark
                />
                {summary && (
                    <DurationChart
                        executions={executions}
                        hint={t("Quartz.durationHint")}
                        renderBarHintExtra={({ launchType }) =>
                            launchType && <div>{t(`Quartz.launchType.${launchType}`)}</div>
                        }
                        withLegend
                        dark
                    />
                )}
            </div>

            {summary ? (
                <>
                    <FailuresByType failures={failuresByErrorType} />
                    <JobExecutions executions={executions} />
                    <HistoryFooter
                        retentionDays={retentionDays}
                        onDelete={() => deleteQuartzJobHistory(instanceId!, schedulerName, job)}
                        onDeleted={() => Promise.all([loadHistory(), onChange?.()])}
                    />
                </>
            ) : (
                <EmptyExecutionHistory
                    title={t("Quartz.noHistoryTitle")}
                    description={t("Quartz.noHistoryDescription")}
                />
            )}
        </>
    );
};
