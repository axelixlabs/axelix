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
import { Fragment } from "react";
import { useTranslation } from "react-i18next";

import { parseIsoDate } from "@/helpers";
import type { IJdkMaintenanceWindowVendor } from "@/models";
import { JDK_LINES_ANCHOR_ID } from "@/utils";

import { JdkMaintenanceWindowRow } from "./JdkMaintenanceWindowRow";
import styles from "./styles.module.css";

interface IProps {
    vendors: IJdkMaintenanceWindowVendor[];
}

export const JdkMaintenanceWindow = ({ vendors }: IProps) => {
    const { t } = useTranslation();

    const today = new Date();
    const lines = vendors.flatMap((vendor) => vendor.lines);
    const times = lines.flatMap((line) =>
        line.ossSupportEndsAt
            ? [parseIsoDate(line.releasedAt).getTime(), parseIsoDate(line.ossSupportEndsAt).getTime()]
            : [parseIsoDate(line.releasedAt).getTime()],
    );

    const startYear = new Date(Math.min(...times, today.getTime())).getFullYear();
    const endYear = new Date(Math.max(...times, today.getTime())).getFullYear() + 1;

    const domainStart = new Date(startYear, 0, 1).getTime();
    const span = new Date(endYear, 0, 1).getTime() - domainStart;

    const position = (time: number): number => ((time - domainStart) / span) * 100;

    const years = Array.from({ length: endYear - startYear }, (_, index) => startYear + index);

    return (
        <>
            <div id={JDK_LINES_ANCHOR_ID} className={`TextUltraSmall ${styles.Header}`}>
                <div className={styles.SectionTitle}>{t("Dashboard.Languages.maintenanceWindowTitle")}</div>
                <div>{t("Dashboard.Languages.maintenanceWindowHint")}</div>
            </div>

            <div className={styles.MainWrapper}>
                <div className={styles.Content}>
                    <div className={`TextUltraSmall ${styles.Row} ${styles.HeaderRow}`}>
                        <span className={styles.HeaderCell}>{t("Dashboard.Languages.line")}</span>
                        <span className={styles.Axis}>
                            {years.map((year) => (
                                <span
                                    key={year}
                                    className={styles.AxisTick}
                                    style={{ left: `${position(new Date(year, 0, 1).getTime())}%` }}
                                >
                                    {year}
                                </span>
                            ))}
                        </span>
                        <span className={`${styles.HeaderCell} ${styles.HeaderRight}`}>
                            {t("Dashboard.Languages.ossEnds")}
                        </span>
                        <span className={`${styles.HeaderCell} ${styles.HeaderRight}`}>
                            {t("Dashboard.Languages.apps")}
                        </span>
                    </div>

                    <div className={styles.Rows}>
                        <div className={`${styles.Row} ${styles.TodayOverlay}`}>
                            <span />
                            <span className={styles.TodayTrack}>
                                <span className={styles.TodayLine} style={{ left: `${position(today.getTime())}%` }} />
                            </span>
                        </div>

                        {vendors.map((vendor, vendorIndex) => (
                            <Fragment key={vendor.vendor}>
                                {vendorIndex > 0 && <div className={styles.GroupGap} />}
                                {vendor.lines.map((line) => (
                                    <JdkMaintenanceWindowRow
                                        key={line.release}
                                        vendor={vendor.vendor}
                                        line={line}
                                        position={position}
                                        rowClassName={styles.Row}
                                    />
                                ))}
                            </Fragment>
                        ))}
                    </div>

                    <div className={`TextUltraSmall ${styles.Legend}`}>
                        <span className={styles.LegendItem}>
                            <span className={styles.LegendSupported} />
                            {t("Dashboard.Languages.legendSupported")}
                        </span>
                        <span className={styles.LegendItem}>
                            <span className={styles.LegendUnsupported} />
                            {t("Dashboard.Languages.legendUnsupported")}
                        </span>
                    </div>
                </div>
            </div>
        </>
    );
};
