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
import { formatInterval } from "@/helpers";
import { useNow } from "@/hooks";
import type { IQuartzJobExecution } from "@/models";

import shared from "../../shared.module.css";

import styles from "./styles.module.css";

interface IProps {
    execution: IQuartzJobExecution;
}

const SECOND_MILLIS = 1000;

export const RunningExecution = ({ execution }: IProps) => {
    const { t, i18n } = useTranslation();

    const now = useNow();

    const startedAt = dayjs(execution.startedAt);
    const elapsedSeconds = Math.max(0, now.diff(startedAt, "second"));

    return (
        <div className={styles.Banner}>
            <div className={styles.Heading}>
                <span className={styles.Title}>
                    <span className={styles.Dot} />
                    {t("Quartz.runningNow")}
                </span>
                <StyledTag color="blue" className={`${shared.Chip} ${styles.TriggerTag}`}>
                    {execution.triggerName}
                </StyledTag>
            </div>
            <div className={styles.Field}>
                <span className={styles.Label}>{t("Quartz.started")}</span>
                <span className={styles.Value}>
                    {startedAt.format(startedAt.isSame(now, "day") ? "HH:mm:ss" : "DD.MM HH:mm:ss")}
                </span>
            </div>
            <div className={styles.Field}>
                <span className={styles.Label}>{t("Quartz.duration")}</span>
                <span className={`${styles.Value} ${styles.Duration}`}>
                    {formatInterval(elapsedSeconds * SECOND_MILLIS, i18n.language)}
                </span>
            </div>
        </div>
    );
};
