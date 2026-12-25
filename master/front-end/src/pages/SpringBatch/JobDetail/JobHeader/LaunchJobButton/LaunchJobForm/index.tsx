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
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { AppAlert } from "@/components";
import { extractErrorCode } from "@/helpers";
import { type IErrorResponse, type ISpringBatchJob, StatelessRequest } from "@/models";
import { launchSpringBatchJob } from "@/services";

import { ParametersTable } from "./ParametersTable";
import styles from "./styles.module.css";

interface IProps {
    job: ISpringBatchJob;
    onChange: () => Promise<void>;
    onClose: () => void;
}

export const LaunchJobForm = ({ job, onChange, onClose }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();

    const [parameters, setParameters] = useState(job.nextParameters);
    const [launchRequest, setLaunchRequest] = useState(StatelessRequest.inactive());

    const names = parameters.map(({ name }) => name.trim());
    const namesValid = !names.includes("") && new Set(names).size === names.length;

    const launchJob = (): void => {
        setLaunchRequest(StatelessRequest.loading());

        launchSpringBatchJob(instanceId!, {
            beanName: job.beanName,
            parameters: parameters.map((parameter) => ({ ...parameter, name: parameter.name.trim() })),
        })
            .then(() => {
                message.success(t("SpringBatch.launchRequested"));

                return onChange();
            })
            .then(onClose)
            .catch((error: AxiosError<IErrorResponse>) => {
                setLaunchRequest(StatelessRequest.error(extractErrorCode(error?.response?.data)));
            });
    };

    return (
        <div className={styles.Form}>
            <h2 className={styles.Title}>
                {t("SpringBatch.launchTitle")} <span className={styles.JobName}>{job.name}</span>
            </h2>
            <span className={styles.Description}>{t("SpringBatch.launchDescription")}</span>

            <ParametersTable parameters={parameters} onChange={setParameters} />
            <AppAlert title={t("SpringBatch.launchNote")} type="info" />

            <span className={styles.Hint}>{t("SpringBatch.launchHint")}</span>

            <div className={styles.Footer}>
                <Button onClick={onClose}>{t("cancel")}</Button>
                <Button type="primary" disabled={!namesValid} loading={launchRequest.loading} onClick={launchJob}>
                    {t("SpringBatch.launch")}
                </Button>
            </div>
        </div>
    );
};
