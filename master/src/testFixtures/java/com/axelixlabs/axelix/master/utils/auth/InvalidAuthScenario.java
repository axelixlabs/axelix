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
package com.axelixlabs.axelix.master.utils.auth;

import java.util.function.Function;

import org.springframework.test.web.servlet.client.RestTestClient;

import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;

/**
 * This enum contains a set of invalid authentication scenarios used to parameterize API integration tests.
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 */
public enum InvalidAuthScenario {

    // Request without a cookies with an authentication token.
    NO_COOKIE(RestTestClientBuilder::withoutToken),

    // Request with an expired authentication token.
    EXPIRED_TOKEN(RestTestClientBuilder::withExpiredToken),

    // Request with a malformed authentication token.
    MALFORMED_TOKEN(RestTestClientBuilder::withMalformedToken);

    /**
     * Modifier function that applies an invalid authentication scenario
     * to {@link RestTestClientBuilder} and returns {@link RestTestClient}.
     */
    private final Function<RestTestClientBuilder, RestTestClient> modifier;

    InvalidAuthScenario(Function<RestTestClientBuilder, RestTestClient> modifier) {
        this.modifier = modifier;
    }

    public Function<RestTestClientBuilder, RestTestClient> getModifier() {
        return modifier;
    }
}
