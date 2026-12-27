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

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.env.Deprecation;
import com.axelixlabs.axelix.common.contract.env.EnvironmentFeed;
import com.axelixlabs.axelix.common.contract.env.Property;
import com.axelixlabs.axelix.common.contract.env.PropertySource;
import com.axelixlabs.axelix.common.utils.PropertyNameNormalizer;
import com.axelixlabs.axelix.master.domain.DangerousPropertyValue;
import com.axelixlabs.axelix.master.domain.DangerousPropertyValue.DangerousValue;
import com.axelixlabs.axelix.master.domain.findings.FindingId;

/**
 * Default {@link DangerousPropertyDetector}.
 *
 * @author Sergey Cherkasov
 */
@Service
public class DefaultDangerousPropertyDetector implements DangerousPropertyDetector {

    private static final FindingId DEPRECATED_PROPERTY = new FindingId("AXLX-1025");
    private static final FindingId UNSUPPORTED_PROPERTY = new FindingId("AXLX-1026");

    private final PropertyNameNormalizer propertyNameNormalizer;

    public DefaultDangerousPropertyDetector(PropertyNameNormalizer propertyNameNormalizer) {
        this.propertyNameNormalizer = propertyNameNormalizer;
    }

    @Override
    public Map<Property, PropertyFindings> detect(EnvironmentFeed feed) {
        Map<String, Property> effectiveProperties = new HashMap<>();

        for (PropertySource propertySource : feed.getPropertySources()) {
            for (Property property : propertySource.getProperties()) {
                effectiveProperties.putIfAbsent(propertyNameNormalizer.normalize(property.getName()), property);
            }
        }

        Map<Property, PropertyFindings> findings = new IdentityHashMap<>();

        effectiveProperties.forEach((normalizedName, property) -> {
            DangerousValue dangerousProperty = DangerousPropertyValue.resolve(normalizedName, property.getValue());

            Deprecation deprecation = property.getDeprecation();
            FindingId deprecationId = null;
            if (deprecation != null) {
                deprecationId = switch (deprecation.getLevel()) {
                    case WARNING -> DEPRECATED_PROPERTY;
                    case ERROR -> UNSUPPORTED_PROPERTY;
                };
            }

            if (dangerousProperty != null || deprecationId != null) {
                findings.put(property, new PropertyFindings(dangerousProperty, deprecationId));
            }
        });

        return findings;
    }
}
