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

import { formatMonthYear, getJdkVendorShortName, parseIsoDate } from "@/helpers";
import type { IJdkMaintenanceWindowLine } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    vendor: string;
    line: IJdkMaintenanceWindowLine;
    position: (time: number) => number;
    rowClassName: string;
}

export const JdkMaintenanceWindowRow = ({ vendor, line, position, rowClassName }: IProps) => {
    const { t } = useTranslation();

    const releasedPosition = line.releasedAt ? position(parseIsoDate(line.releasedAt).getTime()) : null;
    const endPosition = line.ossSupportEndsAt ? position(parseIsoDate(line.ossSupportEndsAt).getTime()) : null;
    const label = `${getJdkVendorShortName(vendor)} ${line.release}`;

    const statusClassNames =
        line.ossSupported === null
            ? { dot: styles.DotUnknown, ends: styles.EndsUnknown, apps: styles.AppsUnknown }
            : line.ossSupported
              ? { dot: styles.DotOk, ends: styles.EndsOk, apps: styles.AppsOk }
              : { dot: styles.DotNo, ends: styles.EndsNo, apps: styles.AppsNo };

    return (
        <>
            <div className={rowClassName}>
                <span className={styles.LineCell}>
                    <span className={`${styles.Dot} ${statusClassNames.dot}`} />
                    <span className={`TextUltraSmall ${styles.LineLabel}`}>{label}</span>
                </span>
                <span className={styles.Track}>
                    {releasedPosition !== null &&
                        (endPosition === null ? (
                            <span className={styles.NoEndDate} style={{ left: `${releasedPosition}%` }} />
                        ) : (
                            <>
                                <span className={styles.Unsupported} style={{ left: `${endPosition}%` }} />
                                <span
                                    className={styles.Supported}
                                    style={{
                                        left: `${releasedPosition}%`,
                                        width: `${Math.max(endPosition - releasedPosition, 0)}%`,
                                    }}
                                />
                            </>
                        ))}
                </span>
                <span className={`TextUltraSmall ${styles.EndsCell} ${statusClassNames.ends}`}>
                    {line.ossSupportEndsAt
                        ? formatMonthYear(line.ossSupportEndsAt)
                        : t("Dashboard.JavaPortfolio.noEndDate")}
                </span>
                <span className={`TextUltraSmall ${styles.AppsCell} ${statusClassNames.apps}`}>
                    {line.applicationCount}
                </span>
            </div>
        </>
    );
};
