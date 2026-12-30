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
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

import { EllipsisTooltip, StyledTag } from "@/components";
import { formatInterval } from "@/helpers";
import { useNow } from "@/hooks";

import styles from "../styles.module.css";

interface IRunningExecutionField {
    label: string;
    value: string;
    highlighted?: boolean;
}

export interface IRunningExecution {
    id: string | number;
    startedAt: string;
    tag?: string;
    headingExtra?: ReactNode;
    fields?: IRunningExecutionField[];
}

interface IProps {
    execution: IRunningExecution;
}

const SECOND_MILLIS = 1000;

export const RunningExecutionBanner = ({ execution }: IProps) => {
    const { t, i18n } = useTranslation();

    const now = useNow();

    const { tag, headingExtra, startedAt, fields } = execution;

    const start = dayjs(startedAt);
    const elapsedSeconds = Math.max(0, now.diff(start, "second"));

    return (
        <div className={styles.Banner}>
            <div className={styles.Heading}>
                <span className={styles.Title}>
                    <span className={styles.Dot} />
                    {t("Quartz.runningNow")}
                </span>
                {tag && (
                    <StyledTag color="blue" className={styles.Tag}>
                        <EllipsisTooltip text={tag} className={styles.TagText} />
                    </StyledTag>
                )}
                {headingExtra}
            </div>
            <div className={styles.Field}>
                <span className={styles.Label}>{t("Quartz.started")}</span>
                <EllipsisTooltip
                    text={start.format(start.isSame(now, "day") ? "HH:mm:ss" : "DD.MM HH:mm:ss")}
                    className={styles.Value}
                />
            </div>
            <div className={styles.Field}>
                <span className={styles.Label}>{t("Quartz.duration")}</span>
                <EllipsisTooltip
                    text={formatInterval(elapsedSeconds * SECOND_MILLIS, i18n.language)}
                    className={`${styles.Value} ${styles.Highlighted}`}
                />
            </div>
            {fields?.map(({ label, value, highlighted }) => (
                <div key={label} className={styles.Field}>
                    <span className={styles.Label}>{label}</span>
                    <EllipsisTooltip
                        text={value}
                        className={`${styles.Value} ${highlighted ? styles.Highlighted : ""}`}
                    />
                </div>
            ))}
        </div>
    );
};
