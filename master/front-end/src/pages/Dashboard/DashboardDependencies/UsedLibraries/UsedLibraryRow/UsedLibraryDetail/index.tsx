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
import { Tabs } from "antd";
import { useState } from "react";
import { useTranslation } from "react-i18next";

import type { IUsedLibrary, TRiskySupportStatus } from "@/models";

import { LibraryApplications } from "./LibraryApplications";
import { LibraryStatus } from "./LibraryStatus";
import { LibraryVersions } from "./LibraryVersions";
import styles from "./styles.module.css";

type TLibraryDetailTab = "status" | "versions" | "applications";

interface IProps {
    usedLibrary: IUsedLibrary;

    /**
     * The status of the library when it is a risky one. Only those have a Status tab.
     */
    riskyStatus: TRiskySupportStatus | null;
}

export const UsedLibraryDetail = ({ usedLibrary, riskyStatus }: IProps) => {
    const { t } = useTranslation();

    const [activeTab, setActiveTab] = useState<TLibraryDetailTab>(riskyStatus ? "status" : "versions");
    const [selectedVersion, setSelectedVersion] = useState<string>();

    const showVersionApplications = (version: string) => {
        setSelectedVersion(version);
        setActiveTab("applications");
    };

    const statusTab = {
        key: "status",
        label: t("Dashboard.Dependencies.detail.statusTab"),
        children: <LibraryStatus usedLibrary={usedLibrary} />,
    };

    const versionsTab = {
        key: "versions",
        label: (
            <span className={styles.TabLabel}>
                {t("Dashboard.Dependencies.detail.versionsTab")}
                <span className={styles.TabCount}>{usedLibrary.versions.length}</span>
            </span>
        ),
        children: <LibraryVersions usedLibrary={usedLibrary} onVersionSelect={showVersionApplications} />,
    };

    const applicationsTab = {
        key: "applications",
        label: (
            <span className={styles.TabLabel}>
                {t("Dashboard.Dependencies.detail.applicationsTab")}
                <span className={styles.TabCount}>{usedLibrary.applicationCount}</span>
            </span>
        ),
        children: activeTab === "applications" && (
            <LibraryApplications usedLibrary={usedLibrary} initialVersion={selectedVersion} />
        ),
    };

    return (
        <>
            <div className={styles.MainWrapper}>
                <Tabs
                    size="small"
                    activeKey={activeTab}
                    onChange={(key) => {
                        setSelectedVersion(undefined);
                        setActiveTab(key as TLibraryDetailTab);
                    }}
                    items={riskyStatus ? [statusTab, versionsTab, applicationsTab] : [versionsTab, applicationsTab]}
                />
            </div>
        </>
    );
};
