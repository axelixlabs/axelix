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
import { Input } from "antd";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

import styles from "./styles.module.css";

interface IProps {
    typeBadge: ReactNode;
    isCron: boolean;
    value: string;
    isValid: boolean;
    loading: boolean;
    onChange: (value: string) => void;
}

export const TriggerField = ({ typeBadge, isCron, value, isValid, loading, onChange }: IProps) => {
    const { t } = useTranslation();

    return (
        <>
            <div className={styles.TypeNote}>
                {typeBadge}
                {t(isCron ? "Quartz.editCronNote" : "Quartz.editIntervalNote")}
            </div>

            <div className={styles.Field}>
                <span className={styles.Label}>{t(isCron ? "Quartz.cronExpression" : "Quartz.intervalMillis")}</span>
                <Input
                    className={styles.Mono}
                    value={value}
                    status={isValid ? undefined : "error"}
                    disabled={loading}
                    onChange={(event) => onChange(event.target.value)}
                />
                {isCron && <span className={styles.Help}>{t("Quartz.editCronHelp")}</span>}
            </div>
        </>
    );
};
