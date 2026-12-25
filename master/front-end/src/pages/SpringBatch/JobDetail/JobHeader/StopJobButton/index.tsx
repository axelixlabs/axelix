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
import { BorderOutlined } from "@ant-design/icons";

import { App, Button, Tooltip } from "antd";
import type { AxiosError } from "axios";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { extractErrorCode } from "@/helpers";
import { useConfirmableAction } from "@/hooks";
import { ESpringBatchStatus, type IErrorResponse, type ISpringBatchJob, StatelessRequest } from "@/models";
import { stopSpringBatchExecution } from "@/services";

interface IProps {
    job: ISpringBatchJob;
    onChange: () => Promise<void>;
}

export const StopJobButton = ({ job, onChange }: IProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();
    const confirmAction = useConfirmableAction();

    const [stopRequest, setStopRequest] = useState(StatelessRequest.inactive());

    const runningExecution = job.runningExecutions.at(0);

    const stopExecution = (executionId: number): void => {
        confirmAction({
            title: t("SpringBatch.stop.confirmTitle"),
            content: t("SpringBatch.stop.confirmDescription"),
            okText: t("SpringBatch.stop.confirm"),
            onOk() {
                setStopRequest(StatelessRequest.loading());

                stopSpringBatchExecution(instanceId!, { executionId: executionId })
                    .then(() => {
                        message.success(t("SpringBatch.stop.success"));

                        return onChange();
                    })
                    .then(() => setStopRequest(StatelessRequest.success()))
                    .catch((error: AxiosError<IErrorResponse>) => {
                        setStopRequest(StatelessRequest.error(extractErrorCode(error?.response?.data)));
                    });
            },
        });
    };

    return (
        <Tooltip title={t(runningExecution ? "SpringBatch.stop.hint" : "SpringBatch.stop.unavailableHint")}>
            <Button
                icon={<BorderOutlined />}
                aria-label={t("SpringBatch.stop.label")}
                loading={stopRequest.loading}
                disabled={!runningExecution || runningExecution.status === ESpringBatchStatus.STOPPING}
                onClick={() => runningExecution && stopExecution(runningExecution.executionId)}
            />
        </Tooltip>
    );
};
