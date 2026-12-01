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
import { App, Popconfirm, Switch } from "antd";
import type { AxiosError } from "axios";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { NoRequiredAuthorityTooltip } from "@/components";
import { extractErrorCode } from "@/helpers";
import { useAuthority, useConfirmableAction } from "@/hooks";
import {
    EAuthorities,
    EQuartzTriggerState,
    type IErrorResponse,
    type IQuartzTrigger,
    StatelessRequest,
} from "@/models";
import { pauseQuartzTrigger, resumeQuartzTrigger } from "@/services";

import { ResumeTriggerContent } from "./ResumeTriggerContent";

interface IProps {
    schedulerName: string;
    trigger: IQuartzTrigger;
    onChange: () => Promise<void>;
}

const NOT_SWITCHABLE_STATES = [EQuartzTriggerState.ERROR, EQuartzTriggerState.COMPLETE, EQuartzTriggerState.NONE];

export const TriggerStatusSwitch = ({ schedulerName, trigger, onChange }: IProps) => {
    const quartzAccess = useAuthority(EAuthorities.QUARTZ_MODIFY);

    const { t } = useTranslation();
    const { instanceId } = useParams();
    const { message } = App.useApp();
    const confirmAction = useConfirmableAction();

    const [mutationRequest, setMutationRequest] = useState(StatelessRequest.inactive());
    const [resumeOpen, setResumeOpen] = useState(false);

    const active = trigger.state !== EQuartzTriggerState.PAUSED;

    const requestBody = {
        schedulerName: schedulerName,
        triggerName: trigger.name,
        triggerGroup: trigger.group,
    };

    const handleRequest = (request: Promise<unknown>, successMessage: string): void => {
        setMutationRequest(StatelessRequest.loading());

        request
            .then(() => {
                message.success(successMessage);

                return onChange();
            })
            .then(() => setMutationRequest(StatelessRequest.success()))
            .catch((error: AxiosError<IErrorResponse>) => {
                setMutationRequest(StatelessRequest.error(extractErrorCode(error?.response?.data)));
            });
    };

    const pauseTrigger = (): void => {
        confirmAction({
            title: t("Quartz.pauseTriggerTitle"),
            content: t("Quartz.pauseTriggerDescription"),
            onOk() {
                handleRequest(pauseQuartzTrigger(instanceId!, requestBody), t("Quartz.triggerPaused"));
            },
        });
    };

    const resumeTrigger = (): void => {
        setResumeOpen(false);
        handleRequest(resumeQuartzTrigger(instanceId!, requestBody), t("Quartz.triggerResumed"));
    };

    return (
        <Popconfirm
            open={resumeOpen}
            onOpenChange={(open) => !open && setResumeOpen(false)}
            placement="bottomRight"
            icon={null}
            title={t("Quartz.resumeTriggerTitle")}
            description={resumeOpen && <ResumeTriggerContent schedulerName={schedulerName} trigger={trigger} />}
            okText={t("Quartz.resumeTrigger")}
            cancelText={t("cancel")}
            onConfirm={resumeTrigger}
            onCancel={() => setResumeOpen(false)}
        >
            <NoRequiredAuthorityTooltip disabled={!quartzAccess}>
                <Switch
                    checkedChildren={t("on")}
                    unCheckedChildren={t("off")}
                    aria-label={t("Quartz.triggerActive", { trigger: trigger.name })}
                    onChange={() => (active ? pauseTrigger() : setResumeOpen(true))}
                    loading={mutationRequest.loading}
                    checked={active}
                    disabled={!quartzAccess || NOT_SWITCHABLE_STATES.includes(trigger.state)}
                />
            </NoRequiredAuthorityTooltip>
        </Popconfirm>
    );
};
