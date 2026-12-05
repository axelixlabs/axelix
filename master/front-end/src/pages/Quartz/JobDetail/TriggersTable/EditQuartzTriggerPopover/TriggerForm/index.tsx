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
import { App, Button } from "antd";
import type { AxiosError } from "axios";
import { type ReactNode, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { TriggerField, TriggerPreview } from "@/components";
import { extractErrorCode, formatInterval, getCronDescription } from "@/helpers";
import { EQuartzTriggerType, type IErrorResponse, type IQuartzTrigger, StatelessRequest } from "@/models";
import {
    modifyQuartzCronExpression,
    modifyQuartzInterval,
    validateQuartzCronExpression,
    validateQuartzSimpleTriggerInterval,
} from "@/services";

import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    trigger: IQuartzTrigger;
    initialValue: string;
    onClose: () => void;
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

export const TriggerForm = ({ schedulerName, trigger, typeBadge, initialValue, onChange, onClose }: IProps) => {
    const { t, i18n } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();
    const isCron = trigger.type === EQuartzTriggerType.CRON;
    const textKeys = isCron ? CRON_TEXT_KEYS : INTERVAL_TEXT_KEYS;
    const [value, setValue] = useState(initialValue);
    const [isValid, setIsValid] = useState(true);
    const validationRequestId = useRef(0);
    const [updateRequest, setUpdateRequest] = useState(StatelessRequest.inactive());

    const normalizedValue = value.trim();

    const validate = async (value: string): Promise<boolean> => {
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

    const updateTrigger = (value: string) => {
        const identity = {
            schedulerName: schedulerName,
            triggerName: trigger.name,
            triggerGroup: trigger.group,
        };
        return isCron
            ? modifyQuartzCronExpression(instanceId!, identity, value)
            : modifyQuartzInterval(instanceId!, identity, Number(value));
    };

    const handleValueChange = (newValue: string): void => {
        if (newValue.trim() !== normalizedValue) {
            const requestId = ++validationRequestId.current;
            const isCurrentRequest = (): boolean => requestId === validationRequestId.current;
            setIsValid(false);
            validate(newValue.trim())
                .then((valid) => isCurrentRequest() && setIsValid(valid))
                .catch(() => isCurrentRequest() && setIsValid(false));
        }

        setValue(newValue);
    };

    const applyTrigger = (): void => {
        setUpdateRequest(StatelessRequest.loading());

        updateTrigger(normalizedValue)
            .then(() => {
                message.success(t(textKeys.successMessage));

                return onChange();
            })
            .then(onClose)
            .catch((error: AxiosError<IErrorResponse>) => {
                setUpdateRequest(StatelessRequest.error(extractErrorCode(error?.response?.data)));
            });
    };

    return (
        <div className={styles.Form}>
            <TriggerField
                typeBadge={typeBadge}
                typeNote={t(textKeys.typeNote)}
                label={t(textKeys.fieldLabel)}
                help={isCron ? t("Quartz.editCronHelp") : undefined}
                value={value}
                isValid={isValid}
                loading={updateRequest.loading}
                onChange={handleValueChange}
            />

            <TriggerPreview
                description={isValid ? describe(normalizedValue) : undefined}
                invalidError={t(textKeys.invalidError)}
            />

            <div className={styles.Footer}>
                <Button size="small" onClick={onClose}>
                    {t("cancel")}
                </Button>
                <Button
                    size="small"
                    type="primary"
                    disabled={!isValid || normalizedValue === initialValue}
                    loading={updateRequest.loading}
                    onClick={applyTrigger}
                >
                    {t("EditTrigger.applyTrigger")}
                </Button>
            </div>
        </div>
    );
};
