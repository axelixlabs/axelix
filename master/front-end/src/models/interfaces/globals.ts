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
import type { JSX } from "react";

import type { EInstanceFeature } from "../enums/instanceProfile.ts";
import type { TLoginOption } from "../types/auth.ts";

/**
 * The {@link IRequest} implementation that is stateful, meaning, that it produces
 * some result/state, see the `response` field.
 */
export class StatefulRequest<T> implements IRequest {
    constructor(
        public loading: boolean,
        public error: string,
        public response: T | null,
    ) {}

    public static loading<U>(): StatefulRequest<U> {
        return new StatefulRequest<U>(true, "", null);
    }

    public static success<U>(response: U): StatefulRequest<U> {
        return new StatefulRequest<U>(false, "", response);
    }

    public static error<U>(error: string): StatefulRequest<U> {
        return new StatefulRequest<U>(false, error, null);
    }
}

/**
 * The {@link IRequest} implementation that does not evaluate to any value
 */
export class StatelessRequest implements IRequest {
    constructor(
        public loading: boolean,
        public error: string,
        public completed: boolean,
    ) {}

    public static loading(): StatelessRequest {
        return new StatelessRequest(true, "", false);
    }

    public static inactive(): StatelessRequest {
        return new StatelessRequest(false, "", false);
    }

    public static success(): StatelessRequest {
        return new StatelessRequest(false, "", true);
    }

    public static error(error: string): StatelessRequest {
        return new StatelessRequest(false, error, true);
    }
}

export interface IRequest {
    /**
     * True if a login request is in progress
     */
    loading: boolean;

    /**
     * Error message if login failed, empty string otherwise
     * */
    error: string;
}

export interface IErrorResponse {
    /**
     * Server text used to display a user-friendly notification
     */
    code?: string;
}

export interface IColorPallete {
    /**
     * The primary color
     */
    colorPrimary: string;

    /**
     * The color used when the element is hovered
     */
    colorPrimaryHover: string;

    /**
     * The color used when the element is active
     */
    colorPrimaryActive: string;
}

export interface ISelectOptionData {
    /**
     * The select option value
     */
    value: string;

    /**
     * The select option label
     */
    label: string;
}

export interface IAutocompletionOption {
    /**
     *  The text value for the autocompletion entry
     *  */
    value: string;
}

export interface ILicenseFunction {
    name: string;
    enabled: boolean;
}

export interface ILicensing {
    license: string;
    issuedAt: string | null;
    validUntil: string | null;
    licenseId: string | null;
    issuedTo: string | null;
    source: string | null;
    functions: ILicenseFunction[];
}

export interface IAxelixSettings {
    /**
     * Boolean flag that represents if the MCP server is enabled.
     */
    isMcpServerEnabled: boolean;

    /**
     * Authentication options configured on the backend
     */
    authenticationOptions: TLoginOption[];

    licensing: ILicensing;
}

export interface ISiderMenuItem {
    /**
     * Route path that the menu item links to.
     */
    path: string;

    /**
     * Icon displayed alongside the menu item.
     */
    icon?: JSX.Element;

    /**
     * Label displayed for the menu item.
     */
    label: string;

    /**
     * The feature the page behind this item needs. When the instance does not have it, the item is greyed out and
     * explains why on hover, instead of opening an empty page.
     */
    feature?: EInstanceFeature;
}

export interface IFinding {
    findingId: string;
    category: "CONFIGURATION" | "JPA" | "SPRING_BOOT" | "DEPENDENCIES";
    title: string;
    concern: "SECURITY" | "PERFORMANCE" | "RELIABILITY";
    severity: 1 | 2 | 3 | 4 | 5;
    rationale: string;
}

export interface IDangerousValue extends IFinding {
    /**
     * A safer value to use instead, when one can be suggested.
     */
    alternativeExample?: string;
}
