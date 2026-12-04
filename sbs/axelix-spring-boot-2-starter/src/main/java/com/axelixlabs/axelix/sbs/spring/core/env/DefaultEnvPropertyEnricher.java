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

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.env.EnvironmentEndpoint.EnvironmentDescriptor;
import org.springframework.boot.actuate.env.EnvironmentEndpoint.PropertySourceDescriptor;
import org.springframework.core.env.Environment;

import com.axelixlabs.axelix.common.contract.configprops.ConfigurationPropertiesEntry;
import com.axelixlabs.axelix.common.contract.env.Deprecation;
import com.axelixlabs.axelix.common.contract.env.EnvironmentFeed;
import com.axelixlabs.axelix.common.contract.env.InjectionPoint;
import com.axelixlabs.axelix.common.contract.env.Property;
import com.axelixlabs.axelix.common.contract.env.PropertySource;
import com.axelixlabs.axelix.common.utils.PropertyNameNormalizer;
import com.axelixlabs.axelix.sbs.spring.core.configprops.ConfigurationPropertiesService;
import com.axelixlabs.axelix.sbs.spring.core.env.PropertySourceDescription.PropertySourceDisplayData;

/**
 * Default implementation {@link EnvPropertyEnricher}
 *
 * @since 21.10.2025
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 */
public class DefaultEnvPropertyEnricher implements EnvPropertyEnricher {

    private final Environment environment;

    @Nullable
    private final ConfigurationPropertiesService configurationPropertiesService;

    private final PropertyNameNormalizer propertyNameNormalizer;

    private final PropertyMetadataExtractor metadataExtractor;

    private final ValueInjectionTrackerBeanPostProcessor valueInjectionTracker;

    public DefaultEnvPropertyEnricher(
            Environment environment,
            PropertyNameNormalizer propertyNameNormalizer,
            ObjectProvider<ConfigurationPropertiesService> configurationPropertiesServiceProvider,
            PropertyMetadataExtractor metadataExtractor,
            ValueInjectionTrackerBeanPostProcessor valueInjectionTracker) {
        this.configurationPropertiesService = configurationPropertiesServiceProvider.getIfAvailable();
        this.propertyNameNormalizer = propertyNameNormalizer;
        this.environment = environment;
        this.metadataExtractor = metadataExtractor;
        this.valueInjectionTracker = valueInjectionTracker;
    }

    @Override
    public EnvironmentFeed enrich(EnvironmentDescriptor originalDescriptor) {
        Map<String, String> configPropsMapping = buildConfigPropsMappingMap();

        List<PropertySource> enrichedSources = originalDescriptor.getPropertySources().stream()
                .map(source -> enrichPropertySource(source, configPropsMapping))
                .collect(Collectors.toList());

        return new EnvironmentFeed()
                .activeProfiles(originalDescriptor.getActiveProfiles())
                .defaultProfiles(Arrays.stream(environment.getDefaultProfiles()).collect(Collectors.toList()))
                .propertySources(enrichedSources);
    }

    private PropertySource enrichPropertySource(
            PropertySourceDescriptor source, Map<String, String> configPropsMapping) {

        List<Property> enrichedProperties = source.getProperties().entrySet().stream()
                .map(originalDescriptor -> {
                    String propertyName = originalDescriptor.getKey();
                    String normalizedName = propertyNameNormalizer.normalize(propertyName);
                    Object originalValue = originalDescriptor.getValue().getValue();
                    String stringValue = originalValue == null ? null : originalValue.toString();

                    String configPropsBeanName = configPropsMapping.getOrDefault(normalizedName, null);

                    PropertyMetadata metadata = metadataExtractor.getMetadata(normalizedName);

                    List<InjectionPoint> injectionPoints =
                            valueInjectionTracker.getInjectionPointsForProperty(normalizedName);

                    return new Property()
                            .name(propertyName)
                            .value(stringValue)
                            .configPropsBeanName(configPropsBeanName)
                            .description(Optional.ofNullable(metadata)
                                    .map(PropertyMetadata::getDescription)
                                    .orElse(null))
                            .deprecation(buildFromMetadata(metadata))
                            .injectionPoints(injectionPoints);
                })
                .collect(Collectors.toList());

        PropertySourceDisplayData displayData = PropertySourceDescription.resolveDisplayData(source.getName());

        return new PropertySource()
                .name(displayData.getDisplayName())
                .description(displayData.getDescription())
                .properties(enrichedProperties);
    }

    @Nullable
    private Deprecation buildFromMetadata(@Nullable PropertyMetadata propertyMetadata) {
        if (propertyMetadata == null || propertyMetadata.getDeprecation() == null) {
            return null;
        }

        PropertyMetadata.Deprecation deprecation = propertyMetadata.getDeprecation();
        return new Deprecation()
                .message(deprecation.getMessage())
                .level(deprecation.getLevel())
                .replacedBy(deprecation.getReplacedBy());
    }

    private Map<String, String> buildConfigPropsMappingMap() {
        if (configurationPropertiesService == null) {
            return Map.of();
        }

        Map<String, String> configPropsMapping = new HashMap<>();

        configurationPropertiesService
                .getConfigProps()
                .getBeans()
                .forEach((bean) -> applyPrefixAndProperty(
                        bean.getPrefix(), bean.getProperties(), configPropsMapping, bean.getBeanName()));

        return configPropsMapping;
    }

    private void applyPrefixAndProperty(
            String prefix,
            List<ConfigurationPropertiesEntry> properties,
            Map<String, String> configPropsMapping,
            String beanName) {
        for (var property : properties) {
            String fullProperty = propertyNameNormalizer.normalize(prefix + property.getKey());
            configPropsMapping.put(fullProperty, beanName);
        }
    }
}
