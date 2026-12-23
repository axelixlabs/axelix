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

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.common.contract.metadata.Association;
import com.axelixlabs.axelix.common.contract.metadata.AssociationProblem;
import com.axelixlabs.axelix.common.contract.metadata.FlaggedAssociation;
import com.axelixlabs.axelix.common.contract.metadata.MappedEntity;
import com.axelixlabs.axelix.master.api.external.response.EntitiesMapResponse.Entity;
import com.axelixlabs.axelix.master.api.external.response.EntitiesMapResponse.Finding;
import com.axelixlabs.axelix.master.domain.findings.Concern;
import com.axelixlabs.axelix.master.domain.findings.Technology;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class EntitiesMapConverterTest {

    private final EntitiesMapConverter subject = new EntitiesMapConverter();

    private static Stream<Arguments> associationProblems() {
        return Stream.of(
                Arguments.of(AssociationProblem.EAGER_FETCHING, "AXLX-1100", Concern.PERFORMANCE),
                Arguments.of(AssociationProblem.INEFFECTIVE_LAZY_ONE_TO_ONE, "AXLX-1101", Concern.PERFORMANCE),
                Arguments.of(AssociationProblem.LIST_BACKED_MANY_TO_MANY, "AXLX-1102", Concern.PERFORMANCE),
                Arguments.of(AssociationProblem.CASCADE_REMOVE_OR_ALL, "AXLX-1103", Concern.PERFORMANCE),
                Arguments.of(AssociationProblem.UNIDIRECTIONAL_ONE_TO_MANY, "AXLX-1104", Concern.PERFORMANCE),
                Arguments.of(AssociationProblem.ACCESSED_IN_TO_STRING, "AXLX-1105", Concern.PERFORMANCE),
                Arguments.of(AssociationProblem.ACCESSED_IN_EQUALS_OR_HASH_CODE, "AXLX-1106", Concern.RELIABILITY));
    }

    @ParameterizedTest
    @MethodSource("associationProblems")
    void resolvesAssociationProblemsWhenOlderStartersOmitAttributeMetadata(
            AssociationProblem problem, String expectedId, Concern concern) {
        // given.
        MappedEntity entity = new MappedEntity()
                .name("Order")
                .table("orders")
                .ordinalEnumAttributes(null)
                .legacyTemporalAttributes(null)
                .flaggedAssociations(List.of(flagged("items", problem)));

        // when.
        Entity response = subject.convertEntity(entity);

        // then.
        assertThat(response.ordinalEnumAttributes()).isNull();
        assertThat(response.legacyTemporalAttributes()).isNull();
        assertThat(response.associationsCount()).isNull();
        assertThat(response.findings()).singleElement().satisfies(finding -> {
            assertThat(finding.findingId()).isEqualTo(expectedId);
            assertThat(finding.member()).isEqualTo("items");
            assertThat(finding.technology()).isEqualTo(Technology.JPA);
            assertThat(finding.concern()).isEqualTo(concern);
            assertThat(finding.title()).isNotBlank();
            assertThat(finding.rationale()).isNotBlank();
        });
    }

    @Test
    void keepsEachProblemOnEachAffectedMember() {
        // given.
        MappedEntity entity = new MappedEntity()
                .name("Order")
                .table("orders")
                .ordinalEnumAttributes(List.of("status", "priority"))
                .legacyTemporalAttributes(List.of("createdAt", "shippedAt"))
                .flaggedAssociations(List.of(
                        flagged("items", AssociationProblem.EAGER_FETCHING, AssociationProblem.ACCESSED_IN_TO_STRING),
                        flagged("payments", AssociationProblem.EAGER_FETCHING)));

        // when.
        Entity response = subject.convertEntity(entity);

        // then.
        assertThat(response.findings())
                .extracting(Finding::findingId, Finding::member)
                .containsExactlyInAnyOrder(
                        tuple("AXLX-1107", "status"),
                        tuple("AXLX-1107", "priority"),
                        tuple("AXLX-1108", "createdAt"),
                        tuple("AXLX-1108", "shippedAt"),
                        tuple("AXLX-1100", "items"),
                        tuple("AXLX-1105", "items"),
                        tuple("AXLX-1100", "payments"));
    }

    private static FlaggedAssociation flagged(String field, AssociationProblem... problems) {
        return new FlaggedAssociation()
                .association(new Association().entity("Order").field(field))
                .mapping("@OneToMany")
                .problems(List.of(problems));
    }
}
