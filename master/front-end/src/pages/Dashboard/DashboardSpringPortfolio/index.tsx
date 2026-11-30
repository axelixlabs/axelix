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
import { fetchData, formatComputedAt } from "@/helpers";
import { type IDashboardSpringPortfolioResponseBody, StatefulRequest } from "@/models";
import { getDashboardSpringPortfolioData } from "@/services";

import { ApplicationsInUse } from "./ApplicationsInUse";
import { MaintenanceLadder } from "./MaintenanceLadder";
import { PlatformDistributionCard } from "./PlatformDistributionCard";
import styles from "./styles.module.css";

const DashboardSpringPortfolio = () => {
    const { t, i18n } = useTranslation();
    const [dashboardSpringPortfolioData, setDashboardSpringPortfolioData] = useState(
        StatefulRequest.loading<IDashboardSpringPortfolioResponseBody>(),
    );

    useEffect(() => {
        fetchData(setDashboardSpringPortfolioData, () => getDashboardSpringPortfolioData());
    }, []);

    if (dashboardSpringPortfolioData.loading) {
        return <Loader />;
    }

    if (dashboardSpringPortfolioData.error) {
        return <EmptyHandler isEmpty />;
    }

    const portfolio = dashboardSpringPortfolioData.response!;

    if (portfolio.applicationsTotal === 0) {
        return (
            <>
                <PagesFirstSection
                    title={t("Dashboard.SpringPortfolio.title")}
                    subtitle={t("Dashboard.SpringPortfolio.subtitle")}
                />

                <DashboardNoData />
            </>
        );
    }

    return (
        <>
            {/* TODO: Improve in future */}
            <div className={styles.Header}>
                <PagesFirstSection
                    title={t("Dashboard.SpringPortfolio.title")}
                    subtitle={t("Dashboard.SpringPortfolio.subtitle")}
                    caption={t("Dashboard.SpringPortfolio.computedAt", {
                        date: formatComputedAt(portfolio.computedAt, i18n.resolvedLanguage),
                    })}
                />

                <PortfolioSummary
                    applicationsTotal={portfolio.applicationsTotal}
                    rows={[
                        {
                            count: portfolio.applicationsFullyOssSupported,
                            ossSupported: true,
                            hint: t("Dashboard.SpringPortfolio.supportedHint"),
                        },
                        {
                            count: Math.max(portfolio.applicationsTotal - portfolio.applicationsFullyOssSupported, 0),
                            ossSupported: false,
                            hint: t("Dashboard.SpringPortfolio.unsupportedHint"),
                        },
                    ]}
                />
            </div>

            <div className={styles.CardsWrapper}>
                <PlatformDistributionCard distribution={portfolio.springBoot} />
                <PlatformDistributionCard distribution={portfolio.springFramework} />
            </div>

            {portfolio.linesInUse.length > 0 && <MaintenanceLadder entries={portfolio.linesInUse} />}

            <ApplicationsInUse />
        </>
    );
};

export default DashboardSpringPortfolio;
