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
import { Trans, useTranslation } from "react-i18next";

import type { IJdkVendorSupport } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    support: IJdkVendorSupport;
}

export const JdkVendorSupport = ({ support }: IProps) => {
    const { t } = useTranslation();

    const total = support.supported + support.ended + support.noData;

    const parts = [
        {
            count: support.supported,
            i18nKey: "Dashboard.JavaPortfolio.supportedApps",
            segmentClassName: styles.SegmentSupported,
            countClassName: styles.CountSupported,
        },
        {
            count: support.ended,
            i18nKey: "Dashboard.JavaPortfolio.endedApps",
            segmentClassName: styles.SegmentEnded,
            countClassName: styles.CountEnded,
        },
        {
            count: support.noData,
            i18nKey: "Dashboard.JavaPortfolio.noDataApps",
            segmentClassName: styles.SegmentNoData,
            countClassName: styles.CountNoData,
        },
    ].filter(({ count }) => count > 0);

    return (
        <>
            <div className={styles.MainWrapper}>
                <span aria-hidden="true" className={styles.Bar}>
                    {parts.map(({ count, i18nKey, segmentClassName }) => (
                        <span
                            key={i18nKey}
                            className={`${styles.Segment} ${segmentClassName}`}
                            style={{ width: `${(count * 100) / total}%` }}
                        />
                    ))}
                </span>

                <span className={styles.Text}>
                    {parts.map(({ count, i18nKey, countClassName }, index) => (
                        <Fragment key={i18nKey}>
                            {index > 0 && " · "}
                            <Trans
                                t={t}
                                i18nKey={i18nKey}
                                values={{ count }}
                                components={[<b key="0" className={countClassName} />]}
                            />
                        </Fragment>
                    ))}
                </span>
            </div>
        </>
    );
};
