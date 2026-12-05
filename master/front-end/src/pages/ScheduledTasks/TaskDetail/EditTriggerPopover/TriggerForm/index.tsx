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
import { useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { TriggerField, TriggerPreview } from "@/components";
import { extractErrorCode, getCronDescription } from "@/helpers";
import { type IErrorResponse, StatelessRequest, type TScheduledTaskItem, type TScheduledTaskType } from "@/models";
import { changeCronExpression, changeScheduledTaskInterval, checkCronExpressionValid } from "@/services";

import { TriggerTypeBadge } from "../../TriggerTypeBadge";
import { getIntervalDescription } from "../../getIntervalDescription";

import styles from "./styles.module.css";

interface IProps {
    item: TScheduledTaskItem;
    onChange: () => Promise<void>;
    onClose: () => void;
}

const TYPE_NOTE_KEY: Record<TScheduledTaskType, string> = {
    cron: "ScheduledTasks.editCronNote",
    fixedDelay: "ScheduledTasks.editDelayNote",
    fixedRate: "ScheduledTasks.editRateNote",
};

const isIntervalValid = (value: string): boolean => /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value));

const updateTrigger = (item: TScheduledTaskItem, instanceId: string, value: string) =>
    item.type === "cron"
        ? changeCronExpression({ instanceId, newCronExpression: value, trigger: item.task.taskId })
        : changeScheduledTaskInterval({ instanceId, interval: Number(value), trigger: item.task.taskId });

export const TriggerForm = ({ item, onChange, onClose }: IProps) => {
    const { t, i18n } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();

    const isCron = item.type === "cron";
    const currentValue = item.type === "cron" ? item.task.expression : String(item.task.interval);

    const [value, setValue] = useState(currentValue);
    const [isCronValid, setIsCronValid] = useState(true);
    const validationRequestId = useRef(0);
    const [updateRequest, setUpdateRequest] = useState(StatelessRequest.inactive());

    const normalizedValue = value.trim();
    const isValid = isCron ? isCronValid : isIntervalValid(normalizedValue);

    const describe = (): string =>
        item.type === "cron"
            ? getCronDescription(normalizedValue, i18n.language, t)
            : getIntervalDescription(item.type, Number(normalizedValue), i18n.language, t);

    const handleValueChange = (newValue: string): void => {
        if (isCron && newValue.trim() !== normalizedValue) {
            const requestId = ++validationRequestId.current;
            setIsCronValid(false);

            checkCronExpressionValid(newValue.trim())
                .then((response) => {
                    if (requestId === validationRequestId.current) {
                        setIsCronValid(response.data.valid);
                    }
                })
                .catch(() => {
                    if (requestId === validationRequestId.current) {
                        setIsCronValid(false);
                    }
                });
        }

        setValue(newValue);
    };

    const applyTrigger = (): void => {
        setUpdateRequest(StatelessRequest.loading());

        updateTrigger(item, instanceId!, normalizedValue)
            .then(() => {
                message.success(
                    isCron
                        ? t("ScheduledTasks.cronExpressionChangeSuccess")
                        : t("ScheduledTasks.fixedTaskIntervalChangeSuccess"),
                );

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
                typeBadge={<TriggerTypeBadge type={item.type} />}
                typeNote={t(TYPE_NOTE_KEY[item.type])}
                label={isCron ? t("ScheduledTasks.expression") : t("ScheduledTasks.interval")}
                help={isCron ? t("ScheduledTasks.editCronHelp") : undefined}
                value={value}
                isValid={isValid}
                loading={updateRequest.loading}
                onChange={handleValueChange}
            />

            <TriggerPreview
                description={isValid ? describe() : undefined}
                invalidError={t(isCron ? "ScheduledTasks.editCronInvalidError" : "ScheduledTasks.editIntervalError")}
            />

            <div className={styles.Footer}>
                <Button size="small" onClick={onClose}>
                    {t("cancel")}
                </Button>
                <Button
                    size="small"
                    type="primary"
                    disabled={!isValid || normalizedValue === currentValue}
                    loading={updateRequest.loading}
                    onClick={applyTrigger}
                >
                    {t("EditTrigger.applyTrigger")}
                </Button>
            </div>
        </div>
    );
};
