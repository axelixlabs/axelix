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

import { getEntityFindings } from "@/helpers";
import { EAttributeProblem, type IMappedEntity } from "@/models";

describe("getEntityFindings", () => {
    const entity: IMappedEntity = { name: "Order", table: "orders", flaggedAssociations: [] };

    it("reports each legacy date or time attribute alongside other findings", () => {
        // given.
        const order = {
            ...entity,
            ordinalEnumAttributes: ["status"],
            legacyTemporalAttributes: ["createdAt", "dueOn"],
        };

        // when.
        const findings = getEntityFindings(order);

        // then.
        expect(findings).toEqual([
            { check: EAttributeProblem.ORDINAL_ENUM, location: "attribute", member: "status" },
            { check: EAttributeProblem.LEGACY_TEMPORAL, location: "attribute", member: "createdAt" },
            { check: EAttributeProblem.LEGACY_TEMPORAL, location: "attribute", member: "dueOn" },
        ]);
    });

    it("handles older starters that omit the legacy date and time check", () => {
        // given.
        const order = { ...entity, ordinalEnumAttributes: ["status"] };

        // when.
        const findings = getEntityFindings(order);

        // then.
        expect(findings).toEqual([{ check: EAttributeProblem.ORDINAL_ENUM, location: "attribute", member: "status" }]);
    });
});
