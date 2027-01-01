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

import type { IUsersFeed } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    metrics: IUsersFeed["metrics"];
}

export const UsersMetrics = ({ metrics: { total, local, suspended, dormant } }: IProps) => {
    const { t } = useTranslation();

    const cards = [
        {
            label: t("Users.Metrics.totalUsers"),
            value: total,
            hint: t("Users.originSplit", { oidc: total - local, local }),
        },
        {
            label: t("Users.Metrics.suspended"),
            value: suspended,
            hint: t("Users.Metrics.suspendedHint"),
            valueClassName: styles.Suspended,
        },
        {
            label: t("Users.Metrics.dormant"),
            value: dormant,
            hint: t("Users.Metrics.dormantHint"),
            valueClassName: styles.Dormant,
        },
    ];

    return (
        <>
            <div className={styles.MainWrapper}>
                {cards.map(({ label, value, hint, valueClassName }) => (
                    <div key={label} className={styles.Metric}>
                        <div className={`TextCaps ${styles.Label}`}>{label}</div>
                        <div className={`TextLarge ${valueClassName ?? ""}`}>{value}</div>
                        <div className={`TextUltraSmall ${styles.Hint}`}>{hint}</div>
                    </div>
                ))}
            </div>
        </>
    );
};
