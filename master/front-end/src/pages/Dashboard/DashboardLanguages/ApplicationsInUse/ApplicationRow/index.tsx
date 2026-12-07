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
import { useTranslation } from "react-i18next";

import { OssChip } from "@/components";
import type { IJdkApplication } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    application: IJdkApplication;
    javaReleaseColor: string;
    jdkVendorColor: string;
    rowClassName: string;
}

export const ApplicationRow = ({ application, javaReleaseColor, jdkVendorColor, rowClassName }: IProps) => {
    const { t } = useTranslation();

    return (
        <>
            <div className={rowClassName}>
                <span className={`TextSmall ${styles.Name}`}>
                    {application.groupId ? `${application.groupId}:${application.artifactId}` : application.artifactId}
                </span>
                <span className={`TextSmall ${styles.Value}`}>
                    <span className={styles.Dot} style={{ backgroundColor: javaReleaseColor }} />
                    {`${t("Dashboard.Languages.javaTitle")} ${application.javaVersion}`}
                </span>
                <span className={`TextSmall ${styles.Value}`}>
                    <span className={styles.Dot} style={{ backgroundColor: jdkVendorColor }} />
                    {application.jdkVendor}
                </span>
                <span>
                    <OssChip ossSupported={application.ossSupported} />
                </span>
            </div>
        </>
    );
};
