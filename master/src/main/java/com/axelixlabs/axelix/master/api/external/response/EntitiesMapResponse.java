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
package com.axelixlabs.axelix.master.api.external.response;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.metadata.FlaggedAssociation;
import com.axelixlabs.axelix.master.domain.findings.Concern;
import com.axelixlabs.axelix.master.domain.findings.Technology;

/**
 * JPA entities reported by the starter and the findings for their mapped members.
 */
public record EntitiesMapResponse(List<Entity> entities) {

    public record Entity(
            String name,
            String table,
            @Nullable Integer associationsCount,
            @Nullable List<String> ordinalEnumAttributes,
            @Nullable List<String> legacyTemporalAttributes,
            List<FlaggedAssociation> flaggedAssociations,
            List<Finding> findings) {}

    /**
     * A catalog recommendation for one association or persistent attribute of the entity.
     */
    public record Finding(
            String findingId, Technology technology, String title, Concern concern, String rationale, String member) {}
}
