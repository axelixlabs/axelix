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
import { App, Modal } from "antd";
import type { AxiosError } from "axios";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { RunIcon } from "@/assets";
import { extractErrorCode } from "@/helpers";
import { type IErrorResponse, type IQuartzJob, StatelessRequest } from "@/models";
import { executeQuartzJob } from "@/services";

import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    job: IQuartzJob;
    clustered: boolean;
    onChange: () => Promise<void>;
    onRun: () => void;
    onClose: () => void;
}

export const RunJobModal = ({ schedulerName, job, clustered, onChange, onRun, onClose }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();

    const [runRequest, setRunRequest] = useState(StatelessRequest.inactive());

    const runJob = (): void => {
        setRunRequest(StatelessRequest.loading());

        executeQuartzJob(instanceId!, {
            schedulerName: schedulerName,
            jobName: job.name,
            jobGroup: job.group,
        })
            .then(() => {
                message.success(t("Quartz.jobRunRequested"));
                onRun();
                onClose();

                return onChange();
            })
            .catch((error: AxiosError<IErrorResponse>) => {
                setRunRequest(StatelessRequest.error(extractErrorCode(error?.response?.data)));
            });
    };

    return (
        <Modal
            open
            onOk={runJob}
            onCancel={onClose}
            centered
            okText={t("Quartz.runNow")}
            okButtonProps={{ icon: <RunIcon /> }}
            classNames={{ footer: styles.Footer }}
            cancelText={t("cancel")}
            confirmLoading={runRequest.loading}
            mask={{ closable: false, blur: true }}
            title={
                <div className={styles.Title}>
                    <span className="TextMedium">
                        {t("Quartz.runNow")} · <span className={styles.JobName}>{job.name}</span>
                    </span>
                </div>
            }
        >
            {clustered && (
                <div className={styles.ClusterNote}>
                    <b>{t("Quartz.clusteredScheduler")}</b>{" "}
                    {job.concurrentExecutionDisallowed
                        ? t("Quartz.clusteredRunConcurrencyOff")
                        : t("Quartz.clusteredRunConcurrencyOn")}
                </div>
            )}
        </Modal>
    );
};
