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

import { SliceFilter } from "@/components";
import {
    formatSpringSliceRange,
    getSpringSliceVersions,
    isSpringSliceFullRange,
    normalizeSpringSlice,
    platformFullName,
} from "@/helpers";
import { EFrameworkSupportStatus, type ISpringPortfolioApplication, type ISpringSlice } from "@/models";

import { SpringSliceForm } from "./SpringSliceForm";

interface IProps {
    applications: ISpringPortfolioApplication[];
    slice: ISpringSlice | null;
    onChange: (slice: ISpringSlice | null) => void;
}

export const SpringSliceFilter = ({ applications, slice, onChange }: IProps) => {
    const { t } = useTranslation();

    const changeSlice = (nextSlice: ISpringSlice | null): void => {
        onChange(nextSlice && normalizeSpringSlice(applications, nextSlice));
    };

    const hasRange = !!slice && !isSpringSliceFullRange(applications, slice);
    const hasStatus = !!slice && slice.status !== "ALL";

    const clearRange = (): void => {
        if (slice) {
            const versions = getSpringSliceVersions(applications, slice.platform);
            onChange(
                normalizeSpringSlice(applications, { ...slice, from: versions[0], to: versions[versions.length - 1] }),
            );
        }
    };

    const clearStatus = (): void => {
        if (slice) {
            onChange(normalizeSpringSlice(applications, { ...slice, status: "ALL" }));
        }
    };

    const tags = [
        ...(slice && hasRange
            ? [
                  {
                      key: "range",
                      label: `${platformFullName(slice.platform)} ${formatSpringSliceRange(slice.from, slice.to)}`,
                      onClear: clearRange,
                  },
              ]
            : []),
        ...(slice && hasStatus
            ? [
                  {
                      key: "status",
                      label:
                          slice.status === EFrameworkSupportStatus.OSS_SUPPORTED
                              ? t("Dashboard.SpringPortfolio.ossSupported")
                              : t("Dashboard.SpringPortfolio.windowClosed"),
                      onClear: clearStatus,
                  },
              ]
            : []),
    ];

    return (
        <>
            <SliceFilter
                label={t("Dashboard.SpringPortfolio.springSlice")}
                tags={tags}
                renderForm={(close) => (
                    <SpringSliceForm
                        applications={applications}
                        slice={slice}
                        onApply={changeSlice}
                        onClear={() => changeSlice(null)}
                        onClose={close}
                    />
                )}
            />
        </>
    );
};
