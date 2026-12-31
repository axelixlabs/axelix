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

import { abbreviatePackages, filterSpringBatchJobs, formatItemCounts } from "@/helpers";
import { ESpringBatchJobType, type ISpringBatchJob } from "@/models";

const job = (name: string, beanName: string): ISpringBatchJob => ({
    name: name,
    beanName: beanName,
    className: "org.springframework.batch.core.job.SimpleJob",
    type: ESpringBatchJobType.SIMPLE,
    successRate: 100,
    restartable: true,
    incrementer: null,
    validator: null,
    steps: [],
    nextParameters: [],
    runningExecutions: [],
});

describe("filterSpringBatchJobs", () => {
    const settlement = job("dailySettlementJob", "settlementBean");
    const invoice = job("invoiceGenerationJob", "com.example.InvoiceJobConfig");

    it("matches the job name and the bean name, ignoring case and surrounding spaces", () => {
        expect(filterSpringBatchJobs([settlement, invoice], " DAILY ")).toEqual([settlement]);
        expect(filterSpringBatchJobs([settlement, invoice], "invoicejobconfig")).toEqual([invoice]);
    });

    it("returns every job for an empty search and none for an unknown one", () => {
        expect(filterSpringBatchJobs([settlement, invoice], "")).toEqual([settlement, invoice]);
        expect(filterSpringBatchJobs([settlement, invoice], "unknown")).toEqual([]);
    });
});

describe("abbreviatePackages", () => {
    it("keeps only the first letter of every package", () => {
        expect(abbreviatePackages("com.example.batch.JobConfig$Inner")).toBe("c.e.b.JobConfig$Inner");
    });

    it("leaves a plain bean name as is", () => {
        expect(abbreviatePackages("settlementJob")).toBe("settlementJob");
    });
});

describe("formatItemCounts", () => {
    it("joins the read, write and skip counts, formatted for the language", () => {
        expect(formatItemCounts({ readCount: 13312, writeCount: 13309, skipCount: 3 }, "en")).toBe(
            "13,312 / 13,309 / 3",
        );
    });
});
