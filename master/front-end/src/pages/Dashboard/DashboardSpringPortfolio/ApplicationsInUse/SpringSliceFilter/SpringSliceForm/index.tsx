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
import { Segmented } from "antd";
import { type CSSProperties, useState } from "react";
import { useTranslation } from "react-i18next";

import { OssChip, SliceForm, VersionRange } from "@/components";
import { getSpringSliceVersions, getSpringSliceVersionsCount, platformFullName } from "@/helpers";
import {
    EFrameworkSupportStatus,
    type ISpringSlice,
    SpringPlatform,
    type SpringPortfolioApplication,
    type TSpringSliceStatus,
} from "@/models";
import { PLATFORM_ORDER } from "@/utils";

import styles from "./styles.module.css";

interface IProps {
    applications: SpringPortfolioApplication[];
    slice: ISpringSlice | null;
    onApply: (slice: ISpringSlice) => void;
    onClear: () => void;
    onClose: () => void;
}

export const SpringSliceForm = ({ applications, slice, onApply, onClear, onClose }: IProps) => {
    const { t } = useTranslation();

    const [draft, setDraft] = useState<ISpringSlice>(() => {
        const versions = getSpringSliceVersions(applications, SpringPlatform.SpringBoot);

        return (
            slice ?? {
                platform: SpringPlatform.SpringBoot,
                from: versions[0],
                to: versions[versions.length - 1],
                status: "ALL",
            }
        );
    });

    const changePlatform = (platform: SpringPlatform): void => {
        const versions = getSpringSliceVersions(applications, platform);

        setDraft({ ...draft, platform, from: versions[0], to: versions[versions.length - 1] });
    };

    return (
        <>
            <SliceForm
                title={t("Dashboard.SpringPortfolio.springSlice")}
                description={t("Dashboard.SpringPortfolio.springSliceDescription")}
                style={{ "--tp-versions-count": getSpringSliceVersionsCount(applications) } as CSSProperties}
                onApply={() => onApply(draft)}
                onClear={onClear}
                onClose={onClose}
                sections={[
                    {
                        key: "range",
                        content: (
                            <>
                                <Segmented<SpringPlatform>
                                    block
                                    value={draft.platform}
                                    onChange={changePlatform}
                                    options={PLATFORM_ORDER.map((platform) => ({
                                        value: platform,
                                        label: platformFullName(platform),
                                    }))}
                                />

                                <VersionRange
                                    versions={getSpringSliceVersions(applications, draft.platform)}
                                    from={draft.from}
                                    to={draft.to}
                                    onChange={(from, to) => setDraft({ ...draft, from, to })}
                                />
                            </>
                        ),
                    },
                    {
                        key: "status",
                        caption: t("Dashboard.SpringPortfolio.columns.status"),
                        content: (
                            <Segmented<TSpringSliceStatus>
                                block
                                value={draft.status}
                                onChange={(status) => setDraft({ ...draft, status })}
                                options={[
                                    { value: "ALL", label: t("Dashboard.SpringPortfolio.allStatuses") },
                                    {
                                        value: EFrameworkSupportStatus.OSS_SUPPORTED,
                                        label: <OssChip ossSupported className={styles.StatusChip} />,
                                        title: t("Dashboard.SpringPortfolio.ossSupported"),
                                    },
                                    {
                                        value: EFrameworkSupportStatus.OUT_OF_OSS_MAINTENANCE,
                                        label: <OssChip ossSupported={false} className={styles.StatusChip} />,
                                        title: t("Dashboard.SpringPortfolio.windowClosed"),
                                    },
                                ]}
                            />
                        ),
                    },
                ]}
            />
        </>
    );
};
