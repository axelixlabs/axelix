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
import type { IJdkSlice, IJdkVendorSupport, JavaPortfolioApplication, JdkReleaseLine } from "@/models";
import { JDK_VENDOR_SHORT_NAMES } from "@/utils";

export const getJdkVendorShortName = (vendor: string): string => {
    return JDK_VENDOR_SHORT_NAMES[vendor] ?? vendor;
};

export const countJdkSupport = (lines: JdkReleaseLine[]): IJdkVendorSupport => {
    const counts = { supported: 0, ended: 0, noData: 0 };
    for (const { ossSupported, applicationCount } of lines) {
        if (ossSupported === null) {
            counts.noData += applicationCount;
        } else if (ossSupported) {
            counts.supported += applicationCount;
        } else {
            counts.ended += applicationCount;
        }
    }
    return counts;
};

export const isJdkSliceFullRange = (versions: string[], slice: IJdkSlice): boolean => {
    return slice.from === versions[0] && slice.to === versions[versions.length - 1];
};

export const normalizeJdkSlice = (versions: string[], slice: IJdkSlice): IJdkSlice | null => {
    return slice.status === "ALL" && slice.vendors.length === 0 && isJdkSliceFullRange(versions, slice) ? null : slice;
};

export const jdkApplicationName = ({ groupId, artifactId }: JavaPortfolioApplication): string =>
    groupId ? `${groupId}:${artifactId}` : artifactId;

export const filterJdkApplications = (
    applications: JavaPortfolioApplication[],
    search: string,
    slice: IJdkSlice | null,
) => {
    const query = search.trim().toLowerCase();
    return applications.filter((application) => {
        if (!jdkApplicationName(application).toLowerCase().includes(query)) {
            return false;
        }
        if (!slice) {
            return true;
        }

        const { javaRelease, jdkVendor, ossSupported } = application;
        const status = ossSupported === null ? "UNKNOWN" : ossSupported ? "SUPPORTED" : "ENDED";
        return (
            javaRelease >= Number(slice.from) &&
            javaRelease <= Number(slice.to) &&
            (slice.vendors.length === 0 || slice.vendors.includes(jdkVendor)) &&
            (slice.status === "ALL" || slice.status === status)
        );
    });
};
