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
import dayjs from "dayjs";
import { useTranslation } from "react-i18next";

import { StyledTag } from "@/components";
import type { IQuartzRemovedJob } from "@/models";

import { JobHistory } from "../JobDetail/JobHistory";
import detailStyles from "../JobDetail/styles.module.css";
import { JobHeaderLayout } from "../JobHeaderLayout";
import shared from "../shared.module.css";

interface IProps {
    schedulerName: string;
    job: IQuartzRemovedJob;
}

export const RemovedJobDetail = ({ schedulerName, job }: IProps) => {
    const { t } = useTranslation();

    return (
        <div className={detailStyles.MainWrapper}>
            <JobHeaderLayout
                name={job.name}
                nameExtra={
                    <StyledTag className={shared.Chip}>
                        {t("Quartz.removedAt", { date: dayjs(job.removedAt).format("DD.MM.YYYY") })}
                    </StyledTag>
                }
                jobClassName={job.className}
                description={t("Quartz.removedJobHint")}
            />

            <JobHistory schedulerName={schedulerName} job={{ ...job, triggers: [] }} enabled={false} />
        </div>
    );
};
