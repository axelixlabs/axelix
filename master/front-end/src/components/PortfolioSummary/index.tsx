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

interface IPortfolioSummaryRow {
    count: number;
    ossSupported: boolean | null;
    hint: string;
}

interface IProps {
    applicationsTotal: number;
    rows: IPortfolioSummaryRow[];
}

const statusStyles = (ossSupported: boolean | null) => {
    if (ossSupported === null) {
        return { count: styles.UnknownCount, chip: styles.ChipUnknown, label: "OssChip.unknown" };
    }

    return ossSupported
        ? { count: styles.SupportedCount, chip: styles.ChipOk, label: "OssChip.supported" }
        : { count: styles.UnsupportedCount, chip: styles.ChipNo, label: "OssChip.ended" };
};

export const PortfolioSummary = ({ applicationsTotal, rows }: IProps) => {
    const { t } = useTranslation();

    return (
        <>
            <div className={styles.MainWrapper}>
                <div>
                    <div className="TextDisplay">{applicationsTotal}</div>
                    <div className={`TextUltraSmall ${styles.TotalLabel}`}>{t("PortfolioSummary.applications")}</div>
                </div>
                <div className={styles.Breakdown}>
                    {rows.map(({ count, ossSupported, hint }) => {
                        const status = statusStyles(ossSupported);

                        return (
                            <span key={status.label} className={styles.BreakdownRow}>
                                <span className={status.count}>{count}</span>
                                <span className={`${styles.Chip} ${status.chip}`}>{t(status.label)}</span>
                                <span className={`TextUltraSmall ${styles.BreakdownHint}`}>{hint}</span>
                            </span>
                        );
                    })}
                </div>
            </div>
        </>
    );
};
