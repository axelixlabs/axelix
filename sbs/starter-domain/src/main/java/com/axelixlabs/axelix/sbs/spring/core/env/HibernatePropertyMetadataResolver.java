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

import java.lang.annotation.AnnotationFormatError;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.env.DeprecationLevel;
import com.axelixlabs.axelix.common.utils.Lazy;
import com.axelixlabs.axelix.common.utils.PropertyNameNormalizer;
import com.axelixlabs.axelix.sbs.spring.core.env.PropertyMetadata.Deprecation;

/**
 * Resolves metadata for Hibernate settings configured under {@code spring.jpa.properties.hibernate.*}.
 * The settings known to the Hibernate version on the classpath are read reflectively from
 * {@code org.hibernate.cfg.AvailableSettings} and related settings holder interfaces.
 *
 * @author Soubhagya Behera
 */
public class HibernatePropertyMetadataResolver {

    private static final String SPRING_PROPERTIES_PREFIX = "spring.jpa.properties.";

    private static final String SPRING_HIBERNATE_PREFIX = SPRING_PROPERTIES_PREFIX + "hibernate.";

    private static final String SPRING_HIBERNATE_ENV_PREFIX = "SPRING_JPA_PROPERTIES_HIBERNATE_";

    private static final String HIBERNATE_PREFIX = "hibernate.";

    private static final List<String> SETTINGS_CLASS_NAMES = List.of(
            "org.hibernate.cfg.AvailableSettings",
            "org.hibernate.cfg.DialectSpecificSettings",
            "org.hibernate.cfg.StateManagementSettings");

    private static final List<String> PROTECTED_SETTING_PREFIXES = List.of(
            "hibernate.connection.",
            "hibernate.jndi.",
            "hibernate.c3p0.",
            "hibernate.proxool.",
            "hibernate.hikari.",
            "hibernate.agroal.",
            "hibernate.event.listener.",
            "hibernate.classcache.",
            "hibernate.collectioncache.",
            "hibernate.envers.",
            "hibernate.search.",
            "hibernate.validator.",
            "hibernate.ogm.",
            "hibernate.reactive.",
            "hibernate.spatial.");

    private static final String DEPRECATED_MESSAGE =
            "Hibernate property '%s' is deprecated in the Hibernate version on the classpath.";

    private static final String UNSUPPORTED_MESSAGE =
            "Hibernate property '%s' is not recognized by the Hibernate version on the classpath and has no effect.";

    private final PropertyNameNormalizer propertyNameNormalizer;

    private final List<String> settingsClassNames;

    private final String normalizedSpringHibernatePrefix;

    private final Lazy<SettingsIndex> settingsIndex;

    public HibernatePropertyMetadataResolver(PropertyNameNormalizer propertyNameNormalizer) {
        this(propertyNameNormalizer, SETTINGS_CLASS_NAMES);
    }

    HibernatePropertyMetadataResolver(PropertyNameNormalizer propertyNameNormalizer, List<String> settingsClassNames) {
        this.propertyNameNormalizer = propertyNameNormalizer;
        this.settingsClassNames = settingsClassNames;
        this.normalizedSpringHibernatePrefix = propertyNameNormalizer.normalize(SPRING_PROPERTIES_PREFIX + "hibernate");
        this.settingsIndex = Lazy.of(this::loadSettingsIndex);
    }

    @Nullable
    public PropertyMetadata getMetadata(String propertyName) {
        SettingsIndex index = settingsIndex.require();
        if (!index.available || propertyName.isEmpty()) {
            return null;
        }

        if (propertyName.indexOf('.') >= 0) {
            return resolveDottedProperty(propertyName, index);
        }
        if (propertyName.indexOf('_') >= 0) {
            return resolveEnvironmentVariable(propertyName, index);
        }
        return resolveNormalizedProperty(propertyName, index);
    }

    @Nullable
    private PropertyMetadata resolveDottedProperty(String propertyName, SettingsIndex index) {
        String lowerCasePropertyName = propertyName.toLowerCase(Locale.ROOT);
        if (!lowerCasePropertyName.startsWith(SPRING_HIBERNATE_PREFIX)) {
            return null;
        }

        String settingName = lowerCasePropertyName.substring(SPRING_PROPERTIES_PREFIX.length());
        if (HIBERNATE_PREFIX.equals(settingName)) {
            return null;
        }

        Setting setting = index.byCanonicalName.get(settingName);
        if (setting != null) {
            return toPropertyMetadata(setting, propertyName);
        }
        if (isProtectedSetting(settingName)) {
            return null;
        }
        return unsupportedProperty(propertyName);
    }

    @Nullable
    private PropertyMetadata resolveEnvironmentVariable(String propertyName, SettingsIndex index) {
        String upperCasePropertyName = propertyName.toUpperCase(Locale.ROOT);
        if (!upperCasePropertyName.startsWith(SPRING_HIBERNATE_ENV_PREFIX)) {
            return null;
        }

        String normalizedPropertyName = propertyNameNormalizer.normalize(propertyName);
        Setting setting = index.byNormalizedName.get(normalizedPropertyName);
        if (setting != null) {
            return toPropertyMetadata(setting, propertyName);
        }
        if (normalizedSpringHibernatePrefix.equals(normalizedPropertyName)
                || isProtectedEnvironmentVariable(upperCasePropertyName, index)) {
            return null;
        }
        return unsupportedProperty(propertyName);
    }

    @Nullable
    private PropertyMetadata resolveNormalizedProperty(String propertyName, SettingsIndex index) {
        String normalizedPropertyName = propertyNameNormalizer.normalize(propertyName);
        Setting setting = index.byNormalizedName.get(normalizedPropertyName);
        if (setting != null) {
            return toPropertyMetadata(setting, propertyName);
        }
        return null;
    }

    private boolean isProtectedSetting(String settingName) {
        for (String prefix : PROTECTED_SETTING_PREFIXES) {
            if (settingName.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private boolean isProtectedEnvironmentVariable(String upperCasePropertyName, SettingsIndex index) {
        for (String prefix : index.protectedEnvironmentPrefixes) {
            if (upperCasePropertyName.startsWith(prefix + "_") || upperCasePropertyName.equals(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private PropertyMetadata toPropertyMetadata(Setting setting, String propertyName) {
        if (!setting.deprecated) {
            return null;
        }
        return new PropertyMetadata(
                null, new Deprecation(String.format(DEPRECATED_MESSAGE, propertyName), DeprecationLevel.WARNING, null));
    }

    private PropertyMetadata unsupportedProperty(String propertyName) {
        return new PropertyMetadata(
                null, new Deprecation(String.format(UNSUPPORTED_MESSAGE, propertyName), DeprecationLevel.ERROR, null));
    }

    private SettingsIndex loadSettingsIndex() {
        if (settingsClassNames.isEmpty()) {
            return SettingsIndex.UNAVAILABLE;
        }

        Class<?> primarySettingsClass = loadClass(settingsClassNames.get(0));
        if (primarySettingsClass == null) {
            return SettingsIndex.UNAVAILABLE;
        }

        Map<String, Setting> settingsByCanonicalName = new HashMap<>();
        Map<String, Setting> settingsByNormalizedName = new HashMap<>();

        if (!scanSettingsClass(primarySettingsClass, settingsByCanonicalName, settingsByNormalizedName)) {
            return SettingsIndex.UNAVAILABLE;
        }

        for (int i = 1; i < settingsClassNames.size(); i++) {
            Class<?> settingsClass = loadClass(settingsClassNames.get(i));
            if (settingsClass != null) {
                scanSettingsClass(settingsClass, settingsByCanonicalName, settingsByNormalizedName);
            }
        }

        List<String> protectedEnvironmentPrefixes = new ArrayList<>(PROTECTED_SETTING_PREFIXES.size());
        for (String prefix : PROTECTED_SETTING_PREFIXES) {
            protectedEnvironmentPrefixes.add((SPRING_PROPERTIES_PREFIX + prefix.substring(0, prefix.length() - 1))
                    .toUpperCase(Locale.ROOT)
                    .replace('.', '_'));
        }

        return new SettingsIndex(
                Map.copyOf(settingsByCanonicalName),
                Map.copyOf(settingsByNormalizedName),
                List.copyOf(protectedEnvironmentPrefixes),
                true);
    }

    private boolean scanSettingsClass(
            Class<?> settingsClass,
            Map<String, Setting> settingsByCanonicalName,
            Map<String, Setting> settingsByNormalizedName) {
        Field[] fields;
        try {
            fields = settingsClass.getFields();
        } catch (LinkageError | SecurityException | TypeNotPresentException ignored) {
            return false;
        }

        for (Field field : fields) {
            try {
                Setting setting = readSetting(field);
                if (setting == null) {
                    continue;
                }

                settingsByCanonicalName.merge(setting.name, setting, HibernatePropertyMetadataResolver::merge);
                String normalizedPropertyName =
                        propertyNameNormalizer.normalize(SPRING_PROPERTIES_PREFIX + setting.name);
                settingsByNormalizedName.merge(
                        normalizedPropertyName, setting, HibernatePropertyMetadataResolver::merge);
            } catch (IllegalAccessException
                    | IllegalArgumentException
                    | LinkageError
                    | SecurityException
                    | TypeNotPresentException
                    | AnnotationFormatError ignored) {
                // Ignore fields whose values cannot be read or whose annotations cannot be inspected.
            }
        }
        return true;
    }

    @Nullable
    private Setting readSetting(Field field) throws IllegalAccessException {
        int modifiers = field.getModifiers();
        if (!Modifier.isStatic(modifiers) || !Modifier.isFinal(modifiers) || field.getType() != String.class) {
            return null;
        }

        Object fieldValue = field.get(null);
        if (!(fieldValue instanceof String)) {
            return null;
        }

        String settingName = (String) fieldValue;
        if (!settingName.startsWith(HIBERNATE_PREFIX) || HIBERNATE_PREFIX.equals(settingName)) {
            return null;
        }

        return new Setting(settingName, field.isAnnotationPresent(Deprecated.class));
    }

    private static Setting merge(Setting left, Setting right) {
        if (!left.deprecated || !right.deprecated) {
            return new Setting(left.name, false);
        }
        return left;
    }

    @Nullable
    private static Class<?> loadClass(String className) {
        Class<?> loadedClass = loadClass(className, Thread.currentThread().getContextClassLoader());
        if (loadedClass != null) {
            return loadedClass;
        }
        return loadClass(className, HibernatePropertyMetadataResolver.class.getClassLoader());
    }

    @Nullable
    private static Class<?> loadClass(String className, @Nullable ClassLoader classLoader) {
        if (classLoader == null) {
            return null;
        }
        try {
            return Class.forName(className, false, classLoader);
        } catch (ClassNotFoundException | LinkageError | SecurityException ignored) {
            return null;
        }
    }

    private static final class SettingsIndex {

        private static final SettingsIndex UNAVAILABLE = new SettingsIndex(Map.of(), Map.of(), List.of(), false);

        private final Map<String, Setting> byCanonicalName;

        private final Map<String, Setting> byNormalizedName;

        private final List<String> protectedEnvironmentPrefixes;

        private final boolean available;

        private SettingsIndex(
                Map<String, Setting> byCanonicalName,
                Map<String, Setting> byNormalizedName,
                List<String> protectedEnvironmentPrefixes,
                boolean available) {
            this.byCanonicalName = byCanonicalName;
            this.byNormalizedName = byNormalizedName;
            this.protectedEnvironmentPrefixes = protectedEnvironmentPrefixes;
            this.available = available;
        }
    }

    private static final class Setting {

        private final String name;

        private final boolean deprecated;

        private Setting(String name, boolean deprecated) {
            this.name = name;
            this.deprecated = deprecated;
        }
    }
}
