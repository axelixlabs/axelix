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
import { Button } from "antd";
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { RunIcon } from "@/assets";
import { NoRequiredAuthorityTooltip } from "@/components";
import { useAuthority } from "@/hooks";
import { EAuthorities, type IQuartzJob, type IQuartzTrigger } from "@/models";

import { RunTriggerModal } from "./RunTriggerModal";

interface IProps {
    schedulerName: string;
    job: IQuartzJob;
    trigger: IQuartzTrigger;
    clustered: boolean;
    onChange: () => Promise<void>;
}

export const RunTriggerButton = ({ schedulerName, job, trigger, clustered, onChange }: IProps) => {
    const quartzAccess = useAuthority(EAuthorities.QUARTZ_MODIFY);

    const { t } = useTranslation();

    const [modalOpen, setModalOpen] = useState(false);

    return (
        <>
            <NoRequiredAuthorityTooltip disabled={!quartzAccess}>
                <Button
                    icon={<RunIcon />}
                    onClick={() => setModalOpen(true)}
                    disabled={!quartzAccess}
                    aria-label={`${t("Quartz.runNow")} · ${trigger.name}`}
                    title={t("Quartz.runNow")}
                />
            </NoRequiredAuthorityTooltip>

            {modalOpen && (
                <RunTriggerModal
                    schedulerName={schedulerName}
                    trigger={trigger}
                    job={job}
                    clustered={clustered}
                    onChange={onChange}
                    onClose={() => setModalOpen(false)}
                />
            )}
        </>
    );
};
