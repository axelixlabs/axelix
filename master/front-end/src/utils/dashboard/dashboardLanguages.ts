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
import type { IJdkApplication, IJdkMaintenanceWindowVendor, IJdkVendorSupport } from "@/models";

export const DONUT_COLORS = ["#2DD4BF", "#A78BFA", "#F59E0B", "#FB7185", "#4B9EFF"];

export const LANGUAGES_UNKNOWN_COLOR = "var(--axelix-grey-400)";

export const JDK_LINES_ANCHOR_ID = "jdk-lines";

export const JDK_VENDOR_SHORT_NAMES: Record<string, string> = {
    "Eclipse Temurin": "Temurin",
    "Amazon Corretto": "Corretto",
    "Azul Zulu": "Zulu",
    "BellSoft Liberica": "Liberica",
    "Microsoft Build of OpenJDK": "Microsoft",
    "IBM Semeru": "Semeru",
    "Alibaba Dragonwell": "Dragonwell",
    "Tencent Kona": "Kona",
    "JetBrains Runtime": "JetBrains",
};

export const JDK_VENDOR_SUPPORT_MOCK: Record<string, IJdkVendorSupport> = {
    "Eclipse Temurin": { supported: 5, ended: 2, noData: 0 },
    "Amazon Corretto": { supported: 4, ended: 1, noData: 0 },
    "Azul Zulu": { supported: 2, ended: 0, noData: 0 },
    "Tencent Kona": { supported: 0, ended: 0, noData: 2 },
};

export const JDK_MAINTENANCE_WINDOW_MOCK: IJdkMaintenanceWindowVendor[] = [
    {
        vendor: "Eclipse Temurin",
        lines: [
            {
                release: 26,
                releasedAt: "2026-03-17",
                ossSupportEndsAt: "2026-09-15",
                ossSupported: false,
                applicationCount: 1,
            },
            {
                release: 25,
                releasedAt: "2025-09-16",
                ossSupportEndsAt: "2031-09-30",
                ossSupported: true,
                applicationCount: 1,
            },
            {
                release: 24,
                releasedAt: "2025-03-18",
                ossSupportEndsAt: "2025-09-16",
                ossSupported: false,
                applicationCount: 1,
            },
            {
                release: 17,
                releasedAt: "2021-09-14",
                ossSupportEndsAt: "2027-10-31",
                ossSupported: true,
                applicationCount: 3,
            },
            {
                release: 11,
                releasedAt: "2021-08-01",
                ossSupportEndsAt: "2027-10-31",
                ossSupported: true,
                applicationCount: 1,
            },
        ],
    },
    {
        vendor: "Amazon Corretto",
        lines: [
            {
                release: 26,
                releasedAt: "2026-03-17",
                ossSupportEndsAt: "2026-10-31",
                ossSupported: false,
                applicationCount: 1,
            },
            {
                release: 21,
                releasedAt: "2023-09-19",
                ossSupportEndsAt: "2030-10-31",
                ossSupported: true,
                applicationCount: 1,
            },
            {
                release: 17,
                releasedAt: "2021-09-14",
                ossSupportEndsAt: "2029-10-31",
                ossSupported: true,
                applicationCount: 2,
            },
            {
                release: 11,
                releasedAt: "2019-03-01",
                ossSupportEndsAt: "2032-01-31",
                ossSupported: true,
                applicationCount: 1,
            },
        ],
    },
    {
        vendor: "Azul Zulu",
        lines: [
            {
                release: 21,
                releasedAt: "2023-09-19",
                ossSupportEndsAt: "2031-09-30",
                ossSupported: true,
                applicationCount: 1,
            },
            {
                release: 17,
                releasedAt: "2021-09-14",
                ossSupportEndsAt: "2029-09-30",
                ossSupported: true,
                applicationCount: 1,
            },
        ],
    },
    {
        vendor: "Tencent Kona",
        lines: [
            {
                release: 21,
                releasedAt: "2024-09-01",
                ossSupportEndsAt: null,
                ossSupported: null,
                applicationCount: 1,
            },
            {
                release: 17,
                releasedAt: "2021-11-01",
                ossSupportEndsAt: null,
                ossSupported: null,
                applicationCount: 1,
            },
        ],
    },
];

export const LANGUAGES_APPLICATIONS_PAGE_SIZE = 10;

export const JDK_APPLICATIONS_MOCK: IJdkApplication[] = [
    { name: "com.example:api-gateway", javaRelease: 25, jdkVendor: "Eclipse Temurin", ossSupported: true },
    { name: "com.example:billing-service", javaRelease: 17, jdkVendor: "Eclipse Temurin", ossSupported: true },
    { name: "com.example:reporting-service", javaRelease: 24, jdkVendor: "Eclipse Temurin", ossSupported: false },
    { name: "com.example:user-service", javaRelease: 21, jdkVendor: "Amazon Corretto", ossSupported: true },
    { name: "com.example:shipping-service", javaRelease: 21, jdkVendor: "Azul Zulu", ossSupported: true },
    { name: "com.example:media-service", javaRelease: 17, jdkVendor: "Tencent Kona", ossSupported: null },
    { name: "com.example:payment-service", javaRelease: 17, jdkVendor: "Amazon Corretto", ossSupported: true },
    { name: "com.example:search-service", javaRelease: 26, jdkVendor: "Amazon Corretto", ossSupported: false },
    { name: "com.example:notification-service", javaRelease: 17, jdkVendor: "Amazon Corretto", ossSupported: true },
    { name: "com.example:legacy-billing", javaRelease: 11, jdkVendor: "Eclipse Temurin", ossSupported: true },
    { name: "com.example:inventory-service", javaRelease: 17, jdkVendor: "Eclipse Temurin", ossSupported: true },
    { name: "com.example:order-service", javaRelease: 17, jdkVendor: "Azul Zulu", ossSupported: true },
    { name: "com.example:catalog-service", javaRelease: 17, jdkVendor: "Eclipse Temurin", ossSupported: true },
    { name: "com.example:auth-service", javaRelease: 11, jdkVendor: "Amazon Corretto", ossSupported: true },
    { name: "com.example:analytics-service", javaRelease: 21, jdkVendor: "Tencent Kona", ossSupported: null },
    { name: "com.example:recommendation-service", javaRelease: 26, jdkVendor: "Eclipse Temurin", ossSupported: false },
];
