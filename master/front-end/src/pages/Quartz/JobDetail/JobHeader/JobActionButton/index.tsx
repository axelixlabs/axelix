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
import { PauseOutlined } from "@ant-design/icons";

import { App, Button, Tooltip } from "antd";
import type { AxiosError } from "axios";
import type { ReactNode } from "react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { RunIcon } from "@/assets";
import { NoRequiredAuthorityTooltip } from "@/components";
import { extractErrorCode } from "@/helpers";
import { useAuthority, useConfirmableAction } from "@/hooks";
import {
    EAuthorities,
    type IErrorResponse,
    type IQuartzJob,
    type IQuartzJobActionRequestBody,
    StatelessRequest,
} from "@/models";
import { pauseQuartzJob, resumeQuartzJob } from "@/services";

type TJobAction = "pause" | "resume";

interface IProps {
    action: TJobAction;
    schedulerName: string;
    job: IQuartzJob;
    onChange: () => Promise<void>;
}

const JOB_ACTIONS: Record<
    TJobAction,
    {
        icon: ReactNode;
        request: (instanceId: string, body: IQuartzJobActionRequestBody) => Promise<unknown>;
    }
> = {
    pause: { icon: <PauseOutlined />, request: pauseQuartzJob },
    resume: { icon: <RunIcon />, request: resumeQuartzJob },
};

export const JobActionButton = ({ action, schedulerName, job, onChange }: IProps) => {
    const quartzAccess = useAuthority(EAuthorities.QUARTZ_MODIFY);

    const { t } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();
    const confirmAction = useConfirmableAction();

    const [mutationRequest, setMutationRequest] = useState(StatelessRequest.inactive());

    const jobAction = JOB_ACTIONS[action];
    const label = t(`Quartz.jobAction.${action}.label`);

    const runJobAction = (): void => {
        confirmAction({
            title: t(`Quartz.jobAction.${action}.confirmTitle`),
            content: t(`Quartz.jobAction.${action}.confirmDescription`),
            onOk() {
                setMutationRequest(StatelessRequest.loading());

                jobAction
                    .request(instanceId!, { schedulerName: schedulerName, jobName: job.name, jobGroup: job.group })
                    .then(() => {
                        message.success(t(`Quartz.jobAction.${action}.success`));

                        return onChange();
                    })
                    .then(() => setMutationRequest(StatelessRequest.success()))
                    .catch((error: AxiosError<IErrorResponse>) => {
                        setMutationRequest(StatelessRequest.error(extractErrorCode(error?.response?.data)));
                    });
            },
        });
    };

    return (
        <NoRequiredAuthorityTooltip disabled={!quartzAccess}>
            <Tooltip title={quartzAccess && label}>
                <Button
                    icon={jobAction.icon}
                    aria-label={label}
                    onClick={runJobAction}
                    loading={mutationRequest.loading}
                    disabled={!quartzAccess}
                />
            </Tooltip>
        </NoRequiredAuthorityTooltip>
    );
};
