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

import java.util.List;
import java.util.stream.Collectors;

import com.axelixlabs.axelix.common.domain.http.QueryParameter;

/**
 * The {@link QueryParameter} that can have multiple values. Renders to repeated values, e.g.
 * {@code key=value1&key=value2&key=value3}. Comma-joined values are deliberately not used: a comma
 * may be a regular character inside a single value, so it cannot serve as the values delimiter
 * (GH-2093).
 *
 * @author Mikhail Polivakha
 * @author Denis Ukhanov
 */
public class MultiValueQueryParameter implements QueryParameter<List<String>> {

    private final String key;
    private final List<String> values;

    public MultiValueQueryParameter(String key, List<String> values) {
        this.key = key;
        this.values = values;
    }

    @Override
    public String key() {
        return key;
    }

    @Override
    public List<String> value() {
        return values;
    }

    @Override
    public String toEncodedString() {
        String encodedKey = QueryParameter.encodeUrlComponent(key());

        return value().stream()
                .map(singleValue -> encodedKey + "=" + QueryParameter.encodeUrlComponent(singleValue))
                .collect(Collectors.joining("&"));
    }
}
