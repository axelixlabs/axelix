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
import { Select } from "antd";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";

import { ApplicationsFooter, Loader, PageSearch } from "@/components";
import { fetchData } from "@/helpers";
import { type IDependencyApplicationsResponseBody, type IUsedLibrary, StatefulRequest } from "@/models";
import { getDashboardDependencyApplications } from "@/services";
import { DEPENDENCY_HEALTH_PAGE_SIZE } from "@/utils";

import styles from "./styles.module.css";

interface IProps {
    usedLibrary: IUsedLibrary;
    initialVersion?: string;
}

export const LibraryApplications = ({ usedLibrary, initialVersion }: IProps) => {
    const { t } = useTranslation();
    const [search, setSearch] = useState("");
    const [fromVersion, setFromVersion] = useState(initialVersion);
    const [toVersion, setToVersion] = useState(initialVersion);
    const [page, setPage] = useState(1);
    const [request, setRequest] = useState(StatefulRequest.loading<IDependencyApplicationsResponseBody>());
    const { groupId, artifactId } = usedLibrary.library;

    useEffect(() => {
        let stale = false;
        setRequest(StatefulRequest.loading());
        fetchData<IDependencyApplicationsResponseBody>(
            (update) => !stale && setRequest(update),
            () =>
                getDashboardDependencyApplications({
                    groupId,
                    artifactId,
                    fromVersion,
                    toVersion,
                    search: search.trim() || undefined,
                    page: page - 1,
                    size: DEPENDENCY_HEALTH_PAGE_SIZE,
                }),
        );
        return () => {
            stale = true;
        };
    }, [groupId, artifactId, fromVersion, toVersion, search, page]);

    // The API already orders these versions newest first using Maven version ordering.
    const versions = usedLibrary.versions.map(({ version }) => version).reverse();
    const fields = [
        { key: "fromVersion", value: fromVersion, setValue: setFromVersion },
        { key: "toVersion", value: toVersion, setValue: setToVersion },
    ] as const;
    const response = request.response;

    return (
        <div>
            <div className={styles.Filters}>
                <label className={styles.Field}>
                    {t("Dashboard.Dependencies.detail.applicationSearch")}
                    <PageSearch
                        removeBottomGutter
                        setSearch={(value) => {
                            setSearch(value);
                            setPage(1);
                        }}
                    />
                </label>
                {fields.map(({ key, value, setValue }) => (
                    <label className={styles.Field} key={key}>
                        {t(`Dashboard.Dependencies.detail.${key}`)}
                        <Select
                            allowClear
                            aria-label={t(`Dashboard.Dependencies.detail.${key}`)}
                            placeholder={t("Dashboard.Dependencies.detail.anyVersion")}
                            value={value}
                            onChange={(next: string | undefined) => {
                                setValue(next);
                                setPage(1);
                            }}
                            options={versions.map((version, index) => ({
                                value: version,
                                label: version,
                                disabled:
                                    key === "fromVersion"
                                        ? toVersion !== undefined && index > versions.indexOf(toVersion)
                                        : fromVersion !== undefined && index < versions.indexOf(fromVersion),
                            }))}
                        />
                    </label>
                ))}
            </div>
            {request.loading && <Loader />}
            {request.error && <p role="alert">{t("Dashboard.Dependencies.detail.applicationLoadError")}</p>}
            {response && (
                <>
                    <table className={styles.Table}>
                        <thead>
                            <tr>
                                <th>{t("Dashboard.JavaPortfolio.columns.application")}</th>
                                <th>{t("Dashboard.Dependencies.detail.resolvedVersions")}</th>
                            </tr>
                        </thead>
                        <tbody>
                            {response.applications.map(({ applicationId, resolvedVersions }) => {
                                const name = applicationId.groupId
                                    ? `${applicationId.groupId}:${applicationId.artifactId}`
                                    : applicationId.artifactId;
                                return (
                                    <tr key={name}>
                                        <td>{name}</td>
                                        <td>{resolvedVersions.join(", ")}</td>
                                    </tr>
                                );
                            })}
                        </tbody>
                    </table>
                    <ApplicationsFooter
                        page={response.page + 1}
                        pageSize={response.size}
                        shownApplications={response.applications.length}
                        matchingApplications={response.matchingApplications}
                        onPageChange={setPage}
                    />
                </>
            )}
        </div>
    );
};
