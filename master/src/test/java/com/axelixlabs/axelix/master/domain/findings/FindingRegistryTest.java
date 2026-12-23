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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.axelixlabs.axelix.master.domain.DangerousPropertyValue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FindingRegistryTest {

    @ParameterizedTest // GH-2074
    @EnumSource(DangerousPropertyValue.class)
    void resolvesEveryDangerousValueToAnActionableFinding(DangerousPropertyValue property) {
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
            assertThat(finding.technology()).isEqualTo(Technology.CONFIGURATION);
            assertThat(finding.title()).isNotBlank();
            assertThat(finding.rationale()).isNotBlank();
        });
    }

    @Test
    void rejectsUnknownFindingId() {
        // given.
        FindingId unknown = new FindingId("AXLX-0000");

        // when / then.
        assertThatThrownBy(() -> FindingRegistry.getFinding(unknown)).isInstanceOf(IllegalArgumentException.class);
    }
}
