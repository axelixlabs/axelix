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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.common.contract.env.DeprecationLevel;
import com.axelixlabs.axelix.common.utils.DefaultPropertyNameNormalizer;
import com.axelixlabs.axelix.common.utils.PropertyNameNormalizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.of;

/**
 * Unit tests for {@link HibernatePropertyMetadataResolver}.
 *
 * @author Soubhagya Behera
 */
class HibernatePropertyMetadataResolverTest {

    private static final String PREFIX = "spring.jpa.properties.";

    private final PropertyNameNormalizer normalizer = new DefaultPropertyNameNormalizer();

    private HibernatePropertyMetadataResolver subject;

    @BeforeEach
    void setUp() {
        subject = resolverWithSettingsClasses(PrimarySettings.class, ChildSettings.class, AdditionalSettings.class);
    }

    @ParameterizedTest
    @MethodSource("supportedSettingNames")
    void shouldReturnNoMetadataForSupportedSetting(String propertyName) {
        // when.
        PropertyMetadata metadata = subject.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNull();
    }

    @ParameterizedTest
    @MethodSource("deprecatedSettingNames")
    void shouldReportWarningForDeprecatedSetting(String propertyName) {
        // when.
        PropertyMetadata metadata = subject.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDescription()).isNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
        assertThat(metadata.getDeprecation().getReplacedBy()).isNull();
    }

    @Test
    void shouldReportWarningForDeprecatedSettingMarkedForRemoval() {
        // when.
        PropertyMetadata metadata = subject.getMetadata(PREFIX + "hibernate.for_removal_setting");

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
    }

    @Test
    void shouldResolveSettingFromInheritedInterface() {
        // when.
        PropertyMetadata metadata = subject.getMetadata(PREFIX + "hibernate.child_old_setting");

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
    }

    @Test
    void shouldResolveSettingFromAdditionalSettingsHolder() {
        // when.
        PropertyMetadata metadata = subject.getMetadata(PREFIX + "hibernate.additional_old_setting");

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
    }

    @Test
    void shouldNotReportFieldOfDeprecatedInterfaceWithoutFieldLevelAnnotation() {
        // when.
        PropertyMetadata metadata = subject.getMetadata(PREFIX + "hibernate.from_deprecated_interface");

        // then.
        assertThat(metadata).isNull();
    }

    @Test
    void shouldPreferNonDeprecatedDuplicateSetting() {
        // when.
        PropertyMetadata metadata = subject.getMetadata(PREFIX + "hibernate.supported");

        // then.
        assertThat(metadata).isNull();
    }

    @ParameterizedTest
    @MethodSource("unsupportedSettingNames")
    void shouldReportErrorForUnsupportedSetting(String propertyName) {
        // when.
        PropertyMetadata metadata = subject.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDescription()).isNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.ERROR);
        assertThat(metadata.getDeprecation().getReplacedBy()).isNull();
    }

    @ParameterizedTest
    @MethodSource("protectedSettingNames")
    void shouldNotReportProtectedDynamicOrModuleSetting(String propertyName) {
        // when.
        PropertyMetadata metadata = subject.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNull();
    }

    @Test
    void shouldGiveExactKnownSettingPrecedenceOverDynamicPrefix() {
        // when.
        PropertyMetadata metadata = subject.getMetadata(PREFIX + "hibernate.connection");

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
    }

    @ParameterizedTest
    @MethodSource("punctuationCollisionSettingNames")
    void shouldReportPunctuationVariantOfDottedSettingAsUnsupported(String propertyName) {
        // when.
        PropertyMetadata metadata = subject.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.ERROR);
    }

    @ParameterizedTest
    @MethodSource("outOfScopePropertyNames")
    void shouldIgnorePropertiesOutsideHibernateScope(String propertyName) {
        // when.
        PropertyMetadata metadata = subject.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNull();
    }

    @Test
    void shouldNotClassifyAmbiguousNormalizedPropertyAsUnsupported() {
        // when.
        PropertyMetadata metadata = subject.getMetadata("springjpapropertieshibernatefoobar");

        // then.
        assertThat(metadata).isNull();
    }

    @ParameterizedTest
    @MethodSource("ignoredFieldPropertyNames")
    void shouldIgnoreFieldsThatCannotBeHibernateSettings(String propertyName) {
        // given.
        HibernatePropertyMetadataResolver resolver = resolverWithSettingsClasses(NonMatchingSettings.class);

        // when.
        PropertyMetadata metadata = resolver.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.ERROR);
    }

    @Test
    void shouldIgnoreFieldWhoseClassInitializationFails() {
        // given.
        HibernatePropertyMetadataResolver resolver = resolverWithSettingsClasses(BrokenInitSettings.class);

        // when.
        PropertyMetadata metadata = resolver.getMetadata(PREFIX + "hibernate.broken_init_setting");

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.ERROR);
    }

    @ParameterizedTest
    @MethodSource("allHibernatePropertyNames")
    void shouldReturnNoMetadataWhenHibernateSettingsClassIsUnavailable(String propertyName) {
        // given.
        HibernatePropertyMetadataResolver resolver =
                resolverWithSettingsClasses("com.axelixlabs.axelix.missing.HibernateSettings");

        // when.
        PropertyMetadata metadata = resolver.getMetadata(propertyName);

        // then.
        assertThat(metadata).isNull();
    }

    @Test
    void shouldStillResolveWhenAdditionalSettingsHolderIsUnavailable() {
        // given.
        HibernatePropertyMetadataResolver resolver = new HibernatePropertyMetadataResolver(
                normalizer,
                List.of(PrimarySettings.class.getName(), "com.axelixlabs.axelix.missing.DialectSpecificSettings"));

        // when.
        PropertyMetadata metadata = resolver.getMetadata(PREFIX + "hibernate.old_setting");

        // then.
        assertThat(metadata).isNotNull();
        assertThat(metadata.getDeprecation()).isNotNull();
        assertThat(metadata.getDeprecation().getLevel()).isEqualTo(DeprecationLevel.WARNING);
    }

    private HibernatePropertyMetadataResolver resolverWithSettingsClasses(Class<?>... settingsClasses) {
        List<String> settingsClassNames = new ArrayList<>(settingsClasses.length);
        for (Class<?> settingsClass : settingsClasses) {
            settingsClassNames.add(settingsClass.getName());
        }
        return new HibernatePropertyMetadataResolver(normalizer, settingsClassNames);
    }

    private HibernatePropertyMetadataResolver resolverWithSettingsClasses(String... settingsClassNames) {
        return new HibernatePropertyMetadataResolver(normalizer, List.of(settingsClassNames));
    }

    private static Stream<Arguments> supportedSettingNames() {
        return Stream.of(
                of(PREFIX + "hibernate.supported"),
                of(PREFIX + "hibernate.show_sql"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_SUPPORTED"),
                of("springjpapropertieshibernatesupported"));
    }

    private static Stream<Arguments> deprecatedSettingNames() {
        return Stream.of(
                of(PREFIX + "hibernate.old_setting"),
                of(PREFIX + "hibernate.explicitly_deprecated"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_OLD_SETTING"),
                of("springjpapropertieshibernateoldsetting"));
    }

    private static Stream<Arguments> unsupportedSettingNames() {
        return Stream.of(
                of(PREFIX + "hibernate.unknown_setting"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_UNKNOWN_SETTING"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_CONNECTIONFOO"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_HIKARIFOO"));
    }

    private static Stream<Arguments> protectedSettingNames() {
        return Stream.of(
                of(PREFIX + "hibernate.connection.isolation"),
                of(PREFIX + "hibernate.jndi.url"),
                of(PREFIX + "hibernate.hikari.maximum_pool_size"),
                of(PREFIX + "hibernate.agroal.max_size"),
                of(PREFIX + "hibernate.c3p0.max_size"),
                of(PREFIX + "hibernate.proxool.maximum_connection_count"),
                of(PREFIX + "hibernate.event.listener.event1"),
                of(PREFIX + "hibernate.classcache.com.example.Entity"),
                of(PREFIX + "hibernate.collectioncache.com.example.Entity.roles"),
                of(PREFIX + "hibernate.search.default.directory_provider"),
                of(PREFIX + "hibernate.envers.autoRegisterListeners"),
                of(PREFIX + "hibernate.validator.fail_fast"),
                of(PREFIX + "hibernate.ogm.dialect"),
                of(PREFIX + "hibernate.reactive.session_factory"),
                of(PREFIX + "hibernate.spatial.dialect"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_CONNECTION_ISOLATION"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_HIKARI_MAXIMUM_POOL_SIZE"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_EVENT_LISTENER"));
    }

    private static Stream<Arguments> punctuationCollisionSettingNames() {
        return Stream.of(of(PREFIX + "hibernate.show-sql"), of(PREFIX + "hibernate.cache.keys-factory"));
    }

    private static Stream<Arguments> outOfScopePropertyNames() {
        return Stream.of(
                of(PREFIX + "hibernatefoo.setting"),
                of(PREFIX + "javax.persistence.schema-generation.action"),
                of(PREFIX + "jakarta.persistence.schema-generation.action"),
                of(PREFIX + "hibernate"),
                of(PREFIX + "hibernate."),
                of("other.property"),
                of("springjpapropertieshibernatefooset"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE"));
    }

    private static Stream<Arguments> ignoredFieldPropertyNames() {
        return Stream.of(
                of(PREFIX + "hibernate.private_setting"),
                of(PREFIX + "hibernate.object_setting"),
                of(PREFIX + "hibernate.mutable_setting"));
    }

    private static Stream<Arguments> allHibernatePropertyNames() {
        return Stream.of(
                of(PREFIX + "hibernate.old_setting"),
                of(PREFIX + "hibernate.unknown_setting"),
                of("SPRING_JPA_PROPERTIES_HIBERNATE_OLD_SETTING"));
    }

    interface PrimarySettings {

        String SUPPORTED = "hibernate.supported";

        String SHOW_SQL = "hibernate.show_sql";

        @Deprecated
        String OLD_SETTING = "hibernate.old_setting";

        @Deprecated(forRemoval = true)
        String FOR_REMOVAL_SETTING = "hibernate.for_removal_setting";

        @Deprecated
        String CONNECTION = "hibernate.connection";

        @Deprecated
        String KEYS_FACTORY = "hibernate.cache.keys_factory";
    }

    @Deprecated
    interface DeprecatedBaseSettings {

        String FROM_DEPRECATED_INTERFACE = "hibernate.from_deprecated_interface";

        @Deprecated
        String EXPLICITLY_DEPRECATED = "hibernate.explicitly_deprecated";
    }

    interface ChildSettings extends DeprecatedBaseSettings {

        String CHILD_SETTING = "hibernate.child_setting";

        @Deprecated
        String CHILD_OLD_SETTING = "hibernate.child_old_setting";
    }

    interface AdditionalSettings {

        @Deprecated
        String SUPPORTED = "hibernate.supported";

        String ADDITIONAL_SETTING = "hibernate.additional_setting";

        @Deprecated
        String ADDITIONAL_OLD_SETTING = "hibernate.additional_old_setting";
    }

    static final class NonMatchingSettings {

        private static final String PRIVATE_SETTING = "hibernate.private_setting";

        public static final Object OBJECT_SETTING = "hibernate.object_setting";

        public static String mutableSetting = "hibernate.mutable_setting";
    }

    static final class BrokenInitSettings {

        public static final String BROKEN_INIT_SETTING = initialize();

        private static String initialize() {
            throw new IllegalStateException("boom");
        }
    }
}
