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
import { DownOutlined, UpOutlined } from "@ant-design/icons";

import { useState } from "react";
import { useTranslation } from "react-i18next";

import type { IQuartzTrigger } from "@/models";

import { TriggerRow } from "./TriggerRow";
import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    triggers: IQuartzTrigger[];
    onChange: () => Promise<void>;
}

const COLLAPSED_TRIGGERS_COUNT = 3;

export const TriggersTable = ({ schedulerName, triggers, onChange }: IProps) => {
    const { t } = useTranslation();

    const [showAll, setShowAll] = useState(false);

    const hiddenCount = triggers.length - COLLAPSED_TRIGGERS_COUNT;
    const visibleTriggers = showAll ? triggers : triggers.slice(0, COLLAPSED_TRIGGERS_COUNT);

    return (
        <div className={styles.MainWrapper}>
            <table className={styles.Table}>
                <thead>
                    <tr>
                        <th className={styles.NameColumn}>{t("Quartz.triggersTitle", { count: triggers.length })}</th>
                        <th className={styles.NarrowColumn}>{t("Quartz.type")}</th>
                        <th>{t("Quartz.schedule")}</th>
                        <th className={styles.NarrowColumn}>{t("Quartz.state")}</th>
                        <th className={styles.NarrowColumn} aria-label={t("Quartz.active")} />
                    </tr>
                </thead>
                <tbody>
                    {visibleTriggers.map((trigger) => (
                        <TriggerRow
                            key={`${trigger.group}.${trigger.name}`}
                            schedulerName={schedulerName}
                            trigger={trigger}
                            onChange={onChange}
                        />
                    ))}
                </tbody>
            </table>

            {hiddenCount > 0 && (
                <button
                    type="button"
                    className={styles.ShowMore}
                    aria-expanded={showAll}
                    onClick={() => setShowAll(!showAll)}
                >
                    {showAll ? t("Quartz.showLess") : t("Quartz.showMore", { count: hiddenCount })}
                    {showAll ? <UpOutlined /> : <DownOutlined />}
                </button>
            )}
        </div>
    );
};
