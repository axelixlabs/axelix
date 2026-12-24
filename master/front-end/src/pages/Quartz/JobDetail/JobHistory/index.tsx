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
    DeleteHistoryFooter,
    EmptyExecutionHistory,
    EmptyHandler,
    ExecutionHistoryOverview,
    FailuresByType,
    Loader,
} from "@/components";
import { fetchData } from "@/helpers";
import { useAuthority } from "@/hooks";
import { EAuthorities, type IQuartzJob, type IQuartzJobHistoryResponseBody, StatefulRequest } from "@/models";
import { deleteQuartzJobHistory, getQuartzJobHistory } from "@/services";

import { JobExecutions } from "./JobExecutions";

const DURATION_CHART_RUNS = 30;

interface IProps {
    schedulerName: string;
    job: Pick<IQuartzJob, "name" | "group" | "triggers">;
    enabled: boolean;
    onChange?: () => Promise<void>;
}

export const JobHistory = ({ schedulerName, job, enabled, onChange }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();
    const quartzAccess = useAuthority(EAuthorities.QUARTZ_MODIFY);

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

    const { summary, failuresByErrorType, executions } = history.response!;

    return (
        <>
            <ExecutionHistoryOverview
                summary={summary}
                executions={executions.slice(0, DURATION_CHART_RUNS)}
                enabled={enabled}
                durationHint={t("Quartz.durationHint")}
            />

            {summary ? (
                <>
                    <FailuresByType failures={failuresByErrorType} />
                    <JobExecutions executions={executions} />
                    <DeleteHistoryFooter
                        disabled={!quartzAccess}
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
