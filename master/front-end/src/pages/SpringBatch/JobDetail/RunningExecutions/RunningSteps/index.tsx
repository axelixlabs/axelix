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

import { HintTooltip, StyledTag } from "@/components";

import shared from "../../../shared.module.css";

import styles from "./styles.module.css";

interface IProps {
    steps: string[];
}

export const RunningSteps = ({ steps }: IProps) => {
    const { t } = useTranslation();

    return (
        <HintTooltip
            placement="bottomLeft"
            content={
                <>
                    <span className={`TextCaps ${styles.Title}`}>
                        {t("SpringBatch.runningSteps")} · {steps.length}
                    </span>
                    <ul className={styles.Steps}>
                        {steps.map((step) => (
                            <li key={step} className={styles.Step}>
                                {step}
                            </li>
                        ))}
                    </ul>
                </>
            }
        >
            <span className={styles.Trigger}>
                <StyledTag color="blue" className={`${shared.Chip} ${styles.Tag}`}>
                    <span className={styles.StepName}>{steps[0]}</span>
                    {steps.length > 1 && <span>+{steps.length - 1}</span>}
                </StyledTag>
            </span>
        </HintTooltip>
    );
};
