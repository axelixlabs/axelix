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
import { CheckOutlined, PlusOutlined, ReloadOutlined } from "@ant-design/icons";

import { useTranslation } from "react-i18next";

import { BehaviorPopover } from "@/components";
import type { ISpringBatchJob } from "@/models";

interface IProps {
    job: ISpringBatchJob;
}

export const JobBehaviorPopover = ({ job }: IProps) => {
    const { t } = useTranslation();

    const behaviors = [
        {
            key: "restartable",
            title: t("SpringBatch.restartable.title"),
            description: t("SpringBatch.restartable.description"),
            icon: <ReloadOutlined />,
            source: "preventRestart()",
            value: String(job.restartable),
            changed: !job.restartable,
        },
        {
            key: "incrementer",
            title: t("SpringBatch.incrementer.title"),
            description: t("SpringBatch.incrementer.description"),
            icon: <PlusOutlined />,
            source: "incrementer(...)",
            value: job.incrementer ?? t("SpringBatch.none"),
            changed: job.incrementer !== null,
        },
        {
            key: "validator",
            title: t("SpringBatch.validator.title"),
            description: t("SpringBatch.validator.description"),
            icon: <CheckOutlined />,
            source: "validator(...)",
            value: job.validator ?? t("SpringBatch.none"),
            changed: job.validator !== null,
        },
    ];

    return (
        <BehaviorPopover
            label={t("SpringBatch.details")}
            title={t("SpringBatch.behavior")}
            legend={t("SpringBatch.differsFromDefault")}
            behaviors={behaviors}
        />
    );
};
