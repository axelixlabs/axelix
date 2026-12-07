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

import { formatInterval, getCronDescription } from "@/helpers";

import styles from "./styles.module.css";

interface IProps {
    isCron: boolean;
    value: string;
    isValid: boolean;
}

export const TriggerPreview = ({ isCron, value, isValid }: IProps) => {
    const { t, i18n } = useTranslation();

    if (!isValid) {
        return (
            <div className={`${styles.Preview} ${styles.PreviewBad}`}>
                <b>{t("EditTrigger.editPreviewInvalid")}</b>
                {t(isCron ? "Quartz.editCronInvalidError" : "Quartz.editIntervalError")}
            </div>
        );
    }

    const description = isCron
        ? getCronDescription(value, i18n.language, t)
        : t("Quartz.every", { duration: formatInterval(Number(value), i18n.language) });

    return (
        <div className={`${styles.Preview} ${styles.PreviewOk}`}>
            <b>{t("EditTrigger.editPreviewRuns")}</b>
            {description}
        </div>
    );
};
