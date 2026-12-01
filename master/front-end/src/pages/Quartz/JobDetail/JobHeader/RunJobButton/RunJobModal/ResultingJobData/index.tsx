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
import type { TQuartzJobDataEntry, TQuartzJobDataSource } from "@/models";

import shared from "../../../../../shared.module.css";

import styles from "./styles.module.css";

interface IProps {
    entries: TQuartzJobDataEntry[];
}

const SOURCE_TAG_COLORS: Record<TQuartzJobDataSource, string> = {
    job: "default",
    overridden: "orange",
    run: "blue",
};

export const ResultingJobData = ({ entries }: IProps) => {
    const { t } = useTranslation();

    if (entries.length === 0) {
        return <span className={styles.Empty}>{t("Quartz.noJobData")}</span>;
    }

    return (
        <ul className={styles.List}>
            {entries.map(({ key, value, previousValue, source }) => (
                <li key={key} className={styles.Entry}>
                    <span className={styles.Value}>
                        {key} = {value ?? t("Quartz.notSet")}
                    </span>
                    {source === "overridden" && <s className={styles.PreviousValue}>{previousValue ?? "—"}</s>}
                    <StyledTag color={SOURCE_TAG_COLORS[source]} className={shared.Chip}>
                        {t(`Quartz.jobDataSource.${source}`)}
                    </StyledTag>
                </li>
            ))}
        </ul>
    );
};
