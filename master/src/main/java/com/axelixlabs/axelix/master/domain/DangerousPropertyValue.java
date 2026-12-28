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
package com.axelixlabs.axelix.master.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.utils.DefaultPropertyNameNormalizer;
import com.axelixlabs.axelix.common.utils.PropertyNameNormalizer;
import com.axelixlabs.axelix.master.domain.findings.FindingId;

/**
 * The dictionary of the property values that we consider dangerous in production. Each constant groups
 * the dangerous values of one property with their finding IDs and safer alternatives.
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 */
public enum DangerousPropertyValue {
    OPEN_IN_VIEW(
            "spring.jpa.open-in-view",
            Set.of(
                    new DangerousValue("true", new FindingId("AXLX-1000"), "false"),
                    new DangerousValue(null, new FindingId("AXLX-1000"), "false"))),

    DDL_AUTO_CREATE(
            "spring.jpa.hibernate.ddl-auto",
            Set.of(
                    new DangerousValue("create", new FindingId("AXLX-1001"), "validate"),
                    new DangerousValue("create-drop", new FindingId("AXLX-1019"), "validate"),
                    new DangerousValue("update", new FindingId("AXLX-1020"), "validate"))),

    LIQUIBASE_DROP_FIRST(
            "spring.liquibase.drop-first", Set.of(new DangerousValue("true", new FindingId("AXLX-1002"), "false"))),

    FLYWAY_CLEAN_ENABLED(
            "spring.flyway.clean-disabled", Set.of(new DangerousValue("false", new FindingId("AXLX-1003"), "true"))),

    H2_CONSOLE_ENABLED(
            "spring.h2.console.enabled", Set.of(new DangerousValue("true", new FindingId("AXLX-1018"), "false"))),

    SHOW_SQL("spring.jpa.show-sql", Set.of(new DangerousValue("true", new FindingId("AXLX-1004"), "false"))),

    HIBERNATE_JDBC_BIND_TRACE(
            "logging.level.org.hibernate.orm.jdbc.bind",
            Set.of(new DangerousValue("TRACE", new FindingId("AXLX-1005"), "INFO"))),

    HIBERNATE_JDBC_EXTRACT_TRACE(
            "logging.level.org.hibernate.orm.jdbc.extract",
            Set.of(new DangerousValue("TRACE", new FindingId("AXLX-1006"), "INFO"))),

    ENABLE_LAZY_LOAD_NO_TRANS(
            "spring.jpa.properties.hibernate.enable_lazy_load_no_trans",
            Set.of(new DangerousValue("true", new FindingId("AXLX-1007"), "false"))),

    HIBERNATE_DEFAULT_BATCH_FETCH_SIZE(
            "spring.jpa.properties.hibernate.default_batch_fetch_size",
            Set.of(
                    new DangerousValue("0", new FindingId("AXLX-1024"), "32"),
                    new DangerousValue("1", new FindingId("AXLX-1024"), "32"))),

    INCLUDE_STACKTRACE_ALWAYS(
            "server.error.include-stacktrace",
            Set.of(
                    new DangerousValue("always", new FindingId("AXLX-1008"), "never"),
                    new DangerousValue("on-param", new FindingId("AXLX-1021"), "never"))),

    INCLUDE_MESSAGE_ALWAYS(
            "server.error.include-message",
            Set.of(
                    new DangerousValue("always", new FindingId("AXLX-1009"), "never"),
                    new DangerousValue("on-param", new FindingId("AXLX-1022"), "never"))),

    INCLUDE_BINDING_ERRORS_ALWAYS(
            "server.error.include-binding-errors",
            Set.of(
                    new DangerousValue("always", new FindingId("AXLX-1010"), "never"),
                    new DangerousValue("on-param", new FindingId("AXLX-1023"), "never"))),

    INCLUDE_EXCEPTION(
            "server.error.include-exception", Set.of(new DangerousValue("true", new FindingId("AXLX-1011"), "false"))),

    WEB_INCLUDE_STACKTRACE_ALWAYS(
            "spring.web.error.include-stacktrace",
            Set.of(
                    new DangerousValue("always", new FindingId("AXLX-1008"), "never"),
                    new DangerousValue("on-param", new FindingId("AXLX-1021"), "never"))),

    WEB_INCLUDE_MESSAGE_ALWAYS(
            "spring.web.error.include-message",
            Set.of(
                    new DangerousValue("always", new FindingId("AXLX-1009"), "never"),
                    new DangerousValue("on-param", new FindingId("AXLX-1022"), "never"))),

    WEB_INCLUDE_BINDING_ERRORS_ALWAYS(
            "spring.web.error.include-binding-errors",
            Set.of(
                    new DangerousValue("always", new FindingId("AXLX-1010"), "never"),
                    new DangerousValue("on-param", new FindingId("AXLX-1023"), "never"))),

    WEB_INCLUDE_EXCEPTION(
            "spring.web.error.include-exception",
            Set.of(new DangerousValue("true", new FindingId("AXLX-1011"), "false"))),

    MVC_LOG_REQUEST_DETAILS(
            "spring.mvc.log-request-details", Set.of(new DangerousValue("true", new FindingId("AXLX-1012"), "false"))),

    CODEC_LOG_REQUEST_DETAILS(
            "spring.codec.log-request-details",
            Set.of(new DangerousValue("true", new FindingId("AXLX-1013"), "false"))),

    HTTP_CODECS_LOG_REQUEST_DETAILS(
            "spring.http.codecs.log-request-details",
            Set.of(new DangerousValue("true", new FindingId("AXLX-1013"), "false"))),

    ALLOW_BEAN_DEFINITION_OVERRIDING(
            "spring.main.allow-bean-definition-overriding",
            Set.of(new DangerousValue("true", new FindingId("AXLX-1025"), "false"))),

    IMMEDIATE_SHUTDOWN(
            "server.shutdown", Set.of(new DangerousValue("immediate", new FindingId("AXLX-1014"), "graceful"))),

    ENV_SHOW_VALUES_ALWAYS(
            "management.endpoint.env.show-values",
            Set.of(new DangerousValue("always", new FindingId("AXLX-1015"), "never"))),

    CONFIGPROPS_SHOW_VALUES_ALWAYS(
            "management.endpoint.configprops.show-values",
            Set.of(new DangerousValue("always", new FindingId("AXLX-1016"), "never"))),

    EXPOSURE_INCLUDE_ALL(
            "management.endpoints.web.exposure.include",
            Set.of(new DangerousValue("*", new FindingId("AXLX-1017"), "health,info")));

    private static final Map<String, DangerousPropertyValue> BY_NORMALIZED_NAME = buildIndex();

    private final String propertyName;
    private final Set<DangerousValue> dangerousValues;

    DangerousPropertyValue(String propertyName, Set<DangerousValue> dangerousValues) {
        this.propertyName = propertyName;
        this.dangerousValues = dangerousValues;
    }

    public String getPropertyName() {
        return propertyName;
    }

    public Set<DangerousValue> getDangerousValues() {
        return dangerousValues;
    }

    /**
     * @param normalizedPropertyName the property name, already normalized by the {@link PropertyNameNormalizer}.
     * @param value                  the value the property is set to.
     * @return the matching constant, {@code null} when we consider the combination fine.
     */
    public static @Nullable DangerousValue resolve(String normalizedPropertyName, @Nullable String value) {
        DangerousPropertyValue candidate = BY_NORMALIZED_NAME.get(normalizedPropertyName);

        if (candidate == null) {
            return null;
        }

        for (DangerousValue dangerousValue : candidate.getDangerousValues()) {
            boolean matches = dangerousValue.value() == null
                    ? value == null
                    : dangerousValue.value().equalsIgnoreCase(value);
            if (matches) {
                return dangerousValue;
            }
        }

        return null;
    }

    private static Map<String, DangerousPropertyValue> buildIndex() {
        PropertyNameNormalizer normalizer = new DefaultPropertyNameNormalizer();
        Map<String, DangerousPropertyValue> index = new HashMap<>();

        for (DangerousPropertyValue dangerousProperty : values()) {
            index.computeIfAbsent(normalizer.normalize(dangerousProperty.propertyName), _ -> dangerousProperty);
        }

        return index;
    }

    /**
     * @param value the value considered dangerous, matched without regard to case. May be {@code null}
     *              when null itself is dangerous.
     * @param findingId the finding that explains why this value is risky
     * @param alternative the alternative value to be used instead
     */
    public record DangerousValue(@Nullable String value, FindingId findingId, String alternative) {}
}
