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

import { ExecutionsTable, MultiSelectFilter } from "@/components";
import { EQuartzLaunchType, type IQuartzJobExecutionRecord } from "@/models";

import { ExecutionCells } from "./ExecutionCells";
import styles from "./styles.module.css";

interface IProps {
    executions: IQuartzJobExecutionRecord[];
}

const PAGE_SIZE = 7;

const getTriggerKey = ({ launchType, triggerGroup, triggerName }: IQuartzJobExecutionRecord): string =>
    launchType === EQuartzLaunchType.MANUAL ? EQuartzLaunchType.MANUAL : JSON.stringify([triggerGroup, triggerName]);

export const JobExecutions = ({ executions }: IProps) => {
    const { t } = useTranslation();

    const [triggerKeys, setTriggerKeys] = useState<string[]>([]);
    const [launchTypes, setLaunchTypes] = useState<EQuartzLaunchType[]>([]);

    const triggers = [...new Map(executions.map((execution) => [getTriggerKey(execution), execution])).entries()];
    const triggerNames = triggers.map(([, { triggerName }]) => triggerName);

    const getTriggerLabel = ({ launchType, triggerGroup, triggerName }: IQuartzJobExecutionRecord): string => {
        if (launchType === EQuartzLaunchType.MANUAL) {
            return t("Quartz.runNowTrigger");
        }

        return triggerNames.filter((name) => name === triggerName).length > 1
            ? `${triggerGroup}.${triggerName}`
            : triggerName;
    };

    const triggerOptions = triggers.map(([value, execution]) => ({ value: value, label: getTriggerLabel(execution) }));

    const withLaunchType = executions.some(({ launchType }) => launchType !== undefined);

    const visibleExecutions = executions.filter(
        (execution) =>
            (triggerKeys.length === 0 || triggerKeys.includes(getTriggerKey(execution))) &&
            (launchTypes.length === 0 ||
                (execution.launchType !== undefined && launchTypes.includes(execution.launchType))),
    );

    return (
        <ExecutionsTable
            executions={visibleExecutions}
            getKey={(execution) => `${execution.startedAt}-${execution.instanceId}-${getTriggerKey(execution)}`}
            gridClassName={styles.Grid}
            fixedPageSize={PAGE_SIZE}
            filters={
                <>
                    <MultiSelectFilter
                        label={t("Quartz.trigger")}
                        allLabel={t("Quartz.allTriggers")}
                        options={triggerOptions}
                        selected={triggerKeys}
                        onChange={setTriggerKeys}
                        hideSelectedTags
                    />
                    {withLaunchType && (
                        <MultiSelectFilter
                            label={t("Quartz.type")}
                            allLabel={t("Quartz.allLaunchTypes")}
                            options={Object.values(EQuartzLaunchType).map((launchType) => ({
                                value: launchType,
                                label: t(`Quartz.launchType.${launchType}`),
                            }))}
                            selected={launchTypes}
                            onChange={setLaunchTypes}
                            hideSelectedTags
                        />
                    )}
                </>
            }
            columnHeaders={
                <>
                    <span>{t("Quartz.startedFinished")}</span>
                    <span>{t("ExecutionHistory.duration")}</span>
                    <span>{t("Quartz.type")}</span>
                    <span>{t("Quartz.trigger")}</span>
                    <span>{t("ExecutionHistory.instance")}</span>
                    <span>{t("ExecutionHistory.result")}</span>
                </>
            }
            renderCells={(execution) => <ExecutionCells execution={execution} />}
        />
    );
};
