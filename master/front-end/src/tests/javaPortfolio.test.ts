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
import { describe, expect, it } from "vitest";

import { filterJdkApplications } from "@/helpers";
import type { IJdkSlice, JavaPortfolioApplication } from "@/models";

describe("Java Portfolio application filters", () => {
    const applications: JavaPortfolioApplication[] = [
        {
            groupId: "org.a",
            artifactId: "worker",
            javaRelease: 17,
            javaVersion: "17.0.12",
            jdkVendor: "Temurin",
            ossSupported: true,
        },
        {
            groupId: "org.b",
            artifactId: "worker",
            javaRelease: 21,
            javaVersion: "21",
            jdkVendor: "Unknown",
            ossSupported: null,
        },
        {
            groupId: "",
            artifactId: "api",
            javaRelease: 17,
            javaVersion: "17",
            jdkVendor: "Temurin",
            ossSupported: false,
        },
    ];
    const slice: IJdkSlice = { from: "17", to: "21", vendors: [], status: "ALL" };

    it.each([
        { search: " ", filter: null, expected: applications },
        { search: " ORG.B:W ", filter: null, expected: [applications[1]] },
        {
            search: "worker",
            filter: { ...slice, to: "17", vendors: ["Temurin"], status: "SUPPORTED" as const },
            expected: [applications[0]],
        },
        { search: "", filter: { ...slice, status: "UNKNOWN" as const }, expected: [applications[1]] },
        { search: "API", filter: { ...slice, status: "ENDED" as const }, expected: [applications[2]] },
        { search: "worker", filter: { ...slice, vendors: ["Other"] }, expected: [] },
    ])("filters by $search and $filter", ({ search, filter, expected }) => {
        expect(filterJdkApplications(applications, search, filter)).toEqual(expected);
    });
});
