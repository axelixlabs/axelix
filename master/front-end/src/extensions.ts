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
import { type ComponentType, createContext } from "react";

import type { ILicensing } from "@/models";

export interface IHeapDumpOptionsProps {
    parameters: Record<string, string>;
    onChange: (parameters: Record<string, string>) => void;
}

export interface IConsoleExtensions {
    heapDumpExport?: {
        available: (licensing: ILicensing) => boolean;
        defaults: Record<string, string>;
        Options: ComponentType<IHeapDumpOptionsProps>;
        warningBodyKey: string;
    };
    LicenseMenuBadge?: ComponentType<{ licensing: ILicensing }>;
    LicenseDetails?: ComponentType<{ licensing: ILicensing }>;
    LicenseStatusAlert?: ComponentType<{ hideSider: boolean }>;
}

export const ConsoleExtensionsContext = createContext<IConsoleExtensions>({});
