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

import type { ISpringBatchStep } from "@/models";

import { StepRow } from "./StepRow";
import styles from "./styles.module.css";

interface IProps {
    steps: ISpringBatchStep[];
}

const COLLAPSED_STEPS_COUNT = 3;

export const StepsTable = ({ steps }: IProps) => {
    const { t } = useTranslation();

    const [showAll, setShowAll] = useState(false);

    const hiddenCount = steps.length - COLLAPSED_STEPS_COUNT;
    const visibleSteps = showAll ? steps : steps.slice(0, COLLAPSED_STEPS_COUNT);

    return (
        <div className={styles.MainWrapper}>
            <table className={styles.Table}>
                <thead>
                    <tr>
                        <th className={styles.NameColumn}>
                            {t("SpringBatch.steps")} · {steps.length}
                        </th>
                        <th className={styles.TypeColumn}>{t("SpringBatch.type")}</th>
                        <th className={styles.StartLimitColumn}>{t("SpringBatch.startLimit")}</th>
                        <th>{t("SpringBatch.allowStartIfComplete")}</th>
                    </tr>
                </thead>
                <tbody>
                    {visibleSteps.map((step) => (
                        <StepRow key={step.name} step={step} />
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
                    {showAll ? t("SpringBatch.showFewerSteps") : t("SpringBatch.showMoreSteps", { count: hiddenCount })}
                    {showAll ? <UpOutlined /> : <DownOutlined />}
                </button>
            )}
        </div>
    );
};
