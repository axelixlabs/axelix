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
import { extractErrorCode, getQuartzResultingJobData } from "@/helpers";
import { type IErrorResponse, type IQuartzJob, StatelessRequest } from "@/models";
import { executeQuartzJobWithParameters, isMockQuartzScheduler } from "@/services";

import { type IParameterRow, ParametersEditor } from "./ParametersEditor";
import { ResultingJobData } from "./ResultingJobData";
import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    job: IQuartzJob;
    jobData: Record<string, string | null>;
    clustered: boolean;
    onChange: () => Promise<void>;
    onRun: () => void;
    onClose: () => void;
}

const getParameters = (rows: IParameterRow[]): Record<string, string> =>
    Object.fromEntries(rows.filter(({ key }) => key.trim()).map(({ key, value }) => [key.trim(), value]));

export const RunJobModal = ({ schedulerName, job, jobData, clustered, onChange, onRun, onClose }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();

    const [rows, setRows] = useState<IParameterRow[]>([]);
    const [runRequest, setRunRequest] = useState(StatelessRequest.inactive());

    const parameters = getParameters(rows);
    const parametersUnsupported = !isMockQuartzScheduler(schedulerName) && Object.keys(parameters).length > 0;

    const runJob = (): void => {
        setRunRequest(StatelessRequest.loading());

        executeQuartzJobWithParameters(instanceId!, {
            schedulerName: schedulerName,
            jobName: job.name,
            jobGroup: job.group,
            parameters: parameters,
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
            width={880}
            okText={t("Quartz.runNow")}
            okButtonProps={{ icon: <RunIcon />, disabled: parametersUnsupported }}
            classNames={{ footer: styles.Footer }}
            cancelText={t("cancel")}
            confirmLoading={runRequest.loading}
            mask={{ closable: false, blur: true }}
            title={
                <div className={styles.Title}>
                    <span className="TextMedium">
                        {t("Quartz.runNow")} · <span className={styles.JobName}>{job.name}</span>
                    </span>
                    <span className={styles.Subtitle}>{t("Quartz.runParametersHint")}</span>
                </div>
            }
        >
            <div className={styles.Body}>
                <ParametersEditor rows={rows} onChange={setRows} />

                <div className={styles.Summary}>
                    <span className={`TextCaps ${styles.Caption}`}>{t("Quartz.resultingJobData")}</span>
                    <ResultingJobData entries={getQuartzResultingJobData(jobData, parameters)} />
                    {clustered && (
                        <div className={styles.ClusterNote}>
                            <b>{t("Quartz.clusteredScheduler")}</b>{" "}
                            {job.concurrentExecutionDisallowed
                                ? t("Quartz.clusteredRunConcurrencyOff")
                                : t("Quartz.clusteredRunConcurrencyOn")}
                        </div>
                    )}
                    <span className={styles.Hint}>{t("Quartz.runParametersReadHint")}</span>
                    {parametersUnsupported && (
                        <span className={styles.Hint}>{t("Quartz.runParametersUnsupported")}</span>
                    )}
                </div>
            </div>
        </Modal>
    );
};
