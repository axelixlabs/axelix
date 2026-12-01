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
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

import type { TScheduledTaskExecutionsFilter } from "@/models";

import { ExecutionsFilter } from "../ExecutionsFilter";
import styles from "../styles.module.css";

interface IProps {
    filter: TScheduledTaskExecutionsFilter;
    total: number;
    failed: number;
    onFilterChange: (filter: TScheduledTaskExecutionsFilter) => void;
    filters?: ReactNode;
}

export const ExecutionsHeader = ({ filter, total, failed, onFilterChange, filters }: IProps) => {
    const { t } = useTranslation();

    return (
        <div className={styles.Header}>
            <span className={styles.Title}>{t("ExecutionHistory.executions")}</span>

            {filters}

            <ExecutionsFilter
                value={filter}
                onChange={onFilterChange}
                options={[
                    { value: "all", label: `${t("ExecutionHistory.all")} ${total}` },
                    { value: "failed", label: `${t("ExecutionHistory.failed")} ${failed}`, danger: true },
                ]}
            />
        </div>
    );
};
