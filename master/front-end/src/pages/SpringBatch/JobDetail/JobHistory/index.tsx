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
import { type ISpringBatchJob, type ISpringBatchJobHistoryResponseBody, StatefulRequest } from "@/models";
import { deleteSpringBatchJobHistory, getSpringBatchJobHistory } from "@/services";

import { JobExecutions } from "./JobExecutions";

const DURATION_CHART_RUNS = 30;

interface IProps {
    job: ISpringBatchJob;
    onChange: () => Promise<void>;
}

export const JobHistory = ({ job, onChange }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();

    const [history, setHistory] = useState(StatefulRequest.loading<ISpringBatchJobHistoryResponseBody>());

    const loadHistory = (): Promise<void> =>
        fetchData(setHistory, () => getSpringBatchJobHistory(instanceId!, job.beanName));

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

    const failures = failuresByErrorType.map(({ lastStepName, lastErrorMessage, ...failure }) => ({
        ...failure,
        lastErrorMessage: [lastStepName && t("SpringBatch.inStep", { step: lastStepName }), lastErrorMessage]
            .filter(Boolean)
            .join(" · "),
    }));

    return (
        <>
            <ExecutionHistoryOverview
                summary={summary}
                executions={executions.slice(0, DURATION_CHART_RUNS)}
                enabled
                durationHint={t("SpringBatch.durationHint")}
                successLabel={t("SpringBatch.completed")}
            />
            {summary ? (
                <>
                    <FailuresByType failures={failures} />
                    <JobExecutions executions={executions} />
                    <DeleteHistoryFooter
                        onDelete={() => deleteSpringBatchJobHistory(instanceId!, job.beanName)}
                        onDeleted={() => Promise.all([loadHistory(), onChange()])}
                    />
                </>
            ) : (
                <EmptyExecutionHistory
                    title={t("SpringBatch.noExecutionsTitle")}
                    description={t("SpringBatch.noExecutionsDescription", { job: job.name })}
                />
            )}
        </>
    );
};
