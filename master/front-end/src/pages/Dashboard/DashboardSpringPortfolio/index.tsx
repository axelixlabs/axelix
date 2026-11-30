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

import { DashboardNoData, EmptyHandler, Loader, PagesFirstSection } from "@/components";
import { fetchData } from "@/helpers";
import { type IDashboardSpringPortfolioResponseBody, StatefulRequest } from "@/models";
import { getDashboardSpringPortfolioData } from "@/services";

import { ApplicationsInUse } from "./ApplicationsInUse";
import { MaintenanceLadder } from "./MaintenanceLadder";
import { PlatformDistributionCard } from "./PlatformDistributionCard";
import { PortfolioSummary } from "./PortfolioSummary";
import { VendorRecommendation } from "./VendorRecommendation";
import styles from "./styles.module.css";

const DashboardSpringPortfolio = () => {
    const { t } = useTranslation();
    const [dashboardSpringPortfolioData, setDashboardSpringPortfolioData] = useState(
        StatefulRequest.loading<IDashboardSpringPortfolioResponseBody>(),
    );

    const [affectedFilterRequest, setAffectedFilterRequest] = useState(0);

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

    const affectedCount = portfolio.applicationsTotal - portfolio.applicationsFullyOssSupported;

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
                />

                <PortfolioSummary
                    applicationsTotal={portfolio.applicationsTotal}
                    applicationsFullyOssSupported={portfolio.applicationsFullyOssSupported}
                />
            </div>

            {affectedCount > 0 && (
                <VendorRecommendation
                    count={affectedCount}
                    onShowAffected={() => setAffectedFilterRequest((value) => value + 1)}
                />
            )}

            <div className={styles.CardsWrapper}>
                <PlatformDistributionCard distribution={portfolio.springBoot} />
                <PlatformDistributionCard distribution={portfolio.springFramework} />
            </div>

            {portfolio.linesInUse.length > 0 && <MaintenanceLadder entries={portfolio.linesInUse} />}

            <div id="portfolio-applications" tabIndex={-1}>
                <ApplicationsInUse affectedFilterRequest={affectedFilterRequest} />
            </div>
        </>
    );
};

export default DashboardSpringPortfolio;
