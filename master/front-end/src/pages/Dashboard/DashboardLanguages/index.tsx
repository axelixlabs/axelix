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
import { type ILanguagesProfileResponseBody, StatefulRequest } from "@/models";
import { getLanguagesProfileData } from "@/services";
import { JDK_APPLICATIONS_MOCK, JDK_MAINTENANCE_WINDOW_MOCK } from "@/utils";

import { ApplicationsInUse } from "./ApplicationsInUse";
import { JavaCards } from "./JavaCards";
import { JdkMaintenanceWindow } from "./JdkMaintenanceWindow";
import styles from "./styles.module.css";

const DashboardLanguages = () => {
    const { t, i18n } = useTranslation();
    const [languagesProfile, setLanguagesProfile] = useState(StatefulRequest.loading<ILanguagesProfileResponseBody>());

    useEffect(() => {
        fetchData(setLanguagesProfile, () => getLanguagesProfileData());
    }, []);

    if (languagesProfile.loading) {
        return <Loader />;
    }

    if (languagesProfile.error) {
        return <EmptyHandler isEmpty />;
    }

    const { applicationsOnLts, applicationsOnNonLts, javaReleases, jdkVendors, computedAt } =
        languagesProfile.response!;

    const applicationsTotal = applicationsOnLts + applicationsOnNonLts;

    if (applicationsTotal === 0) {
        return (
            <>
                <PagesFirstSection
                    title={t("Dashboard.Languages.title")}
                    subtitle={t("Dashboard.Languages.subtitle")}
                />

                <DashboardNoData />
            </>
        );
    }

    return (
        <>
            <div className={styles.FirstSectionWrapper}>
                <PagesFirstSection
                    title={t("Dashboard.Languages.title")}
                    subtitle={t("Dashboard.Languages.subtitle")}
                    caption={t("Dashboard.Languages.computedAt", {
                        date: formatComputedAt(computedAt, i18n.resolvedLanguage),
                    })}
                />

                <PortfolioSummary
                    applicationsTotal={JDK_APPLICATIONS_MOCK.length}
                    rows={[
                        {
                            count: JDK_APPLICATIONS_MOCK.filter(({ ossSupported }) => ossSupported === true).length,
                            ossSupported: true,
                            hint: t("Dashboard.Languages.supportedHint"),
                        },
                        {
                            count: JDK_APPLICATIONS_MOCK.filter(({ ossSupported }) => ossSupported === false).length,
                            ossSupported: false,
                            hint: t("Dashboard.Languages.endedHint"),
                        },
                        {
                            count: JDK_APPLICATIONS_MOCK.filter(({ ossSupported }) => ossSupported === null).length,
                            ossSupported: null,
                            hint: t("Dashboard.Languages.unknownHint"),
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

            <JdkMaintenanceWindow vendors={JDK_MAINTENANCE_WINDOW_MOCK} />

            <ApplicationsInUse javaReleases={javaReleases} jdkVendors={jdkVendors} />
        </>
    );
};

export default DashboardLanguages;
