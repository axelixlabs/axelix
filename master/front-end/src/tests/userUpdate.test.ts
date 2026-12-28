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

import { ERoleOrigin, EUserOrigin, EUserStatus, type IUser } from "@/models";
import { userUpdateFrom } from "@/pages/UserProfile/userUpdate";

describe("userUpdateFrom", () => {
    const user: IUser = {
        id: "alice-id",
        username: "alice",
        firstName: null,
        lastName: null,
        email: null,
        status: EUserStatus.ACTIVE,
        lastLoginAt: null,
        userOrigin: EUserOrigin.LOCAL,
        roles: ["Audit team"],
    };
    const roles = [
        { id: "audit-id", name: "Audit team", roleOrigin: ERoleOrigin.WEB_UI, membersCount: 1, description: "" },
        { id: "release-id", name: "Release managers", roleOrigin: ERoleOrigin.YAML, membersCount: 0, description: "" },
    ];

    it("Keeps the current role by ID when editing profile fields", () => {
        // when.
        const request = userUpdateFrom(user, roles, { firstName: "Alice" });

        // then.
        expect(request).toMatchObject({ firstName: "Alice", roleIds: ["audit-id"] });
        expect(request).not.toHaveProperty("roles");
    });

    it("Sends the selected role ID when replacing roles", () => {
        // when.
        const request = userUpdateFrom(user, roles, { roles: ["Release managers"] });

        // then.
        expect(request?.roleIds).toEqual(["release-id"]);
    });

    it("Rejects a partial assignment when a role is missing from the feed", () => {
        // when.
        const request = userUpdateFrom(user, roles, { roles: ["Release managers", "MISSING"] });

        // then.
        expect(request).toBeNull();
    });
});
