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

import { RunningExecutionBanners } from "@/components";
import { formatRelativeTime } from "@/helpers";
import { useNow } from "@/hooks";
import type { ISpringBatchCurrentStep, ISpringBatchJob } from "@/models";

interface IProps {
    job: ISpringBatchJob;
}

const formatCounts = ({ readCount, writeCount, skipCount }: ISpringBatchCurrentStep, language: string): string =>
    [readCount, writeCount, skipCount].map((count) => count.toLocaleString(language)).join(" / ");

export const RunningExecutions = ({ job }: IProps) => {
    const { t, i18n } = useTranslation();

    const now = useNow();

    return (
        <RunningExecutionBanners
            executions={job.runningExecutions.map(({ executionId, startedAt, status, currentStep }) => ({
                id: executionId,
                startedAt: startedAt,
                fields: [
                    {
                        label: t("SpringBatch.readWriteSkip"),
                        value: currentStep ? formatCounts(currentStep, i18n.language) : "—",
                    },
                    {
                        label: t("SpringBatch.lastUpdate"),
                        value: currentStep ? formatRelativeTime(currentStep.lastUpdatedAt, i18n.language, now) : "—",
                    },
                    { label: t("SpringBatch.status"), value: status, highlighted: true },
                ],
            }))}
        />
    );
};
