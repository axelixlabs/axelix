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
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";

import { DashboardNoData, EmptyHandler, Loader, PagesFirstSection, PortfolioSummary } from "@/components";
import { countJdkSupport, fetchData } from "@/helpers";
import { type IJavaPortfolioResponseBody, StatefulRequest } from "@/models";
import { getJavaPortfolioData } from "@/services";

import { ApplicationsInUse } from "./ApplicationsInUse";
import { JavaCards } from "./JavaCards";
import { JdkMaintenanceWindow } from "./JdkMaintenanceWindow";
import styles from "./styles.module.css";

const DashboardJava = () => {
    const { t } = useTranslation();
    const [javaPortfolio, setJavaPortfolio] = useState(StatefulRequest.loading<IJavaPortfolioResponseBody>());

    useEffect(() => {
        fetchData(setJavaPortfolio, () => getJavaPortfolioData());
    }, []);

    if (javaPortfolio.loading) {
        return <Loader />;
    }

    if (javaPortfolio.error) {
        return <EmptyHandler isEmpty />;
    }

    const { applicationsOnLts, applicationsOnNonLts, javaReleases, jdkVendors } = javaPortfolio.response!;

    const applicationsTotal = applicationsOnLts + applicationsOnNonLts;

    const support = countJdkSupport(jdkVendors.flatMap((vendor) => vendor.lines));

    if (applicationsTotal === 0) {
        return (
            <>
                <PagesFirstSection
                    title={t("Dashboard.JavaPortfolio.title")}
                    subtitle={t("Dashboard.JavaPortfolio.subtitle")}
                />

                <DashboardNoData />
            </>
        );
    }

    return (
        <>
            <div className={styles.FirstSectionWrapper}>
                <PagesFirstSection
                    title={t("Dashboard.JavaPortfolio.title")}
                    subtitle={t("Dashboard.JavaPortfolio.subtitle")}
                />

                <PortfolioSummary
                    applicationsTotal={applicationsTotal}
                    rows={[
                        {
                            count: support.supported,
                            ossSupported: true,
                            hint: t("Dashboard.JavaPortfolio.supportedHint"),
                        },
                        {
                            count: support.ended,
                            ossSupported: false,
                            hint: t("Dashboard.JavaPortfolio.endedHint"),
                        },
                        {
                            count: support.noData,
                            ossSupported: null,
                            hint: t("Dashboard.JavaPortfolio.unknownHint"),
                        },
                    ]}
                />
            </div>

            <div className={styles.CardsWrapper}>
                <JavaCards
                    applicationsTotal={applicationsTotal}
                    applicationsOnLts={applicationsOnLts}
                    javaReleases={javaReleases}
                    jdkVendors={jdkVendors}
                />
            </div>

            <JdkMaintenanceWindow vendors={jdkVendors} />

            <ApplicationsInUse javaReleases={javaReleases} jdkVendors={jdkVendors} />
        </>
    );
};

export default DashboardJava;
