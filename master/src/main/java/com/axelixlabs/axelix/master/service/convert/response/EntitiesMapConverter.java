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
package com.axelixlabs.axelix.master.service.convert.response;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.metadata.AssociationProblem;
import com.axelixlabs.axelix.common.contract.metadata.FlaggedAssociation;
import com.axelixlabs.axelix.common.contract.metadata.JpaEntities;
import com.axelixlabs.axelix.common.contract.metadata.MappedEntity;
import com.axelixlabs.axelix.master.api.external.response.EntitiesMapResponse;
import com.axelixlabs.axelix.master.api.external.response.EntitiesMapResponse.Entity;
import com.axelixlabs.axelix.master.api.external.response.EntitiesMapResponse.Finding;
import com.axelixlabs.axelix.master.domain.findings.AxelixFinding;
import com.axelixlabs.axelix.master.domain.findings.FindingId;
import com.axelixlabs.axelix.master.domain.findings.FindingRegistry;

/**
 * Resolves the JPA mapping problems reported by the starter against the Master's findings catalog.
 */
@Service
public class EntitiesMapConverter implements Converter<JpaEntities, EntitiesMapResponse> {

    private static final FindingId ORDINAL_ENUM = new FindingId("AXLX-1107");
    private static final FindingId LEGACY_TEMPORAL = new FindingId("AXLX-1108");

    @Override
    public @NonNull EntitiesMapResponse convertNonNull(@NonNull JpaEntities source) {
        return new EntitiesMapResponse(
                source.getEntities().stream().map(this::convertEntity).toList());
    }

    public Entity convertEntity(MappedEntity source) {
        List<Finding> findings = new ArrayList<>();
        addAttributeFindings(findings, source.getOrdinalEnumAttributes(), ORDINAL_ENUM);
        addAttributeFindings(findings, source.getLegacyTemporalAttributes(), LEGACY_TEMPORAL);

        for (FlaggedAssociation flagged : source.getFlaggedAssociations()) {
            String member = flagged.getAssociation().getField();
            for (AssociationProblem problem : flagged.getProblems()) {
                findings.add(finding(findingId(problem), member));
            }
        }

        return new Entity(
                source.getName(),
                source.getTable(),
                source.getAssociationsCount(),
                source.getOrdinalEnumAttributes(),
                source.getLegacyTemporalAttributes(),
                source.getFlaggedAssociations(),
                findings);
    }

    private void addAttributeFindings(List<Finding> findings, @Nullable List<String> attributes, FindingId id) {
        if (attributes != null) {
            for (String member : attributes) {
                findings.add(finding(id, member));
            }
        }
    }

    private FindingId findingId(AssociationProblem problem) {
        return switch (problem) {
            case EAGER_FETCHING -> new FindingId("AXLX-1100");
            case INEFFECTIVE_LAZY_ONE_TO_ONE -> new FindingId("AXLX-1101");
            case LIST_BACKED_MANY_TO_MANY -> new FindingId("AXLX-1102");
            case CASCADE_REMOVE_OR_ALL -> new FindingId("AXLX-1103");
            case UNIDIRECTIONAL_ONE_TO_MANY -> new FindingId("AXLX-1104");
            case ACCESSED_IN_TO_STRING -> new FindingId("AXLX-1105");
            case ACCESSED_IN_EQUALS_OR_HASH_CODE -> new FindingId("AXLX-1106");
        };
    }

    private Finding finding(FindingId id, String member) {
        AxelixFinding finding = FindingRegistry.getFinding(id);
        return new Finding(
                id.value(), finding.technology(), finding.title(), finding.concern(), finding.rationale(), member);
    }
}
