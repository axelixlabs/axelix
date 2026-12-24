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
package com.axelixlabs.axelix.master.domain.http;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.axelixlabs.axelix.common.domain.http.QueryParameter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.of;

/**
 * Tests for the {@link HttpUrl}.
 *
 * @author Mikhail Polivakha
 */
class HttpUrlTest {

    @MethodSource(value = "args")
    @ParameterizedTest
    @DisplayName("Should expand the HTTP Url")
    void testExpandingUrl(
            String url, String eventualUrl, Map<String, String> valuesMap, QueryParameter<?>[] queryParameters) {
        HttpUrl httpUrl = new HttpUrl(url);

        String expand = httpUrl.expand(valuesMap, Arrays.stream(queryParameters).collect(Collectors.toList()));

        assertThat(expand).isEqualTo(eventualUrl);
    }

    @ParameterizedTest
    @ValueSource(strings = {".", ".."})
    void rejectsDotSegmentAsPathVariable(String value) {
        // given.
        HttpUrl url = new HttpUrl("/reports/{name}");

        // when / then.
        assertThatThrownBy(() -> url.expand(Map.of("name", value), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    static Stream<Arguments> args() {
        return Stream.of(
                of(
                        "/health/{component}",
                        "/health/database?key1=value1&key2=value2",
                        Map.of("component", "database"),
                        new QueryParameter[] {
                            new SingleValueQueryParameter("key1", "value1"),
                            new SingleValueQueryParameter("key2", "value2")
                        }),
                of("/health", "/health?key1=value1", Map.of(), new QueryParameter[] {
                    new SingleValueQueryParameter("key1", "value1")
                }),
                of("/path/{var1}/{var2}", "/path/value1", Map.of("var1", "value1"), new QueryParameter[] {}),
                of("/path/{var1}", "/path", Map.of(), new QueryParameter[] {}),
                of(
                        "/health/{component}/sub-component",
                        "/health/redis/sub-component?key2=value2",
                        Map.of("component", "redis"),
                        new QueryParameter[] {new SingleValueQueryParameter("key2", "value2")}),
                of("/health", "/health?key2=value2", Map.of(), new QueryParameter[] {
                    new SingleValueQueryParameter("key2", "value2")
                }),
                of("/health", "/health?action=end%20of%20minor", Map.of(), new QueryParameter[] {
                    new SingleValueQueryParameter("action", "end of minor")
                }),
                of("/health/data", "/health/data", Map.of(), new QueryParameter[] {}),
                of(
                        "/reports/{name}",
                        "/reports/monthly%20summary",
                        Map.of("name", "monthly summary"),
                        new QueryParameter[] {}),
                of(
                        "/reports/{name}",
                        "/reports/Sales%2FNorth%20%231",
                        Map.of("name", "Sales/North #1"),
                        new QueryParameter[] {}),
                of("/{cache.name}", "/my-cache", Map.of("cache.name", "my-cache"), new QueryParameter[] {}),
                of(
                        "/{cacheManager}/{cacheName}/clear",
                        "/myManager/myCache/clear",
                        Map.of("cacheManager", "myManager", "cacheName", "myCache"),
                        new QueryParameter[] {}),
                of(
                        "/{first}/{second}/{first}/{third}",
                        "/A/B/A/C",
                        Map.of("first", "A", "second", "B", "third", "C"),
                        new QueryParameter[] {}));
    }
}
