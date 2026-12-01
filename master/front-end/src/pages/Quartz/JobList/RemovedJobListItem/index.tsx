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

import { SelectableListItem } from "@/components";
import { getSimpleClassName } from "@/helpers";
import type { IQuartzRemovedJob } from "@/models";

import styles from "../styles.module.css";

interface IProps {
    job: IQuartzRemovedJob;
    selected: boolean;
    onSelect: () => void;
}

export const RemovedJobListItem = ({ job, selected, onSelect }: IProps) => {
    const { t } = useTranslation();

    return (
        <SelectableListItem
            status="removed"
            label={<span className={`${styles.Mono} ${styles.JobName} ${styles.Removed}`}>{job.name}</span>}
            description={
                <span className={`${styles.Mono} ${styles.ClassName}`}>
                    {t("Quartz.removedJobDescription", {
                        className: getSimpleClassName(job.className),
                        date: dayjs(job.removedAt).format("DD.MM.YYYY"),
                    })}
                </span>
            }
            aside={<span className={styles.HistoryOnly}>{t("Quartz.historyOnly")}</span>}
            tooltip={job.className}
            selected={selected}
            onSelect={onSelect}
        />
    );
};
