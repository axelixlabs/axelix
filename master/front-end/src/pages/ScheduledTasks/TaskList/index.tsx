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

import {
    HEALTHY_SUCCESS_RATE,
    SelectableList,
    SelectableListGroup,
    SelectableListItem,
    type TSelectableListItemStatus,
    getSuccessRateClass,
} from "@/components";
import { SCHEDULED_TASK_TYPE_LABEL_KEYS, isEmpty } from "@/helpers";
import type { IScheduledTask, IScheduledTasksResponseBody, TScheduledTaskType } from "@/models";

import shared from "../shared.module.css";

import styles from "./styles.module.css";

interface IProps {
    scheduledTasks: IScheduledTasksResponseBody;
    selectedTaskId?: string;
    onSelect: (taskId: string) => void;
    search: string;
    onSearchChange: (search: string) => void;
}

const TASK_TYPES = Object.keys(SCHEDULED_TASK_TYPE_LABEL_KEYS) as TScheduledTaskType[];

const getRoundedSuccessRate = ({ successRate }: IScheduledTask): number | null =>
    successRate === null ? null : Math.floor(successRate);

const getDotStatus = (task: IScheduledTask): TSelectableListItemStatus => {
    const successRate = getRoundedSuccessRate(task);

    if (!task.enabled) {
        return "off";
    }

    if (successRate === null) {
        return "empty";
    }

    return successRate >= HEALTHY_SUCCESS_RATE ? "ok" : "bad";
};

export const TaskList = ({ scheduledTasks, selectedTaskId, onSelect, search, onSearchChange }: IProps) => {
    const { t } = useTranslation();

    const getRateLabel = (task: IScheduledTask): string => {
        const successRate = getRoundedSuccessRate(task);

        if (!task.enabled) {
            return t("off");
        }

        return successRate === null ? "—" : `${successRate}%`;
    };

    return (
        <SelectableList
            title={t("Sider.scheduledTasks")}
            search={search}
            onSearchChange={onSearchChange}
            searchPlaceholder={t("ScheduledTasks.searchTasks")}
            isEmpty={isEmpty(scheduledTasks)}
        >
            {TASK_TYPES.map((type) => (
                <SelectableListGroup
                    key={type}
                    title={t(SCHEDULED_TASK_TYPE_LABEL_KEYS[type])}
                    count={scheduledTasks[type].length}
                >
                    {scheduledTasks[type].map((task) => (
                        <SelectableListItem
                            key={task.taskId}
                            status={getDotStatus(task)}
                            label={task.methodName}
                            description={
                                <span className={shared.Mono}>
                                    {task.className.slice(task.className.lastIndexOf(".") + 1)}
                                </span>
                            }
                            aside={
                                <span
                                    className={`${shared.Mono} ${styles.Rate} ${getSuccessRateClass(getRoundedSuccessRate(task), task.enabled)}`}
                                >
                                    {getRateLabel(task)}
                                </span>
                            }
                            tooltip={`${task.className}.${task.methodName}`}
                            selected={task.taskId === selectedTaskId}
                            onSelect={() => onSelect(task.taskId)}
                        />
                    ))}
                </SelectableListGroup>
            ))}
        </SelectableList>
    );
};
