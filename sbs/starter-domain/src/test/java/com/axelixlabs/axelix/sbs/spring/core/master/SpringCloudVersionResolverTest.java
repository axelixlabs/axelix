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
package com.axelixlabs.axelix.sbs.spring.core.master;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringCloudVersionResolver}.
 *
 * @author Aleksei Ermakov
 */
class SpringCloudVersionResolverTest {

    @ParameterizedTest
    @CsvSource({"4.0.4, 2022.0.4", "5.1.0, 2026.0.0", "5.1.1, 2026.0.1"})
    void shouldResolveSpringCloudReleaseTrainFromKnownSpringCloudCommonsVersion(
            String springCloudCommonsVersion, String expectedSpringCloudReleaseTrain) {
        // given.
        var subject = new SpringCloudVersionResolver();

        // when.
        String springCloudVersion = subject.resolveFromSpringCloudCommonsVersion(springCloudCommonsVersion);

        // then.
        assertThat(springCloudVersion).isEqualTo(expectedSpringCloudReleaseTrain);
    }

    @Test
    void shouldReturnNullForUnknownSpringCloudCommonsVersion() {
        // given.
        var subject = new SpringCloudVersionResolver();
        String springCloudCommonsVersion = "42.0.0";

        // when.
        String springCloudVersion = subject.resolveFromSpringCloudCommonsVersion(springCloudCommonsVersion);

        // then.
        assertThat(springCloudVersion).isNull();
    }

    @Test
    void shouldReturnNullForMissingSpringCloudCommonsVersion() {
        // given.
        var subject = new SpringCloudVersionResolver();
        String springCloudCommonsVersion = null;

        // when.
        String springCloudVersion = subject.resolveFromSpringCloudCommonsVersion(springCloudCommonsVersion);

        // then.
        assertThat(springCloudVersion).isNull();
    }
}
