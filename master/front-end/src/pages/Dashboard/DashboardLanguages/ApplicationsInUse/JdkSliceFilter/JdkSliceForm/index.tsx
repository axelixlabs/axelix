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
import { getJdkSliceVendors, getJdkSliceVersions } from "@/helpers";
import type { IJdkApplication, IJdkSlice, TJdkSliceStatus } from "@/models";
import { LANGUAGES_UNKNOWN_COLOR } from "@/utils";

import styles from "./styles.module.css";

interface IProps {
    applications: IJdkApplication[];
    vendorColors: Map<string, string>;
    slice: IJdkSlice | null;
    onApply: (slice: IJdkSlice) => void;
    onClear: () => void;
    onClose: () => void;
}

export const JdkSliceForm = ({ applications, vendorColors, slice, onApply, onClear, onClose }: IProps) => {
    const { t } = useTranslation();

    const versions = getJdkSliceVersions(applications);

    const [draft, setDraft] = useState<IJdkSlice>(
        () => slice ?? { from: versions[0], to: versions[versions.length - 1], vendors: [], status: "ALL" },
    );

    const toggleVendor = (vendor: string): void => {
        setDraft({
            ...draft,
            vendors: draft.vendors.includes(vendor)
                ? draft.vendors.filter((item) => item !== vendor)
                : [...draft.vendors, vendor],
        });
    };

    return (
        <>
            <SliceForm
                title={t("Dashboard.Languages.jdkSlice")}
                description={t("Dashboard.Languages.jdkSliceDescription")}
                style={{ "--tp-versions-count": versions.length } as CSSProperties}
                onApply={() => onApply(draft)}
                onClear={onClear}
                onClose={onClose}
                sections={[
                    {
                        key: "range",
                        content: (
                            <VersionRange
                                versions={versions}
                                from={draft.from}
                                to={draft.to}
                                onChange={(from, to) => setDraft({ ...draft, from, to })}
                            />
                        ),
                    },
                    {
                        key: "vendors",
                        caption: t("Dashboard.Languages.columns.jdkVendor"),
                        content: (
                            <div className={styles.Vendors}>
                                {getJdkSliceVendors(applications).map((vendor) => (
                                    <button
                                        key={vendor}
                                        type="button"
                                        aria-pressed={draft.vendors.includes(vendor)}
                                        onClick={() => toggleVendor(vendor)}
                                        className={`TextUltraSmall ${styles.Vendor} ${draft.vendors.includes(vendor) ? styles.VendorSelected : ""}`}
                                    >
                                        <span
                                            className={styles.Dot}
                                            style={{
                                                backgroundColor: vendorColors.get(vendor) ?? LANGUAGES_UNKNOWN_COLOR,
                                            }}
                                        />
                                        {vendor}
                                    </button>
                                ))}
                            </div>
                        ),
                    },
                    {
                        key: "status",
                        caption: t("Dashboard.Languages.columns.status"),
                        content: (
                            <Segmented<TJdkSliceStatus>
                                block
                                value={draft.status}
                                onChange={(status) => setDraft({ ...draft, status })}
                                options={[
                                    { value: "ALL", label: t("MultiSelectFilter.all") },
                                    {
                                        value: "SUPPORTED",
                                        label: <OssChip ossSupported className={styles.StatusChip} />,
                                        title: t("Dashboard.Languages.statusSupported"),
                                    },
                                    {
                                        value: "ENDED",
                                        label: <OssChip ossSupported={false} className={styles.StatusChip} />,
                                        title: t("Dashboard.Languages.statusEnded"),
                                    },
                                    {
                                        value: "UNKNOWN",
                                        label: <OssChip ossSupported={null} className={styles.StatusChip} />,
                                        title: t("Dashboard.Languages.statusUnknown"),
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
