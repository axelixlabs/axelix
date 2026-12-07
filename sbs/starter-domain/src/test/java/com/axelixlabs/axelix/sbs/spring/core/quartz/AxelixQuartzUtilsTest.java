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
package com.axelixlabs.axelix.sbs.spring.core.quartz;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AxelixQuartzUtils}.
 *
 * @author Nikita Kirillov
 */
class AxelixQuartzUtilsTest {

    @ParameterizedTest
    @MethodSource("jobDetailTypes")
    void shouldResolveConcurrentExecutionMethod(Class<?> jobDetailType, String expectedMethod) throws Exception {
        // when.
        Method method = AxelixQuartzUtils.resolveConcurrentExecutionDisallowedMethod(jobDetailType);

        // then.
        assertThat(method).isEqualTo(jobDetailType.getMethod(expectedMethod));
    }

    @Test
    void shouldRejectUnsupportedJobDetailType() {
        // when / then.
        assertThatThrownBy(() -> AxelixQuartzUtils.resolveConcurrentExecutionDisallowedMethod(String.class))
                .isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @MethodSource("scalarValues")
    void shouldOverrideExistingScalarWithoutChangingStoredValues(Object original, String text, Object expected) {
        // given.
        Map<String, Object> parameters = Map.of("parameter", original);

        // when.
        Map<String, Object> result = AxelixQuartzUtils.convertTriggerParameters(parameters, Map.of("parameter", text));

        // then.
        assertThat(AxelixQuartzUtils.isEditableParameter(original)).isTrue();
        assertThat(result).containsEntry("parameter", expected);
        assertThat(parameters).containsEntry("parameter", original);
    }

    @Test
    void shouldRetainParametersWithoutOverrides() {
        // given.
        Object unsupported = new Object();
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("complex", unsupported);
        parameters.put("empty", null);

        // when.
        Map<String, Object> result = AxelixQuartzUtils.convertTriggerParameters(parameters, Map.of());

        // then.
        assertThat(result).containsEntry("complex", unsupported).containsEntry("empty", null);
    }

    @ParameterizedTest
    @MethodSource("invalidOverrides")
    void shouldRejectInvalidOverrides(Map<String, Object> parameters, Map<String, String> overrides) {
        // when / then.
        assertThatThrownBy(() -> AxelixQuartzUtils.convertTriggerParameters(parameters, overrides))
                .isInstanceOf(QuartzTriggerParameterException.class);
    }

    @ParameterizedTest
    @MethodSource("unsupportedValues")
    void shouldRejectUnsupportedTypes(@Nullable Object value) {
        // then.
        assertThat(AxelixQuartzUtils.isEditableParameter(value)).isFalse();
    }

    static Stream<Arguments> jobDetailTypes() {
        return Stream.of(
                Arguments.of(CurrentJobDetail.class, "isConcurrentExecutionDisallowed"),
                Arguments.of(LegacyJobDetail.class, "isConcurrentExectionDisallowed"),
                Arguments.of(BothJobDetail.class, "isConcurrentExecutionDisallowed"));
    }

    static Stream<Arguments> scalarValues() {
        return Stream.of(
                Arguments.of("EU", "US", "US"),
                Arguments.of(true, "false", false),
                Arguments.of(false, "TRUE", true),
                Arguments.of((byte) 1, "127", (byte) 127),
                Arguments.of((short) 1, "32767", (short) 32767),
                Arguments.of(100, "20", 20),
                Arguments.of(1L, "9223372036854775807", Long.MAX_VALUE),
                Arguments.of(1.0F, "2.5", 2.5F),
                Arguments.of(1.0D, "3.5", 3.5D));
    }

    static Stream<Arguments> invalidOverrides() {
        Map<String, Object> nullParameter = new HashMap<>();
        nullParameter.put("parameter", null);
        Map<String, String> nullOverride = new HashMap<>();
        nullOverride.put("parameter", null);
        return Stream.of(
                Arguments.of(Map.of(), Map.of("missing", "value")),
                Arguments.of(Map.of("parameter", new Object()), Map.of("parameter", "value")),
                Arguments.of(nullParameter, Map.of("parameter", "value")),
                Arguments.of(Map.of("parameter", 1), nullOverride),
                Arguments.of(Map.of("parameter", 1), Map.of("parameter", "not a number")),
                Arguments.of(Map.of("parameter", (byte) 1), Map.of("parameter", "128")),
                Arguments.of(Map.of("parameter", 1), Map.of("parameter", "2147483648")),
                Arguments.of(Map.of("parameter", true), Map.of("parameter", "yes")),
                Arguments.of(
                        Map.of(AxelixQuartzUtils.MANUAL_EXECUTION_MARKER, "true"),
                        Map.of(AxelixQuartzUtils.MANUAL_EXECUTION_MARKER, "false")));
    }

    static Stream<Arguments> unsupportedValues() {
        return Stream.of(Arguments.of(new Object()), Arguments.of((Object) null));
    }

    interface CurrentJobDetail {
        boolean isConcurrentExecutionDisallowed();
    }

    interface LegacyJobDetail {
        boolean isConcurrentExectionDisallowed();
    }

    interface BothJobDetail extends CurrentJobDetail, LegacyJobDetail {}
}
