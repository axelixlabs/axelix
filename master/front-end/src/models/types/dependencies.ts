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
import type { DependencyEcosystem, DependencySupportStatus } from "@/models";

/**
 * A support status that puts the users of a library at risk, i.e. any status except the active one.
 */
export type TRiskySupportStatus = Exclude<DependencySupportStatus, typeof DependencySupportStatus.Active>;

/**
 * The number of applications or libraries per support status, a status without any is absent.
 */
export type TSupportStatusCounts = Partial<Record<DependencySupportStatus, number>>;

/**
 * The support status counts per category, a category without any is absent.
 */
export type TEcosystemSupportStatusCounts = Partial<Record<DependencyEcosystem, TSupportStatusCounts>>;
