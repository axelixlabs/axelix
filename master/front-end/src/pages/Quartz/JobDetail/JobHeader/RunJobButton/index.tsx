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
import { EAuthorities, type IQuartzJob } from "@/models";

import { RunJobModal } from "./RunJobModal";

interface IProps {
    schedulerName: string;
    job: IQuartzJob;
    jobData: Record<string, string | null>;
    clustered: boolean;
    onChange: () => Promise<void>;
    onRun: () => void;
}

export const RunJobButton = ({ schedulerName, job, jobData, clustered, onChange, onRun }: IProps) => {
    const quartzAccess = useAuthority(EAuthorities.QUARTZ_MODIFY);

    const { t } = useTranslation();

    const [modalOpen, setModalOpen] = useState(false);

    return (
        <>
            <NoRequiredAuthorityTooltip disabled={!quartzAccess}>
                <Button icon={<RunIcon />} type="primary" onClick={() => setModalOpen(true)} disabled={!quartzAccess}>
                    {t("Quartz.runNow")}
                </Button>
            </NoRequiredAuthorityTooltip>

            {modalOpen && (
                <RunJobModal
                    schedulerName={schedulerName}
                    job={job}
                    jobData={jobData}
                    clustered={clustered}
                    onChange={onChange}
                    onRun={onRun}
                    onClose={() => setModalOpen(false)}
                />
            )}
        </>
    );
};
