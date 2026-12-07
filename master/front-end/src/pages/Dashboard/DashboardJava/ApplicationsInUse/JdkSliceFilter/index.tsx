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
import { formatSpringSliceRange, isJdkSliceFullRange, normalizeJdkSlice } from "@/helpers";
import type { IJdkSlice, TJdkSliceStatus } from "@/models";

import { JdkSliceForm } from "./JdkSliceForm";

interface IProps {
    versions: string[];
    vendorColors: Map<string, string>;
    slice: IJdkSlice | null;
    onChange: (slice: IJdkSlice | null) => void;
}

const STATUS_LABELS: Record<Exclude<TJdkSliceStatus, "ALL">, string> = {
    SUPPORTED: "Dashboard.JavaPortfolio.statusSupported",
    ENDED: "Dashboard.JavaPortfolio.statusEnded",
    UNKNOWN: "Dashboard.JavaPortfolio.statusUnknown",
};

export const JdkSliceFilter = ({ versions, vendorColors, slice, onChange }: IProps) => {
    const { t } = useTranslation();

    const changeSlice = (nextSlice: IJdkSlice | null): void => {
        onChange(nextSlice && normalizeJdkSlice(versions, nextSlice));
    };

    const tags = slice
        ? [
              ...(isJdkSliceFullRange(versions, slice)
                  ? []
                  : [
                        {
                            key: "range",
                            label: `${t("Dashboard.JavaPortfolio.javaTitle")} ${formatSpringSliceRange(slice.from, slice.to)}`,
                            onClear: () =>
                                changeSlice({ ...slice, from: versions[0], to: versions[versions.length - 1] }),
                        },
                    ]),
              ...slice.vendors.map((vendor) => ({
                  key: vendor,
                  label: vendor,
                  onClear: () => changeSlice({ ...slice, vendors: slice.vendors.filter((item) => item !== vendor) }),
              })),
              ...(slice.status === "ALL"
                  ? []
                  : [
                        {
                            key: "status",
                            label: t(STATUS_LABELS[slice.status]),
                            onClear: () => changeSlice({ ...slice, status: "ALL" }),
                        },
                    ]),
          ]
        : [];

    return (
        <>
            <SliceFilter
                label={t("Dashboard.JavaPortfolio.jdkSlice")}
                tags={tags}
                renderForm={(close) => (
                    <JdkSliceForm
                        versions={versions}
                        vendorColors={vendorColors}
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
