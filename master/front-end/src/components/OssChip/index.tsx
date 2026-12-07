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

import styles from "./styles.module.css";

interface IProps {
    ossSupported: boolean | null;
    className?: string;
}

export const OssChip = ({ ossSupported, className }: IProps) => {
    const { t } = useTranslation();

    if (ossSupported === null) {
        return (
            <>
                <span
                    className={`${styles.MainWrapper} ${styles.Unknown} ${className ?? ""}`}
                    title={t("OssChip.unknownHint")}
                >
                    {t("OssChip.unknown")}
                </span>
            </>
        );
    }

    return (
        <>
            <span className={`${styles.MainWrapper} ${ossSupported ? styles.Ok : styles.No} ${className ?? ""}`}>
                {ossSupported ? t("OssChip.supported") : t("OssChip.ended")}
            </span>
        </>
    );
};
