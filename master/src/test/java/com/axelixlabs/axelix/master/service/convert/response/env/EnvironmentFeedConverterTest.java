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
package com.axelixlabs.axelix.master.service.convert.response.env;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.axelixlabs.axelix.common.contract.env.Deprecation;
import com.axelixlabs.axelix.common.contract.env.DeprecationLevel;
import com.axelixlabs.axelix.common.contract.env.EnvironmentFeed;
import com.axelixlabs.axelix.common.contract.env.Property;
import com.axelixlabs.axelix.common.contract.env.PropertySource;
import com.axelixlabs.axelix.common.utils.DefaultPropertyNameNormalizer;
import com.axelixlabs.axelix.master.api.external.response.FindingResponse;
import com.axelixlabs.axelix.master.api.external.response.env.EnvironmentFeedResponse;
import com.axelixlabs.axelix.master.domain.findings.Category;
import com.axelixlabs.axelix.master.domain.findings.Concern;
import com.axelixlabs.axelix.master.service.env.DefaultPropertiesFindingsAnalyzer;
import com.axelixlabs.axelix.master.service.transport.PropertySanitizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Tests for {@link EnvironmentFeedConverter}.
 *
 * @author Sergey Cherkasov
 */
class EnvironmentFeedConverterTest {

    private final PropertySanitizer sanitizer = mock(PropertySanitizer.class);
    private final EnvironmentFeedConverter subject = new EnvironmentFeedConverter(
            new DefaultPropertiesFindingsAnalyzer(new DefaultPropertyNameNormalizer()), sanitizer);

    @Test
    void shouldSetDangerousValueOnlyForDetectedOccurrence() {
        // given.
        EnvironmentFeed feed = feed(
                new Property().name("spring.jpa.open-in-view").value("true"),
                new Property().name("spring.jpa.open-in-view").value("true"));

        // when.
        EnvironmentFeedResponse response = subject.convertNonNull(feed);

        // then.
        verify(sanitizer).sanitize(same(feed));
        List<FindingResponse> findings =
                response.propertySources().getFirst().properties().getFirst().findings();
        assertThat(findings).singleElement().satisfies(finding -> {
            assertThat(finding.findingId()).isEqualTo("AXLX-1000");
            assertThat(finding.title()).isEqualTo("Open Session in View is enabled");
        });
        assertThat(response.propertySources().getLast().properties().getFirst().findings())
                .isEmpty();
    }

    @Test
    void reportsBothFindingsWhenADeprecatedPropertyHasADangerousValue() {
        // given.
        Deprecation deprecation =
                new Deprecation().level(DeprecationLevel.WARNING).message("Legacy");
        EnvironmentFeed feed = feed(
                new Property().name("spring.jpa.open-in-view").value("true").deprecation(deprecation),
                new Property().name("SPRING_JPA_OPEN_IN_VIEW").value("true").deprecation(deprecation));

        // when.
        EnvironmentFeedResponse response = subject.convertNonNull(feed);

        // then.
        EnvironmentFeedResponse.Property effective =
                response.propertySources().getFirst().properties().getFirst();
        assertThat(effective.findings())
                .extracting(FindingResponse::findingId)
                .containsExactly("AXLX-1000", "AXLX-1026");
        FindingResponse finding = effective.findings().getLast();
        assertThat(finding.findingId()).isEqualTo("AXLX-1026");
        assertThat(finding.category()).isEqualTo(Category.CONFIGURATION);
        assertThat(finding.concern()).isEqualTo(Concern.RELIABILITY);
        assertThat(finding.severity()).isEqualTo(2);
        assertThat(finding.title()).isEqualTo("A configuration property is deprecated");
        assertThat(finding.rationale()).isNotBlank();

        EnvironmentFeedResponse.Property overridden =
                response.propertySources().getLast().properties().getFirst();
        assertThat(overridden.findings()).isEmpty();
    }

    private EnvironmentFeed feed(Property effective, Property overridden) {
        return new EnvironmentFeed()
                .activeProfiles(List.of("production"))
                .defaultProfiles(List.of("default"))
                .propertySources(List.of(
                        new PropertySource().name("first").properties(List.of(effective)),
                        new PropertySource().name("second").properties(List.of(overridden))));
    }
}
