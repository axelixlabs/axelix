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
import { ArrowDownOutlined } from "@ant-design/icons";

import { type ReactNode } from "react";
import { Trans, useTranslation } from "react-i18next";

import { DistributionDonut } from "@/components/DistributionDonut";
import { getJdkVendorShortName } from "@/helpers";
import type { IJdkVendorUsage } from "@/models";
import { DONUT_COLORS, JDK_LINES_ANCHOR_ID, JDK_VENDOR_SUPPORT_MOCK } from "@/utils";

import { JdkVendorSupport } from "../JdkVendorSupport";

import styles from "./styles.module.css";

interface IProps {
    applicationsTotal: number;
    jdkVendors: IJdkVendorUsage[];
    footerLeft: ReactNode;
}

export const JdkVendorsCard = ({ applicationsTotal, jdkVendors, footerLeft }: IProps) => {
    const { t } = useTranslation();

    const topJdkVendor = jdkVendors[0];

    return (
        <>
            <div className={styles.Card}>
                <div className={styles.Header}>
                    <div className={`TextUltraSmall ${styles.Eyebrow}`}>{t("Dashboard.Languages.jdkEyebrow")}</div>
                    <div className={styles.TitleRow}>
                        <div className={styles.Title}>{t("Dashboard.Languages.jdkCardTitle")}</div>
                        <div className={`TextUltraSmall ${styles.Descriptor}`}>
                            <Trans
                                t={t}
                                i18nKey="Dashboard.Languages.vendorsAcrossApplications"
                                values={{ vendors: jdkVendors.length, apps: applicationsTotal }}
                                components={[<b key="0" />, <b key="1" />]}
                            />
                        </div>
                    </div>
                </div>

                <div className={styles.Body}>
                    <div className={styles.DonutColumn}>
                        <DistributionDonut
                            segments={jdkVendors.map((vendor, index) => ({
                                value: vendor.applicationPercentage,
                                color: DONUT_COLORS[index % DONUT_COLORS.length],
                            }))}
                            centreTop={topJdkVendor ? `${topJdkVendor.applicationPercentage}%` : "—"}
                            centreBottom={
                                topJdkVendor
                                    ? t("Dashboard.Languages.onVendor", {
                                          vendor: getJdkVendorShortName(topJdkVendor.vendor),
                                      })
                                    : ""
                            }
                        />

                        <a
                            href={`#${JDK_LINES_ANCHOR_ID}`}
                            className={`TextUltraSmall AccentedLink ${styles.AllLinesLink}`}
                        >
                            {t("Dashboard.Languages.allJdkLines")}
                            <ArrowDownOutlined />
                        </a>
                    </div>

                    <div className={`TextUltraSmall ${styles.Legend} DonutLegendFade`}>
                        {jdkVendors.map((vendor, index) => (
                            <div key={vendor.vendor} className={styles.VendorGroup}>
                                <div className={styles.VendorRow}>
                                    <span className={styles.VendorName}>
                                        <span
                                            className={styles.Dot}
                                            style={{ backgroundColor: DONUT_COLORS[index % DONUT_COLORS.length] }}
                                        />
                                        <span className={styles.VendorLabel}>{vendor.vendor}</span>
                                    </span>
                                    <span className={styles.Apps}>{vendor.applicationCount}</span>
                                    <span className={styles.Share}>{vendor.applicationPercentage}%</span>
                                </div>

                                <JdkVendorSupport
                                    support={
                                        JDK_VENDOR_SUPPORT_MOCK[vendor.vendor] ?? {
                                            supported: 0,
                                            ended: 0,
                                            noData: vendor.applicationCount,
                                        }
                                    }
                                />
                            </div>
                        ))}
                    </div>
                </div>

                <div className={`TextUltraSmall ${styles.FooterWrapper}`}>
                    <div>{footerLeft}</div>
                </div>
            </div>
        </>
    );
};
