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
package com.axelixlabs.axelix.common.auth.service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.axelixlabs.axelix.common.auth.core.JwtAlgorithm;
import com.axelixlabs.axelix.common.auth.exception.JwtTokenGenerationException;
import com.axelixlabs.axelix.common.testfixtures.JwtTestTokens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JwtEncoder} with {@link HmacSigningStrategy}.
 *
 * @author Artemiy Degtyarev
 */
class JwtEncoderTest {

    private final JwtJsonCodec jsonCodec = new Jackson2JwtJsonCodec();

    @ParameterizedTest
    @EnumSource(JwtAlgorithm.class)
    void shouldProduceSignedJwsCompactToken(JwtAlgorithm algorithm) {
        // given.
        String signingKey = key(algorithm.getMinKeyLength());
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", "axelix-master");
        claims.put("iat", 1700000000L);
        claims.put("exp", 1700000060L);
        String expected = JwtTestTokens.builder()
                .subject("axelix-master")
                .claim("iat", 1700000000L)
                .claim("exp", 1700000060L)
                .signWith(signingKey, algorithm.getAlgorithmName());

        // when.
        String token = new JwtEncoder(new HmacSigningStrategy(algorithm, signingKey), jsonCodec).encode(claims);

        // then.
        assertThat(token).isEqualTo(expected);
    }

    @Test
    void shouldFailWhenClaimsCannotBeSerialized() {
        // given.
        JwtEncoder encoder = new JwtEncoder(new HmacSigningStrategy(JwtAlgorithm.HMAC256, key(32)), jsonCodec);

        // when / then.
        assertThatThrownBy(() -> encoder.encode(new Object())).isInstanceOf(JwtTokenGenerationException.class);
    }

    static String key(int length) {
        char[] chars = new char[length];
        Arrays.fill(chars, 'k');
        return new String(chars);
    }
}
