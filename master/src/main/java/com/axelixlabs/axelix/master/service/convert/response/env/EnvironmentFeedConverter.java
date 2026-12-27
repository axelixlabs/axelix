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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.env.Deprecation;
import com.axelixlabs.axelix.common.contract.env.EnvironmentFeed;
import com.axelixlabs.axelix.common.contract.env.InjectionPoint;
import com.axelixlabs.axelix.common.contract.env.Property;
import com.axelixlabs.axelix.common.contract.env.PropertySource;
import com.axelixlabs.axelix.master.api.external.response.DangerousValueResponse;
import com.axelixlabs.axelix.master.api.external.response.FindingResponse;
import com.axelixlabs.axelix.master.api.external.response.env.EnvironmentFeedResponse;
import com.axelixlabs.axelix.master.domain.findings.FindingId;
import com.axelixlabs.axelix.master.service.convert.response.Converter;
import com.axelixlabs.axelix.master.service.env.DangerousPropertyDetector;
import com.axelixlabs.axelix.master.service.env.DangerousPropertyDetector.PropertyFindings;
import com.axelixlabs.axelix.master.service.transport.PropertySanitizer;

/**
 * The {@link Converter} from {@link EnvironmentFeed} to {@link EnvironmentFeedResponse}. The findings are
 * resolved by {@link DangerousPropertyDetector}.
 *
 * @author Sergey Cherkasov
 */
@Service
public class EnvironmentFeedConverter implements Converter<EnvironmentFeed, EnvironmentFeedResponse> {

    private static final PropertyFindings NO_FINDINGS = new PropertyFindings(null, null);

    private final DangerousPropertyDetector dangerousPropertyDetector;
    private final PropertySanitizer propertySanitizer;

    public EnvironmentFeedConverter(
            DangerousPropertyDetector dangerousPropertyDetector, PropertySanitizer propertySanitizer) {
        this.dangerousPropertyDetector = dangerousPropertyDetector;
        this.propertySanitizer = propertySanitizer;
    }

    @Override
    public @NonNull EnvironmentFeedResponse convertNonNull(@NonNull EnvironmentFeed source) {
        propertySanitizer.sanitize(source);
        Map<Property, PropertyFindings> findings = dangerousPropertyDetector.detect(source);
        List<EnvironmentFeedResponse.PropertySource> propertySources = new ArrayList<>();

        for (PropertySource propertySource : source.getPropertySources()) {
            List<EnvironmentFeedResponse.Property> properties = new ArrayList<>();

            for (Property property : propertySource.getProperties()) {
                PropertyFindings detected = findings.getOrDefault(property, NO_FINDINGS);
                properties.add(new EnvironmentFeedResponse.Property(
                        property.getName(),
                        property.getValue(),
                        property.getConfigPropsBeanName(),
                        property.getDescription(),
                        convertDeprecation(property.getDeprecation(), detected.deprecationId()),
                        convertInjectionPoints(property.getInjectionPoints()),
                        DangerousValueResponse.from(detected.dangerousValue())));
            }

            propertySources.add(new EnvironmentFeedResponse.PropertySource(
                    propertySource.getName(), propertySource.getDescription(), properties));
        }

        return new EnvironmentFeedResponse(source.getActiveProfiles(), source.getDefaultProfiles(), propertySources);
    }

    private EnvironmentFeedResponse.@Nullable Deprecation convertDeprecation(
            @Nullable Deprecation deprecation, @Nullable FindingId findingId) {
        return deprecation == null
                ? null
                : new EnvironmentFeedResponse.Deprecation(
                        deprecation.getMessage(),
                        deprecation.getLevel(),
                        deprecation.getReplacedBy(),
                        findingId == null ? null : FindingResponse.from(findingId));
    }

    private @Nullable List<EnvironmentFeedResponse.InjectionPoint> convertInjectionPoints(
            @Nullable List<InjectionPoint> injectionPoints) {
        if (injectionPoints == null) {
            return null;
        }

        return injectionPoints.stream()
                .map(injectionPoint -> new EnvironmentFeedResponse.InjectionPoint(
                        injectionPoint.getBeanName(),
                        injectionPoint.getInjectionType(),
                        injectionPoint.getTargetName(),
                        injectionPoint.getPropertyExpression()))
                .toList();
    }
}
