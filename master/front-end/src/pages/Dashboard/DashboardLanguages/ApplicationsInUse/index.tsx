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
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { ApplicationsFooter, PageSearch } from "@/components";
import { matchesJdkSlice } from "@/helpers";
import type { IJavaReleaseUsage, IJdkSlice, IJdkVendorUsage } from "@/models";
import {
    DONUT_COLORS,
    JDK_APPLICATIONS_MOCK,
    LANGUAGES_APPLICATIONS_PAGE_SIZE,
    LANGUAGES_UNKNOWN_COLOR,
} from "@/utils";

import { ApplicationRow } from "./ApplicationRow";
import { JdkSliceFilter } from "./JdkSliceFilter";
import styles from "./styles.module.css";

interface IProps {
    javaReleases: IJavaReleaseUsage[];
    jdkVendors: IJdkVendorUsage[];
}

export const ApplicationsInUse = ({ javaReleases, jdkVendors }: IProps) => {
    const { t } = useTranslation();
    const [search, setSearch] = useState<string>("");
    const [page, setPage] = useState<number>(1);
    const [slice, setSlice] = useState<IJdkSlice | null>(null);

    const javaReleaseColors = new Map(
        javaReleases.map((release, index) => [release.release, DONUT_COLORS[index % DONUT_COLORS.length]]),
    );
    const jdkVendorColors = new Map(
        jdkVendors.map((vendor, index) => [vendor.vendor, DONUT_COLORS[index % DONUT_COLORS.length]]),
    );

    const query = search.trim().toLowerCase();
    const matchingApplications = JDK_APPLICATIONS_MOCK.filter(
        (application) =>
            application.name.toLowerCase().includes(query) && (!slice || matchesJdkSlice(application, slice)),
    );

    const pageStart = (page - 1) * LANGUAGES_APPLICATIONS_PAGE_SIZE;
    const rows = matchingApplications.slice(pageStart, pageStart + LANGUAGES_APPLICATIONS_PAGE_SIZE);

    return (
        <>
            <div className={styles.MainWrapper}>
                <div className={`TextUltraSmall ${styles.CaptionRow}`}>
                    <span className={styles.Caption}>{t("Dashboard.Languages.applicationsInUseTitle")}</span>
                    <span>{t("Dashboard.Languages.applicationsInUseHint")}</span>
                </div>

                <div className={styles.Table}>
                    <div className={styles.Toolbar}>
                        <PageSearch
                            setSearch={(value) => {
                                setPage(1);
                                setSearch(value);
                            }}
                            addonAfter={`${matchingApplications.length} / ${JDK_APPLICATIONS_MOCK.length}`}
                            removeBottomGutter
                        />
                        <JdkSliceFilter
                            applications={JDK_APPLICATIONS_MOCK}
                            vendorColors={jdkVendorColors}
                            slice={slice}
                            onChange={(nextSlice) => {
                                setPage(1);
                                setSlice(nextSlice);
                            }}
                        />
                    </div>

                    <div className={styles.Scroll}>
                        <div className={`TextUltraSmall ${styles.Row} ${styles.HeaderRow}`}>
                            <span>{t("Dashboard.Languages.columns.application")}</span>
                            <span>{t("Dashboard.Languages.columns.javaVersion")}</span>
                            <span>{t("Dashboard.Languages.columns.jdkVendor")}</span>
                            <span>{t("Dashboard.Languages.columns.status")}</span>
                        </div>

                        {rows.map((application) => (
                            <ApplicationRow
                                key={application.name}
                                application={application}
                                javaReleaseColor={
                                    javaReleaseColors.get(application.javaRelease) ?? LANGUAGES_UNKNOWN_COLOR
                                }
                                jdkVendorColor={jdkVendorColors.get(application.jdkVendor) ?? LANGUAGES_UNKNOWN_COLOR}
                                rowClassName={styles.Row}
                            />
                        ))}

                        {rows.length === 0 && (
                            <div className={`TextSmall ${styles.NoMatch}`}>
                                {t("Dashboard.Languages.noApplicationsMatch")}
                            </div>
                        )}
                    </div>

                    <ApplicationsFooter
                        page={page}
                        pageSize={LANGUAGES_APPLICATIONS_PAGE_SIZE}
                        shownApplications={rows.length}
                        matchingApplications={matchingApplications.length}
                        onPageChange={setPage}
                    />
                </div>
            </div>
        </>
    );
};
