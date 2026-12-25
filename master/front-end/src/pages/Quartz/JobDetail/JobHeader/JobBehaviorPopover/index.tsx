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
import { DatabaseOutlined, LockOutlined, PushpinOutlined, ReloadOutlined } from "@ant-design/icons";

import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

import { BehaviorPopover } from "@/components";
import type { IQuartzJob } from "@/models";

interface IProps {
    job: IQuartzJob;
}

type TJobBehavior = "concurrentExecutionDisallowed" | "requestsRecovery" | "persistJobDataAfterExecution" | "durable";

const BEHAVIORS: { behavior: TJobBehavior; icon: ReactNode; source: string }[] = [
    { behavior: "concurrentExecutionDisallowed", icon: <LockOutlined />, source: "@DisallowConcurrentExecution" },
    { behavior: "requestsRecovery", icon: <ReloadOutlined />, source: "requestsRecovery" },
    { behavior: "persistJobDataAfterExecution", icon: <DatabaseOutlined />, source: "@PersistJobDataAfterExecution" },
    { behavior: "durable", icon: <PushpinOutlined />, source: "storeDurably" },
];

export const JobBehaviorPopover = ({ job }: IProps) => {
    const { t } = useTranslation();

    return (
        <BehaviorPopover
            label={t("Quartz.details")}
            title={t("Quartz.behavior")}
            legend={t("Quartz.differsFromDefault")}
            behaviors={BEHAVIORS.map(({ behavior, icon, source }) => ({
                key: behavior,
                icon: icon,
                title: t(`Quartz.${behavior}.title`),
                description: t(`Quartz.${behavior}.description`),
                source: source,
                value: String(job[behavior]),
                changed: job[behavior],
            }))}
        />
    );
};
