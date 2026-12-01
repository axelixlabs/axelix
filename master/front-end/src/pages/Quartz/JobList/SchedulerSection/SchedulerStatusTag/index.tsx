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
import { useTranslation } from "react-i18next";

import { StyledTag } from "@/components";
import { getQuartzSchedulerStatus } from "@/helpers";
import type { IQuartzScheduler, TQuartzSchedulerStatus } from "@/models";

import shared from "../../../shared.module.css";

import styles from "./styles.module.css";

interface IProps {
    scheduler: IQuartzScheduler;
}

const STATUS_CLASSES: Record<TQuartzSchedulerStatus, string> = {
    started: shared.Green,
    standby: shared.Orange,
    shutdown: shared.Red,
    notStarted: "",
};

export const SchedulerStatusTag = ({ scheduler }: IProps) => {
    const { t } = useTranslation();

    const status = getQuartzSchedulerStatus(scheduler);

    return (
        <StyledTag className={`${shared.Chip} ${STATUS_CLASSES[status]} ${styles.Tag}`}>
            {t(`Quartz.${status}`)}
        </StyledTag>
    );
};
