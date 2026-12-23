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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SeverityTest {

    @ParameterizedTest
    @MethodSource("severityLevels")
    void resolvesScoreToDescribedSeverity(int score, Severity expected) {
        // when.
        Severity severity = Severity.fromScore(score);

        // then.
        assertThat(severity).isEqualTo(expected);
        assertThat(severity.getScore()).isEqualTo(score);
        assertThat(severity.getDescription()).isNotBlank();
    }

    static Stream<Arguments> severityLevels() {
        return Stream.of(
                Arguments.of(1, Severity.INFORMATIONAL),
                Arguments.of(2, Severity.LOW),
                Arguments.of(3, Severity.MODERATE),
                Arguments.of(4, Severity.HIGH),
                Arguments.of(5, Severity.CRITICAL));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 6})
    void rejectsScoresOutsideTheScale(int score) {
        // when / then.
        assertThatThrownBy(() -> Severity.fromScore(score)).isInstanceOf(IllegalArgumentException.class);
    }
}
