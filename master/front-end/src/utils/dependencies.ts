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
import {
    DependencyEcosystem,
    DependencySupportStatus,
    EFrameworkSupportStatus,
    type TRiskySupportStatus,
} from "@/models";

export const RISKY_SUPPORT_STATUS_ORDER: TRiskySupportStatus[] = [
    DependencySupportStatus.Sunset,
    DependencySupportStatus.Maintenance,
    DependencySupportStatus.Dormant,
];

export const DEPENDENCY_ECOSYSTEM_ORDER: DependencyEcosystem[] = [
    DependencyEcosystem.Persistence,
    DependencyEcosystem.Serialization,
    DependencyEcosystem.Logging,
    DependencyEcosystem.Observability,
    DependencyEcosystem.Resilience,
    DependencyEcosystem.Security,
    DependencyEcosystem.Messaging,
    DependencyEcosystem.Web,
    DependencyEcosystem.Testing,
    DependencyEcosystem.Other,
];

export const supportSignalLabelKey: Record<DependencySupportStatus, string> = {
    [DependencySupportStatus.Sunset]: "DependenciesAnalyzer.statuses.SUNSET",
    [DependencySupportStatus.Maintenance]: "DependenciesAnalyzer.statuses.MAINTENANCE",
    [DependencySupportStatus.Dormant]: "DependenciesAnalyzer.statuses.DORMANT",
    [DependencySupportStatus.Active]: "DependenciesAnalyzer.statuses.ACTIVE",
};

export const supportSignalColor: Record<TRiskySupportStatus, string> = {
    [DependencySupportStatus.Sunset]: "#b42318",
    [DependencySupportStatus.Maintenance]: "#b54708",
    [DependencySupportStatus.Dormant]: "#faad14",
};

export const dependencyEcosystemLabelKey: Record<DependencyEcosystem, string> = {
    [DependencyEcosystem.Persistence]: "DependenciesAnalyzer.ecosystems.PERSISTENCE",
    [DependencyEcosystem.Serialization]: "DependenciesAnalyzer.ecosystems.SERIALIZATION",
    [DependencyEcosystem.Logging]: "DependenciesAnalyzer.ecosystems.LOGGING",
    [DependencyEcosystem.Observability]: "DependenciesAnalyzer.ecosystems.OBSERVABILITY",
    [DependencyEcosystem.Resilience]: "DependenciesAnalyzer.ecosystems.RESILIENCE",
    [DependencyEcosystem.Security]: "DependenciesAnalyzer.ecosystems.SECURITY",
    [DependencyEcosystem.Messaging]: "DependenciesAnalyzer.ecosystems.MESSAGING",
    [DependencyEcosystem.Web]: "DependenciesAnalyzer.ecosystems.WEB",
    [DependencyEcosystem.Testing]: "DependenciesAnalyzer.ecosystems.TESTING",
    [DependencyEcosystem.Other]: "DependenciesAnalyzer.ecosystems.OTHER",
};

export const frameworkSupportStatusLabelKey: Record<EFrameworkSupportStatus, string> = {
    [EFrameworkSupportStatus.OSS_SUPPORTED]: "DependenciesAnalyzer.frameworkStatus.OSS_SUPPORTED",
    [EFrameworkSupportStatus.OUT_OF_OSS_MAINTENANCE]: "DependenciesAnalyzer.frameworkStatus.OUT_OF_OSS_MAINTENANCE",
};

export const frameworkSupportConsequenceKey: Record<EFrameworkSupportStatus, string> = {
    [EFrameworkSupportStatus.OSS_SUPPORTED]: "DependenciesAnalyzer.consequences.OSS_SUPPORTED",
    [EFrameworkSupportStatus.OUT_OF_OSS_MAINTENANCE]: "DependenciesAnalyzer.consequences.OUT_OF_OSS_MAINTENANCE",
};

export const DEPENDENCY_DATE_FORMAT = "DD MMM YYYY";

export const DEPENDENCY_MONTH_FORMAT = "MMM YYYY";
