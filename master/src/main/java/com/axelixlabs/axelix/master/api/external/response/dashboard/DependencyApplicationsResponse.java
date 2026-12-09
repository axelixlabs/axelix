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
package com.axelixlabs.axelix.master.api.external.response.dashboard;

import java.util.List;

import com.axelixlabs.axelix.master.domain.ApplicationId;

/** A page of distinct applications whose SBOM resolves the selected library. */
public record DependencyApplicationsResponse(
        List<ApplicationUsage> applications, long matchingApplications, int page, int size) {

    /** The application's identity and the distinct resolved versions matching the filter, newest first. */
    public record ApplicationUsage(ApplicationId applicationId, List<String> resolvedVersions) {}
}
