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

import { filterUsers, roleOptions } from "@/helpers/users";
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
        roles: [{ id: "audit-id", name: "Audit team" }],
    };

    const replacement = {
        id: "new-id",
        name: "Audit team",
        roleOrigin: ERoleOrigin.WEB_UI,
        membersCount: 0,
        description: "",
    };

    it("Keeps the assigned ID when editing profile fields", () => {
        // when.
        const request = userUpdateFrom(user, { firstName: "Alice" });

        // then.
        expect(request).toMatchObject({ firstName: "Alice", roleIds: ["audit-id"] });
        expect(request).not.toHaveProperty("roles");
    });

    it("Replaces the current roles with the selected IDs", () => {
        // when.
        const request = userUpdateFrom(user, { roleIds: ["release-id"] });

        // then.
        expect(request.roleIds).toEqual(["release-id"]);
    });

    it("Preserves all assignments on unrelated edits without a role feed", () => {
        // given.
        const multiple = { ...user, roles: [...user.roles, { id: "other-id", name: "Other" }] };

        // when.
        const request = userUpdateFrom(multiple, { email: "alice@example.com" });

        // then.
        expect(request.roleIds).toEqual(["audit-id", "other-id"]);
    });

    it("Matches a renamed role by ID when another role takes its old name", () => {
        // given.
        const renamed = { ...replacement, id: "audit-id", name: "Compliance" };

        // when.
        const options = roleOptions([replacement, renamed], user.roles);

        // then.
        expect(options).toEqual([replacement, renamed]);
    });

    it("Retains a missing role alongside a new role with the same name", () => {
        // when.
        const options = roleOptions([replacement], user.roles);

        // then.
        expect(options).toMatchObject([{ id: "new-id" }, { id: "audit-id" }]);
    });

    it("Filters by role ID even when two users have the same role label", () => {
        // given.
        const other = { ...user, id: "bob-id", roles: [{ id: "new-id", name: "Audit team" }] };

        // when.
        const result = filterUsers([user, other], "", { roleIds: ["audit-id"], statuses: [], userOrigins: [] });

        // then.
        expect(result).toEqual([user]);
    });
});
