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
package com.axelixlabs.axelix.sbs.spring.core.env;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.test.context.TestPropertySource;

import com.axelixlabs.axelix.common.contract.env.DeprecationLevel;
import com.axelixlabs.axelix.common.utils.DefaultPropertyNameNormalizer;
import com.axelixlabs.axelix.common.utils.PropertyNameNormalizer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for {@link DefaultPropertyMetadataExtractor}
 *
 * @author Nikita Kirillov
 * @since 05.12.2025
 */
@TestPropertySource(
        properties = {
            "prop.test.server.port=test",
            "prop.test.logging.level.root=test",
            "custom.test.without.reason.property=test",
            "custom.test.without.replacement.property=test",
            "spring.jpa.properties.hibernate.default_batch_fetch_size=10"
        })
@SpringBootTest
@Import(DefaultPropertyMetadataExtractorTest.DefaultPropertyMetadataExtractorTestConfiguration.class)
class DefaultPropertyMetadataExtractorTest {

    @Autowired
    private PropertyMetadataExtractor extractor;

    @Autowired
    private PropertyNameNormalizer normalizer;

    @Test
    void shouldExtractAllPropertyMetadataCorrectly() {
        PropertyMetadata serverPortMetadata = extractor.getMetadata(normalizer.normalize("prop.test.server.port"));
        assertThat(serverPortMetadata).isNotNull();
        assertThat(serverPortMetadata.getDescription()).isEqualTo("Server HTTP port.");
        assertThat(serverPortMetadata.getDeprecation()).isNotNull();
        assertThat(serverPortMetadata.getDeprecation().getMessage())
                .isEqualTo("Just because. Deprecated in favor of new.prop.test.server.port property.");
        assertThat(serverPortMetadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.ERROR);
        assertThat(serverPortMetadata.getDeprecation().getReplacedBy()).isEqualTo("new.prop.test.server.port");
    }

    @Test
    void shouldExtractPropertyMetadataWithoutReason() {
        PropertyMetadata metadataWithoutReason =
                extractor.getMetadata(normalizer.normalize("custom.test.without.replacement.property"));
        assertThat(metadataWithoutReason).isNotNull();
        assertThat(metadataWithoutReason.getDescription()).isNull();
        assertThat(metadataWithoutReason.getDeprecation()).isNotNull();
        assertThat(metadataWithoutReason.getDeprecation().getMessage()).isEqualTo("Marked for deletion.");
        assertThat(metadataWithoutReason.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
        assertThat(metadataWithoutReason.getDeprecation().getReplacedBy()).isNull();
    }

    @Test
    void shouldExtractPropertyMetadataWithoutReplacement() {
        PropertyMetadata metadataWithoutReplacament =
                extractor.getMetadata(normalizer.normalize("custom.test.without.reason.property"));
        assertThat(metadataWithoutReplacament).isNotNull();
        assertThat(metadataWithoutReplacament.getDescription()).isNull();
        assertThat(metadataWithoutReplacament.getDeprecation()).isNotNull();
        assertThat(metadataWithoutReplacament.getDeprecation().getMessage())
                .isEqualTo("Deprecated in favor of new.custom.test.without.reason.property property.");
        assertThat(metadataWithoutReplacament.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
        assertThat(metadataWithoutReplacament.getDeprecation().getReplacedBy())
                .isEqualTo("new.custom.test.without.reason.property");
    }

    @Test
    void shouldExtractPropertyMetadataWithoutDeprecated() {
        PropertyMetadata loggingMetadata = extractor.getMetadata(normalizer.normalize("prop.test.logging.level.root"));
        assertThat(loggingMetadata).isNotNull();
        assertThat(loggingMetadata.getDescription()).isEqualTo("Logging level for root logger.");
        assertThat(loggingMetadata.getDeprecation()).isNull();
    }

    @Test
    void shouldNotExtractPropertyMetadataWithoutDeprecated() {
        PropertyMetadata nonExistentMetadata = extractor.getMetadata("non.existent.property");
        assertThat(nonExistentMetadata).isNull();
    }

    @Test
    void shouldExtractMetadataForDeprecatedHibernateProperty() {
        // given.
        String propertyName = "spring.jpa.properties.hibernate.jdbc.wrap_result_sets";

        // when.
        PropertyMetadata metadata = extractor.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDescription()).isNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
        assertThat(metadata.getDeprecation().getReplacedBy()).isNull();
    }

    @Test
    void shouldReportUnsupportedHibernateProperty() {
        // given.
        String propertyName = "spring.jpa.properties.hibernate.not_a_real_setting";

        // when.
        PropertyMetadata metadata = extractor.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.ERROR);
    }

    @Test
    void shouldNotReportSupportedHibernateProperty() {
        // when.
        PropertyMetadata metadata = extractor.getMetadata("spring.jpa.properties.hibernate.show_sql");

        // then.
        assertThat(metadata).isNull();
    }

    @Test
    void shouldNotReportNonHibernatePropertyUnderJpaProperties() {
        // when.
        PropertyMetadata metadata =
                extractor.getMetadata("spring.jpa.properties.javax.persistence.schema-generation.action");

        // then.
        assertThat(metadata).isNull();
    }

    @Test
    void shouldNotReportPropertyOutsideHibernateNamespace() {
        // when.
        PropertyMetadata metadata = extractor.getMetadata("spring.jpa.properties.hibernatefoo.setting");

        // then.
        assertThat(metadata).isNull();
    }

    @Test
    void shouldPreferSpringConfigurationMetadataOverHibernateMetadata() {
        // given.
        String propertyName = "spring.jpa.properties.hibernate.default_batch_fetch_size";

        // when.
        PropertyMetadata metadata = extractor.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDescription()).isEqualTo("Spring metadata takes precedence.");
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getMessage())
                .isEqualTo("Spring metadata reason. Deprecated in favor of replacement.property property.");
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
        assertThat(metadata.getDeprecation().getReplacedBy()).isEqualTo("replacement.property");
    }

    @TestConfiguration
    static class DefaultPropertyMetadataExtractorTestConfiguration {

        @Bean
        public PropertyNameNormalizer propertyNameNormalizer() {
            return new DefaultPropertyNameNormalizer();
        }

        @Bean
        public PropertyMetadataExtractor propertyMetadataExtractor(
                ConfigurableEnvironment configurableEnvironment, PropertyNameNormalizer propertyNameNormalizer) {
            return new DefaultPropertyMetadataExtractor(configurableEnvironment, propertyNameNormalizer);
        }
    }
}
