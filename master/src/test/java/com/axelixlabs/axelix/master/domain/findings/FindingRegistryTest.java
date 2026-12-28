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
package com.axelixlabs.axelix.master.domain.findings;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.master.domain.DangerousPropertyValue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FindingRegistryTest {

    @ParameterizedTest // GH-2074
    @EnumSource(DangerousPropertyValue.class)
    void resolvesEveryDangerousValueToAConfigurationFinding(DangerousPropertyValue property) {
        // given.
        List<FindingId> ids = property.getDangerousValues().stream()
                .map(DangerousPropertyValue.DangerousValue::findingId)
                .toList();

        // when.
        List<AxelixFinding> findings =
                ids.stream().map(FindingRegistry::getFinding).toList();

        // then.
        assertThat(findings).extracting(AxelixFinding::id).containsExactlyElementsOf(ids);
        assertThat(findings).allSatisfy(finding -> {
            assertThat(finding.category()).isEqualTo(Category.CONFIGURATION);
            assertThat(finding.title()).isNotBlank();
            assertThat(finding.rationale()).isNotBlank();
        });
    }

    @ParameterizedTest
    @MethodSource("jpaFindings")
    void resolvesJpaFindings(FindingId id, Concern concern, Severity severity) {
        // when.
        AxelixFinding finding = FindingRegistry.getFinding(id);

        // then.
        assertThat(finding.id()).isEqualTo(id);
        assertThat(finding.category()).isEqualTo(Category.JPA);
        assertThat(finding.title()).isNotBlank();
        assertThat(finding.concern()).isEqualTo(concern);
        assertThat(finding.severity()).isEqualTo(severity);
        assertThat(finding.rationale()).isNotBlank();
    }

    static Stream<Arguments> jpaFindings() {
        return Stream.of(
                Arguments.of(new FindingId("AXLX-1100"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1101"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1102"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1103"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1104"), Concern.PERFORMANCE, Severity.LOW),
                Arguments.of(new FindingId("AXLX-1105"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1106"), Concern.RELIABILITY, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1107"), Concern.RELIABILITY, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1108"), Concern.RELIABILITY, Severity.LOW),
                Arguments.of(new FindingId("AXLX-1109"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1110"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1111"), Concern.PERFORMANCE, Severity.MODERATE),
                Arguments.of(new FindingId("AXLX-1112"), Concern.PERFORMANCE, Severity.MODERATE));
    }

    @ParameterizedTest
    @MethodSource("dependencyFindings")
    void resolvesDependencyFindings(FindingId id, String status, Concern concern, Severity severity) {
        // when.
        AxelixFinding finding = FindingRegistry.getFinding(id);

        // then.
        assertThat(finding.id()).isEqualTo(id);
        assertThat(finding.category()).isEqualTo(Category.DEPENDENCIES);
        assertThat(finding.title()).contains(status);
        assertThat(finding.concern()).isEqualTo(concern);
        assertThat(finding.severity()).isEqualTo(severity);
        assertThat(finding.rationale()).isNotBlank();
    }

    static Stream<Arguments> dependencyFindings() {
        return Stream.of(
                Arguments.of(new FindingId("AXLX-1300"), "discontinued", Concern.SECURITY, Severity.HIGH),
                Arguments.of(new FindingId("AXLX-1301"), "dormant", Concern.RELIABILITY, Severity.LOW),
                Arguments.of(
                        new FindingId("AXLX-1302"), "maintenance mode", Concern.RELIABILITY, Severity.INFORMATIONAL));
    }

    @Test
    void rejectsUnknownFindingId() {
        // given.
        FindingId unknown = new FindingId("AXLX-0000");

        // when / then.
        assertThatThrownBy(() -> FindingRegistry.getFinding(unknown)).isInstanceOf(IllegalArgumentException.class);
    }
}
