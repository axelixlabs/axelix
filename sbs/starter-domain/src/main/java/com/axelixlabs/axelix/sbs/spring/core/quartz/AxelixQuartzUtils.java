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
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * Common utilities for Axelix Quartz integration.
 *
 * @author Nikita Kirillov
 */
public final class AxelixQuartzUtils {

    /**
     * Identifies executions requested manually through Axelix.
     */
    public static final String MANUAL_EXECUTION_MARKER = "axelix.quartz.manualExecution";

    // Method name used with Spring Boot 3.5 and later.
    private static final String CONCURRENT_EXECUTION_DISALLOWED_METHOD = "isConcurrentExecutionDisallowed";
    // Legacy method name used with Spring Boot 2 and Spring Boot 3.4 and earlier.
    private static final String LEGACY_CONCURRENT_EXECUTION_DISALLOWED_METHOD = "isConcurrentExectionDisallowed";

    private static final Map<Class<?>, Function<String, Object>> CONVERTERS = Map.of(
            String.class, value -> value,
            Boolean.class, AxelixQuartzUtils::parseBoolean,
            Byte.class, Byte::valueOf,
            Short.class, Short::valueOf,
            Integer.class, Integer::valueOf,
            Long.class, Long::valueOf,
            Float.class, Float::valueOf,
            Double.class, Double::valueOf);

    private AxelixQuartzUtils() {}

    /**
     * Resolves the method that reports whether concurrent executions are disallowed.
     *
     * @param jobDetailType the job detail type.
     * @throws IllegalStateException if neither supported method is available.
     */
    public static Method resolveConcurrentExecutionDisallowedMethod(Class<?> jobDetailType) {
        try {
            return jobDetailType.getMethod(CONCURRENT_EXECUTION_DISALLOWED_METHOD);
        } catch (NoSuchMethodException e) {
            try {
                return jobDetailType.getMethod(LEGACY_CONCURRENT_EXECUTION_DISALLOWED_METHOD);
            } catch (NoSuchMethodException missing) {
                throw new IllegalStateException("Unsupported Quartz JobDetail API", missing);
            }
        }
    }

    /**
     * @return whether the value has a supported non-null scalar type.
     */
    public static boolean isEditableParameter(@Nullable Object value) {
        return value != null && CONVERTERS.containsKey(value.getClass());
    }

    /**
     * Copies the parameters and applies overrides using their existing Java types.
     *
     * @throws QuartzTriggerParameterException if a key or value is unsupported or invalid.
     */
    public static Map<String, Object> convertTriggerParameters(
            Map<String, Object> parameters, Map<String, String> overrides) {
        Map<String, Object> result = new HashMap<>(parameters);
        overrides.forEach((name, text) -> {
            Object original = parameters.get(name);
            Function<String, Object> converter = original == null ? null : CONVERTERS.get(original.getClass());
            if (MANUAL_EXECUTION_MARKER.equals(name) || converter == null || text == null) {
                throw new QuartzTriggerParameterException("Unsupported Quartz trigger parameter: " + name);
            }
            try {
                result.put(name, converter.apply(text));
            } catch (NumberFormatException e) {
                throw new QuartzTriggerParameterException("Invalid Quartz trigger parameter: " + name, e);
            }
        });
        return result;
    }

    private static boolean parseBoolean(String value) {
        if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
            throw new QuartzTriggerParameterException("Invalid Quartz boolean parameter");
        }
        return Boolean.parseBoolean(value);
    }
}
