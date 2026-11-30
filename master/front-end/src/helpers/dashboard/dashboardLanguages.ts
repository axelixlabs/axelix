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
import type { IJdkApplication, IJdkSlice, TJdkSliceStatus } from "@/models";
import { JDK_VENDOR_SHORT_NAMES } from "@/utils";

export const getJdkSliceVersions = (applications: IJdkApplication[]): string[] => {
    return [...new Set(applications.map((application) => application.javaRelease))]
        .sort((left, right) => left - right)
        .map(String);
};

export const getJdkVendorShortName = (vendor: string): string => {
    return JDK_VENDOR_SHORT_NAMES[vendor] ?? vendor;
};

export const getJdkSliceVendors = (applications: IJdkApplication[]): string[] => {
    return [...new Set(applications.map((application) => application.jdkVendor))];
};

const jdkSliceStatusOf = (application: IJdkApplication): TJdkSliceStatus => {
    if (application.ossSupported === null) {
        return "UNKNOWN";
    }

    return application.ossSupported ? "SUPPORTED" : "ENDED";
};

export const matchesJdkSlice = (application: IJdkApplication, slice: IJdkSlice): boolean => {
    return (
        application.javaRelease >= Number(slice.from) &&
        application.javaRelease <= Number(slice.to) &&
        (slice.vendors.length === 0 || slice.vendors.includes(application.jdkVendor)) &&
        (slice.status === "ALL" || slice.status === jdkSliceStatusOf(application))
    );
};

export const isJdkSliceFullRange = (applications: IJdkApplication[], slice: IJdkSlice): boolean => {
    const versions = getJdkSliceVersions(applications);

    return slice.from === versions[0] && slice.to === versions[versions.length - 1];
};

export const normalizeJdkSlice = (applications: IJdkApplication[], slice: IJdkSlice): IJdkSlice | null => {
    return slice.status === "ALL" && slice.vendors.length === 0 && isJdkSliceFullRange(applications, slice)
        ? null
        : slice;
};
