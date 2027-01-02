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
import type { ERoleOrigin, EUserDisplayStatus, EUserOrigin, EUserStatus } from "@/models";

export interface IAssignedRole {
    id: string;
    name: string;
}

export interface IUser {
    /**
     * Unique identifier of the user
     */
    id: string;

    /**
     * First name of the user, which may be null, e.g. when the OIDC provider does not return the claim
     */
    firstName: string | null;

    /**
     * Last name of the user, which may be null, e.g. when the OIDC provider does not return the claim
     */
    lastName: string | null;

    /**
     * Email address of the user, which may be null
     */
    email: string | null;

    /**
     * Status that controls whether the user can log in
     */
    status: EUserStatus;

    /**
     * Last login data of the most recent successful login. null if the user has never logged in
     */
    lastLoginAt: string | null;

    /**
     * Origin of the user account
     */
    userOrigin: EUserOrigin;

    /**
     * The roles granted to this user
     */
    roles: IAssignedRole[];

    /**
     * Login name of the user
     */
    username: string;
}

interface IUserMetrics {
    total: number;
    local: number;
    suspended: number;
    dormant: number;
}

export type { IUserMetrics as UserMetrics };

export interface IUsersFeed {
    users: IUser[];
    page: number;
    size: number;
    totalMatchingCount: number;
    metrics: IUserMetrics;
}

export interface ICurrentUserResponseBody {
    username: string;
    firstName: string | null;
    lastName: string | null;
    roles: string[];
}

export interface ICreateUserFormFields {
    /**
     * First name of the user
     */
    firstName: string | undefined;

    /**
     * Last name of the user
     */
    lastName: string | undefined;

    /**
     * Login name of the user
     */
    username: string;

    /**
     * Email address of the user
     */
    email: string | undefined;

    /**
     * Password of the user
     */
    password: string;

    /**
     * Repeated password, must match the password
     */
    confirmPassword: string;

    /**
     * IDs of the roles granted to this user, as returned by the roles feed.
     */
    roleIds: string[];
}

export interface ICreateUserRequestData {
    /**
     * Login name of the user
     */
    username: string;

    /**
     * First name of the user, which may be null
     */
    firstName: string | null;

    /**
     * Last name of the user, which may be null
     */
    lastName: string | null;

    /**
     * Email address of the user, which may be null
     */
    email: string | null;

    /**
     * Password of the user
     */
    password: string;

    /**
     * IDs of the roles granted to this user, as returned by the roles feed.
     */
    roleIds: string[];
}

export interface IEditUserRequestData {
    /**
     * Unique identifier of the user
     */
    id: string;

    /**
     * Login name of the user
     */
    username: string;

    /**
     * First name of the user, which may be null
     */
    firstName: string | null;

    /**
     * Last name of the user, which may be null
     */
    lastName: string | null;

    /**
     * Email address of the user, which may be null
     */
    email: string | null;

    /**
     * Password of the user
     */
    password: string | null;

    /**
     * IDs of the roles granted to this user, as returned by the roles feed.
     */
    roleIds: string[];
}

export interface IRoleProfile {
    /**
     * Unique identifier of the role
     */
    id: string;

    /**
     * Unique name of the role
     */
    name: string;

    /**
     * Origin of the role
     */
    roleOrigin: ERoleOrigin;

    /**
     * Number of users the role is assigned to
     */
    membersCount: number;

    /**
     * Human-readable description of what the role allows
     */
    description: string;
}

export interface IUsersFilters {
    /**
     * Statuses of the user, as shown in the users list.
     */
    statuses: EUserDisplayStatus[];

    /**
     * IDs of roles to filter by.
     */
    roleIds: string[];

    /**
     * Origins of users account
     */
    userOrigins: EUserOrigin[];
}

export interface IAuthorityProfile {
    /**
     * Unique identifier of the authority
     */
    id: string;

    /**
     * Unique codename of the authority
     */
    codename: string;

    /**
     * Human-readable name of the authority
     */
    displayName: string;

    /**
     * Description of what the authority allows
     */
    description: string;
}

export interface IUserAuthorities {
    /** Authorities granted through any of the user's roles, including inherited roles. */
    effectiveAuthorities: IAuthorityProfile[];

    /** Catalog authorities not granted through any of the user's roles. */
    ungrantedAuthorities: IAuthorityProfile[];
}

export interface IUserProfile {
    /** Managed user details. */
    user: IUser;

    /** Effective and ungranted authorities. */
    authorities: IUserAuthorities;

    /** Available roles for display and assignment. */
    roles: IRoleProfile[];
}
