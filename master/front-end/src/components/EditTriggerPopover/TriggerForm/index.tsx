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

import { extractErrorCode } from "@/helpers";
import { type IErrorResponse, StatelessRequest } from "@/models";

import { TriggerField } from "./TriggerField";
import { TriggerPreview } from "./TriggerPreview";
import styles from "./styles.module.css";

export interface ITriggerFormConfig {
    typeBadge: ReactNode;
    typeNote: string;
    fieldLabel: string;
    help?: string;
    initialValue: string;
    validate: (value: string) => boolean | Promise<boolean>;
    describe: (value: string) => string;
    invalidError: string;
    successMessage: string;
    onApply: (value: string) => Promise<unknown>;
    onChange: () => Promise<void>;
}

interface IProps extends ITriggerFormConfig {
    onClose: () => void;
}

export const TriggerForm = ({
    typeBadge,
    typeNote,
    fieldLabel,
    help,
    initialValue,
    validate,
    describe,
    invalidError,
    successMessage,
    onApply,
    onChange,
    onClose,
}: IProps) => {
    const { t } = useTranslation();
    const { message } = App.useApp();

    const [value, setValue] = useState(initialValue);
    const [isValid, setIsValid] = useState(true);
    const validationRequestId = useRef(0);
    const [updateRequest, setUpdateRequest] = useState(StatelessRequest.inactive());

    const normalizedValue = value.trim();

    const handleValueChange = (newValue: string): void => {
        if (newValue.trim() !== normalizedValue) {
            const requestId = ++validationRequestId.current;
            const isCurrentRequest = (): boolean => requestId === validationRequestId.current;
            const validation = validate(newValue.trim());

            if (typeof validation === "boolean") {
                setIsValid(validation);
            } else {
                setIsValid(false);

                validation
                    .then((valid) => isCurrentRequest() && setIsValid(valid))
                    .catch(() => isCurrentRequest() && setIsValid(false));
            }
        }

        setValue(newValue);
    };

    const applyTrigger = (): void => {
        setUpdateRequest(StatelessRequest.loading());

        onApply(normalizedValue)
            .then(() => {
                message.success(successMessage);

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
                typeNote={typeNote}
                label={fieldLabel}
                help={help}
                value={value}
                isValid={isValid}
                loading={updateRequest.loading}
                onChange={handleValueChange}
            />

            <TriggerPreview description={isValid ? describe(normalizedValue) : undefined} invalidError={invalidError} />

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
