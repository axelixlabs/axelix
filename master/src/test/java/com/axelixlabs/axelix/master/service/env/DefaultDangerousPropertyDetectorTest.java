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
package com.axelixlabs.axelix.master.service.env;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.axelixlabs.axelix.common.contract.env.EnvironmentFeed;
import com.axelixlabs.axelix.common.contract.env.Property;
import com.axelixlabs.axelix.common.contract.env.PropertySource;
import com.axelixlabs.axelix.common.utils.DefaultPropertyNameNormalizer;
import com.axelixlabs.axelix.master.domain.DangerousPropertyValue.DangerousValue;
import com.axelixlabs.axelix.master.domain.findings.FindingId;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link DefaultDangerousPropertyDetector}.
 *
 * @author Sergey Cherkasov
 */
class DefaultDangerousPropertyDetectorTest {

    private final DefaultDangerousPropertyDetector subject =
            new DefaultDangerousPropertyDetector(new DefaultPropertyNameNormalizer());

    @Test
    void shouldDetectDangerousValueInHighestPrioritySource() {
        // given.
        Property property = property("spring.jpa.open-in-view", "true");
        EnvironmentFeed feed = feed(propertySource(property));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result)
                .containsExactly(Map.entry(property, new DangerousValue("true", new FindingId("AXLX-1000"), "false")));
    }

    @ParameterizedTest
    @CsvSource({
        "spring.main.allow-bean-definition-overriding, true",
        "SPRING_MAIN_ALLOWBEANDEFINITIONOVERRIDING, TRUE",
    })
    void shouldDetectEnabledBeanDefinitionOverriding(String name, String value) {
        // given.
        Property property = property(name, value);
        EnvironmentFeed feed = feed(propertySource(property));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result)
                .containsExactly(Map.entry(property, new DangerousValue("true", new FindingId("AXLX-1025"), "false")));
    }

    @Test
    void shouldIgnoreBeanDefinitionOverridingWhenDisabledInHigherPrioritySource() {
        // given.
        EnvironmentFeed feed = feed(
                propertySource(property("SPRING_MAIN_ALLOWBEANDEFINITIONOVERRIDING", "false")),
                propertySource(property("spring.main.allow-bean-definition-overriding", "true")));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1"})
    void shouldDetectDisabledHibernateBatchFetching(String batchSize) {
        // given.
        Property property = property("spring.jpa.properties.hibernate.default_batch_fetch_size", batchSize);
        EnvironmentFeed feed = feed(propertySource(property));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result)
                .containsExactly(Map.entry(property, new DangerousValue(batchSize, new FindingId("AXLX-1024"), "32")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2", "32", "1024"})
    void shouldIgnoreEnabledHibernateBatchFetching(String batchSize) {
        // given.
        Property property = property("spring.jpa.properties.hibernate.default_batch_fetch_size", batchSize);
        EnvironmentFeed feed = feed(propertySource(property));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result).isEmpty();
    }

    @Test
    void shouldDetectOnlyFirstOccurrenceOfEqualProperties() {
        // given.
        Property effective = property("spring.jpa.open-in-view", "true");
        Property overridden = property("spring.jpa.open-in-view", "true");
        EnvironmentFeed feed = feed(propertySource(effective), propertySource(overridden));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result).hasSize(1);
        assertThat(result.keySet().iterator().next()).isSameAs(effective);
    }

    @Test
    void shouldNotInspectSanitizedValue() {
        // given.
        EnvironmentFeed feed = feed(
                propertySource(property("spring.jpa.open-in-view", "******")),
                propertySource(property("spring.jpa.open-in-view", "true")));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result).isEmpty();
    }

    @Test
    void shouldTreatDifferentSpellingsAsSameProperty() {
        // given.
        EnvironmentFeed feed = feed(
                propertySource(property("SPRING_JPA_OPEN_IN_VIEW", "false")),
                propertySource(property("spring.jpa.open-in-view", "true")));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result).isEmpty();
    }

    @Test
    void shouldNotDetectNonDangerousValue() {
        // given.
        EnvironmentFeed feed = feed(propertySource(property("spring.jpa.open-in-view", "false")));

        // when.
        Map<Property, DangerousValue> result = subject.detect(feed);

        // then.
        assertThat(result).isEmpty();
    }

    private EnvironmentFeed feed(PropertySource... propertySources) {
        return new EnvironmentFeed()
                .activeProfiles(List.of())
                .defaultProfiles(List.of())
                .propertySources(List.of(propertySources));
    }

    private PropertySource propertySource(Property property) {
        return new PropertySource().name("source").properties(List.of(property));
    }

    private Property property(String name, String value) {
        return new Property().name(name).value(value);
    }
}
