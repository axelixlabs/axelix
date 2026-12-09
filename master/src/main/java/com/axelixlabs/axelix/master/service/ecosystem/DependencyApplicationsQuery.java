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
package com.axelixlabs.axelix.master.service.ecosystem;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.master.domain.ecosystem.libraries.Library;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/** Application usage filters for a single library, with inclusive Maven version bounds. */
public record DependencyApplicationsQuery(
        Library library,
        @Nullable String search,
        @Nullable String fromVersion,
        @Nullable String toVersion,
        int page,
        int size) {

    public DependencyApplicationsQuery {
        if (library.groupId().isBlank() || library.artifactId().isBlank()) {
            throw new BadRequestException("Both library coordinates are required");
        }
        if (fromVersion != null
                && toVersion != null
                && MavenVersionComparator.INSTANCE.compare(fromVersion, toVersion) > 0) {
            throw new BadRequestException("The lower version bound must not exceed the upper bound");
        }
    }

    boolean matchesVersion(String resolved) {
        return (fromVersion == null || MavenVersionComparator.INSTANCE.compare(resolved, fromVersion) >= 0)
                && (toVersion == null || MavenVersionComparator.INSTANCE.compare(resolved, toVersion) <= 0);
    }
}
