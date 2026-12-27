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
import { Button, Form, Input } from "antd";
import type { AxiosError } from "axios";
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { AppAlert } from "@/components";
import { extractErrorCode } from "@/helpers";
import { EIgnoredErrors, type IErrorResponse, type ILoginSubmitRequestData, StatelessRequest } from "@/models";
import { login } from "@/services";

import styles from "./styles.module.css";

export const LoginPasswordForm = () => {
    const { t } = useTranslation();

    const [loginData, setLoginData] = useState(StatelessRequest.inactive());
    // Outlives the retry request, otherwise the alert would blink and the form would jump on every attempt
    const [invalidCredentials, setInvalidCredentials] = useState(false);

    const authenticate = (values: ILoginSubmitRequestData): void => {
        const { username, password } = values;

        const loginResponseBody = {
            username,
            password,
        };

        setLoginData(StatelessRequest.loading());

        login(loginResponseBody)
            .then(() => {
                setLoginData(StatelessRequest.success());
                setInvalidCredentials(false);
                window.location.href = "/";
            })
            .catch((error: AxiosError<IErrorResponse>) => {
                const errorCode = extractErrorCode(error?.response?.data);
                setLoginData(StatelessRequest.error(errorCode));
                setInvalidCredentials(errorCode === EIgnoredErrors.INVALID_CREDENTIALS);
            });
    };

    return (
        <>
            <Form layout="vertical" onFinish={authenticate} autoComplete="off" className={styles.MainWrapper}>
                <Form.Item
                    key="username"
                    label={t("username")}
                    name="username"
                    required={false}
                    rules={[{ required: true, message: t("Authentication.loginPasswordForm.enterUsername") }]}
                >
                    <Input className={styles.Input} />
                </Form.Item>
                <Form.Item
                    key="password"
                    label={t("password")}
                    name="password"
                    required={false}
                    rules={[{ required: true, message: t("Authentication.loginPasswordForm.enterPassword") }]}
                >
                    <Input.Password className={styles.Input} />
                </Form.Item>
                {invalidCredentials && (
                    <div className={styles.AlertWrapper}>
                        <div className={styles.AlertContent}>
                            <AppAlert
                                title={t(`Error.codes.${EIgnoredErrors.INVALID_CREDENTIALS}`)}
                                type="error"
                                className={styles.Alert}
                            />
                        </div>
                    </div>
                )}
                <Button type="primary" htmlType="submit" loading={loginData.loading} className={styles.SubmitButton}>
                    {t("Authentication.loginPasswordForm.loginButtonText")}
                </Button>
            </Form>
        </>
    );
};
