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
import { EQuartzLaunchType, type IQuartzJobExecutionRecord } from "@/models";

import { ExecutionCells } from "./ExecutionCells";
import styles from "./styles.module.css";

interface IProps {
    executions: IQuartzJobExecutionRecord[];
}

const getTriggerKey = ({ type: launchType, triggerGroup, triggerName }: IQuartzJobExecutionRecord): string =>
    launchType === EQuartzLaunchType.MANUAL ? EQuartzLaunchType.MANUAL : JSON.stringify([triggerGroup, triggerName]);

export const JobExecutions = ({ executions }: IProps) => {
    const { t } = useTranslation();

    const [page, setPage] = useState(1);
    const [filter, setFilter] = useState<TExecutionResultFilter>("all");
    const [triggerKeys, setTriggerKeys] = useState<string[]>([]);
    const [launchTypes, setLaunchTypes] = useState<EQuartzLaunchType[]>([]);

    const triggers = [...new Map(executions.map((execution) => [getTriggerKey(execution), execution])).entries()];
    const triggerNames = triggers.map(([, { triggerName }]) => triggerName);

    const getTriggerLabel = ({ type: launchType, triggerGroup, triggerName }: IQuartzJobExecutionRecord): string => {
        if (launchType === EQuartzLaunchType.MANUAL) {
            return t("Quartz.runNowTrigger");
        }

        return triggerNames.filter((name) => name === triggerName).length > 1
            ? `${triggerGroup}.${triggerName}`
            : triggerName;
    };

    const triggerOptions = triggers.map(([value, execution]) => ({ value: value, label: getTriggerLabel(execution) }));

    const filteredExecutions = executions.filter(
        (execution) =>
            (triggerKeys.length === 0 || triggerKeys.includes(getTriggerKey(execution))) &&
            (launchTypes.length === 0 || launchTypes.includes(execution.type)),
    );

    const failedExecutions = filteredExecutions.filter((execution) => !execution.success);
    const visibleExecutions = filter === "failed" ? failedExecutions : filteredExecutions;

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
                    <>
                        <MultiSelectFilter
                            label={t("Quartz.trigger")}
                            allLabel={t("Quartz.allTriggers")}
                            options={triggerOptions}
                            selected={triggerKeys}
                            onChange={(next) => {
                                setTriggerKeys(next);
                                setPage(1);
                            }}
                            hideSelectedTags
                        />
                        <MultiSelectFilter
                            label={t("ExecutionHistory.launchType")}
                            allLabel={t("Quartz.allLaunchTypes")}
                            options={Object.values(EQuartzLaunchType).map((launchType) => ({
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
                    </>
                }
            />
            <ExecutionsTable
                executions={visibleExecutions}
                page={page}
                onPageChange={setPage}
                columns={[
                    t("ExecutionHistory.startedFinished"),
                    t("ExecutionHistory.duration"),
                    t("ExecutionHistory.launchType"),
                    t("Quartz.trigger"),
                    t("ExecutionHistory.instance"),
                    t("ExecutionHistory.result"),
                ]}
                gridClassName={styles.Grid}
                renderCells={(execution) => <ExecutionCells execution={execution} />}
            />
        </div>
    );
};
