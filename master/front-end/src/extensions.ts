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
import { type ComponentType, type ReactNode, createContext } from "react";

import type { EAuthorities, ILicensing, IUser } from "@/models";

export interface IAdministrationPage {
    /** Path segment under "/administration", also used as the sider menu key. */
    path: string;
    /** Translation key of the sider menu label. */
    labelKey: string;
    /** Icon of the sider menu item. */
    icon: ReactNode;
    /** Authority required to see the page in the sider menu. Shown to everyone when omitted. */
    authority?: EAuthorities;
    /** Rendered for the path and everything below it, so it can declare nested routes. */
    Page: ComponentType;
}

export interface IConsoleExtensions {
    administrationPages?: IAdministrationPage[];
    /** Returns the toggle default and export parameters when obfuscation is available. */
    getHeapDumpObfuscation?: (licensing: ILicensing) =>
        | {
              defaultEnabled: boolean;
              parameters: Record<string, string>;
          }
        | undefined;
    LicenseMenuBadge?: ComponentType<{ licensing: ILicensing }>;
    LicenseDetails?: ComponentType<{ licensing: ILicensing }>;
    LicenseStatusAlert?: ComponentType<{ hideSider: boolean }>;
    /** Extra card of the user profile, rendered between the roles and the permissions. */
    UserProfileSection?: ComponentType<{ user: IUser }>;
}

export const ConsoleExtensionsContext = createContext<IConsoleExtensions>({});
