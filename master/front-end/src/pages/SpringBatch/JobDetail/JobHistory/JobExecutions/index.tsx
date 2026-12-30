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
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { ExecutionsHeader, ExecutionsTable, MultiSelectFilter, type TExecutionResultFilter } from "@/components";
import { ESpringBatchLaunchType, type ISpringBatchJobExecutionRecord } from "@/models";

import { ExecutionCells } from "./ExecutionCells";
import { ExecutionDetails } from "./ExecutionDetails";
import styles from "./styles.module.css";

interface IProps {
    executions: ISpringBatchJobExecutionRecord[];
}

export const JobExecutions = ({ executions }: IProps) => {
    const { t } = useTranslation();

    const [page, setPage] = useState(1);
    const [filter, setFilter] = useState<TExecutionResultFilter>("all");
    const [launchTypes, setLaunchTypes] = useState<ESpringBatchLaunchType[]>([]);

    const filteredExecutions = executions.filter(({ type }) => launchTypes.length === 0 || launchTypes.includes(type));
    const failedExecutions = filteredExecutions.filter(({ success }) => !success);

    return (
        <div className={styles.MainWrapper}>
            <ExecutionsHeader
                filter={filter}
                total={filteredExecutions.length}
                failed={failedExecutions.length}
                onFilterChange={(next) => {
                    setFilter(next);
                    setPage(1);
                }}
                filters={
                    <MultiSelectFilter
                        label={t("ExecutionHistory.launchType")}
                        allLabel={t("SpringBatch.allLaunchTypes")}
                        options={Object.values(ESpringBatchLaunchType).map((launchType) => ({
                            value: launchType,
                            label: t(`ExecutionHistory.launchTypes.${launchType}`),
                        }))}
                        selected={launchTypes}
                        onChange={(next) => {
                            setLaunchTypes(next);
                            setPage(1);
                        }}
                        hideSelectedTags
                    />
                }
            />
            <ExecutionsTable
                executions={filter === "failed" ? failedExecutions : filteredExecutions}
                page={page}
                onPageChange={setPage}
                columns={[
                    t("ExecutionHistory.startedFinished"),
                    t("ExecutionHistory.duration"),
                    t("ExecutionHistory.launchType"),
                    t("ExecutionHistory.instance"),
                    t("SpringBatch.status"),
                ]}
                gridClassName={styles.Grid}
                renderCells={(execution) => <ExecutionCells execution={execution} />}
                renderDetails={(execution) => <ExecutionDetails execution={execution} />}
            />
        </div>
    );
};
