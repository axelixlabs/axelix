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
import { describe, expect, it, vi } from "vitest";

import { apiFetch } from "@/api";
import { EUserOrigin, EUserStatus, type IUser } from "@/models";
import { userUpdateFrom } from "@/pages/UserProfile/userUpdate";
import { getUsers } from "@/services/users";

vi.mock("@/api", () => ({ apiFetch: { get: vi.fn() } }));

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
});

describe("getUsers", () => {
    it("Sends the selected role IDs to the users feed", () => {
        // when.
        getUsers(0, "", { roleIds: ["audit-id"], statuses: [], userOrigins: [] });

        // then.
        expect(apiFetch.get).toHaveBeenCalledWith(
            "users/feed",
            expect.objectContaining({ params: expect.objectContaining({ role: ["audit-id"] }) }),
        );
    });
});
