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

import { ERoles, EUserOrigin, EUserStatus, type IUser } from "@/models";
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
        roles: [ERoles.VIEWER],
    };
    const roles = [
        { id: "viewer-id", name: "VIEWER", membersCount: 1, description: "" },
        { id: "editor-id", name: "EDITOR", membersCount: 0, description: "" },
    ];

    it("Keeps the current role by ID when editing profile fields", () => {
        // when.
        const request = userUpdateFrom(user, roles, { firstName: "Alice" });

        // then.
        expect(request).toMatchObject({ firstName: "Alice", roleIds: ["viewer-id"] });
        expect(request).not.toHaveProperty("roles");
    });

    it("Sends the selected role ID when replacing roles", () => {
        // when.
        const request = userUpdateFrom(user, roles, { roles: ["EDITOR"] });

        // then.
        expect(request?.roleIds).toEqual(["editor-id"]);
    });

    it("Rejects a partial assignment when a role is missing from the feed", () => {
        // when.
        const request = userUpdateFrom(user, roles, { roles: ["EDITOR", "MISSING"] });

        // then.
        expect(request).toBeNull();
    });
});
