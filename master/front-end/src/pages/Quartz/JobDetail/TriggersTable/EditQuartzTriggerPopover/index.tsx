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
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { EditTriggerPopover } from "@/components";
import { formatInterval, getCronDescription } from "@/helpers";
import { useAuthority } from "@/hooks";
import { EAuthorities, EQuartzTriggerType, type IQuartzTrigger } from "@/models";
import {
    modifyQuartzCronExpression,
    modifyQuartzInterval,
    validateQuartzCronExpression,
    validateQuartzSimpleTriggerInterval,
} from "@/services";

interface IProps {
    schedulerName: string;
    trigger: IQuartzTrigger;
    typeBadge: ReactNode;
    onChange: () => Promise<void>;
}

const CRON_TEXT_KEYS = {
    typeNote: "Quartz.editCronNote",
    fieldLabel: "Quartz.cronExpression",
    invalidError: "Quartz.editCronInvalidError",
    successMessage: "Quartz.cronExpressionChanged",
};

const INTERVAL_TEXT_KEYS = {
    typeNote: "Quartz.editIntervalNote",
    fieldLabel: "Quartz.intervalMillis",
    invalidError: "Quartz.editIntervalError",
    successMessage: "Quartz.intervalChanged",
};

const isIntervalValid = (value: string): boolean => /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value));

const getEditableValue = ({
    type,
    cronExpression,
    interval,
    intervalUnit,
    repeatCount,
}: IQuartzTrigger): string | undefined => {
    if (type === EQuartzTriggerType.CRON) {
        return cronExpression;
    }

    const editableInterval = type === EQuartzTriggerType.SIMPLE && intervalUnit === "MILLISECOND" && repeatCount === -1;

    return editableInterval && interval !== undefined ? String(interval) : undefined;
};

export const EditQuartzTriggerPopover = ({ schedulerName, trigger, typeBadge, onChange }: IProps) => {
    const quartzAccess = useAuthority(EAuthorities.QUARTZ_MODIFY);

    const { t, i18n } = useTranslation();
    const { instanceId } = useParams();

    const isCron = trigger.type === EQuartzTriggerType.CRON;
    const editableValue = getEditableValue(trigger);
    const textKeys = isCron ? CRON_TEXT_KEYS : INTERVAL_TEXT_KEYS;

    const validate = (value: string): boolean | Promise<boolean> => {
        if (isCron) {
            return validateQuartzCronExpression(instanceId!, value).then((response) => response.data.valid);
        }

        return (
            isIntervalValid(value) && validateQuartzSimpleTriggerInterval(Number(value)).then(({ data }) => data.valid)
        );
    };

    const describe = (value: string): string =>
        isCron
            ? getCronDescription(value, i18n.language, t)
            : t("Quartz.every", { duration: formatInterval(Number(value), i18n.language) });

    const applyTrigger = (value: string) => {
        const identity = {
            schedulerName: schedulerName,
            triggerName: trigger.name,
            triggerGroup: trigger.group,
        };
        return isCron
            ? modifyQuartzCronExpression(instanceId!, identity, value)
            : modifyQuartzInterval(instanceId!, identity, Number(value));
    };

    return (
        <EditTriggerPopover
            accessible={quartzAccess}
            disabled={editableValue === undefined}
            typeBadge={typeBadge}
            typeNote={t(textKeys.typeNote)}
            fieldLabel={t(textKeys.fieldLabel)}
            help={isCron ? t("Quartz.editCronHelp") : undefined}
            initialValue={editableValue ?? ""}
            validate={validate}
            describe={describe}
            invalidError={t(textKeys.invalidError)}
            successMessage={t(textKeys.successMessage)}
            onApply={applyTrigger}
            onChange={onChange}
        />
    );
};
