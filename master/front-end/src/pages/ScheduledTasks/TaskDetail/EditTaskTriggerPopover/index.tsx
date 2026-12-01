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
import { useParams } from "react-router";

import { EditTriggerPopover } from "@/components";
import { getCronDescription } from "@/helpers";
import { useAuthority } from "@/hooks";
import { EAuthorities, type TScheduledTaskItem, type TScheduledTaskType } from "@/models";
import { changeCronExpression, changeScheduledTaskInterval, checkCronExpressionValid } from "@/services";

import { TriggerTypeBadge } from "../TriggerTypeBadge";
import { getIntervalDescription } from "../getIntervalDescription";

interface IProps {
    item: TScheduledTaskItem;
    onChange: () => Promise<void>;
}

const TYPE_NOTE_KEY: Record<TScheduledTaskType, string> = {
    cron: "ScheduledTasks.editCronNote",
    fixedDelay: "ScheduledTasks.editDelayNote",
    fixedRate: "ScheduledTasks.editRateNote",
};

const isIntervalValid = (value: string): boolean => /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value));

export const EditTaskTriggerPopover = ({ item, onChange }: IProps) => {
    const scheduledTasksAccess = useAuthority(EAuthorities.SCHEDULED_TASKS_MODIFY);

    const { t, i18n } = useTranslation();
    const { instanceId } = useParams();

    const isCron = item.type === "cron";

    const validate = (value: string): boolean | Promise<boolean> =>
        isCron ? checkCronExpressionValid(value).then((response) => response.data.valid) : isIntervalValid(value);

    const describe = (value: string): string =>
        item.type === "cron"
            ? getCronDescription(value, i18n.language, t)
            : getIntervalDescription(item.type, Number(value), i18n.language, t);

    const applyTrigger = (value: string) =>
        item.type === "cron"
            ? changeCronExpression({ instanceId: instanceId!, newCronExpression: value, trigger: item.task.taskId })
            : changeScheduledTaskInterval({
                  instanceId: instanceId!,
                  interval: Number(value),
                  trigger: item.task.taskId,
              });

    return (
        <EditTriggerPopover
            accessible={scheduledTasksAccess}
            typeBadge={<TriggerTypeBadge type={item.type} />}
            typeNote={t(TYPE_NOTE_KEY[item.type])}
            fieldLabel={isCron ? t("ScheduledTasks.expression") : t("ScheduledTasks.interval")}
            help={isCron ? t("ScheduledTasks.editCronHelp") : undefined}
            initialValue={item.type === "cron" ? item.task.expression : String(item.task.interval)}
            validate={validate}
            describe={describe}
            invalidError={isCron ? t("ScheduledTasks.editCronInvalidError") : t("ScheduledTasks.editIntervalError")}
            successMessage={
                isCron
                    ? t("ScheduledTasks.cronExpressionChangeSuccess")
                    : t("ScheduledTasks.fixedTaskIntervalChangeSuccess")
            }
            onApply={applyTrigger}
            onChange={onChange}
        />
    );
};
