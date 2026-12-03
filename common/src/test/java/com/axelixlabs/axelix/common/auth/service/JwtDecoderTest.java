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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.axelixlabs.axelix.common.auth.core.JwtAlgorithm;
import com.axelixlabs.axelix.common.auth.exception.ExpiredJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.JwtParsingException;
import com.axelixlabs.axelix.common.testfixtures.JwtTestTokens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JwtDecoder} with {@link HmacVerificationStrategy}.
 *
 *
 * @author Artemiy Degtyarev
 */
class JwtDecoderTest {

    private static final String KEY_64 = JwtEncoderTest.key(64);

    private static final long NOW = Instant.now().getEpochSecond();

    private static final String VALID_CLAIMS =
            "{\"sub\":\"axelix-master\",\"iat\":" + NOW + ",\"exp\":" + (NOW + 60) + "}";

    private final JwtJsonCodec jsonCodec = new Jackson2JwtJsonCodec();

    @ParameterizedTest
    @EnumSource(JwtAlgorithm.class)
    void shouldVerifySignedToken(JwtAlgorithm algorithm) {
        // given.
        String signingKey = JwtEncoderTest.key(algorithm.getMinKeyLength());
        String token = JwtTestTokens.builder()
                .subject("axelix-master")
                .issuedAt(Instant.ofEpochSecond(NOW))
                .expiration(Instant.ofEpochSecond(NOW + 60))
                .claim("roles", List.of(Map.of("name", "ADMIN")))
                .signWith(signingKey, algorithm.getAlgorithmName());

        // when.
        JwtClaims claims = decoder(signingKey).decode(token);

        // then.
        assertThat(claims.getSubject()).isEqualTo("axelix-master");
        assertThat(claims.getIssuedAt()).isEqualTo(Instant.ofEpochSecond(NOW));
        assertThat(claims.getExpiration()).isEqualTo(Instant.ofEpochSecond(NOW + 60));
        assertThat(claims.asMap()).containsKey("roles");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t\n"})
    void shouldThrowParsingExceptionForBlankToken(String token) {
        // when / then.
        assertThatThrownBy(() -> decoder(KEY_64).decode(token)).isInstanceOf(JwtParsingException.class);
    }

    static Stream<Arguments> tokens() {
        return Stream.of(
                Arguments.of("valid HS256", hs("HS256", VALID_CLAIMS, KEY_64), KEY_64, Outcome.VALID),
                Arguments.of("valid HS384", hs("HS384", VALID_CLAIMS, KEY_64), KEY_64, Outcome.VALID),
                Arguments.of("valid HS512", hs("HS512", VALID_CLAIMS, KEY_64), KEY_64, Outcome.VALID),
                Arguments.of("no exp", hs("HS256", "{\"sub\":\"a\"}", KEY_64), KEY_64, Outcome.VALID),
                Arguments.of(
                        "numeric string exp",
                        hs("HS256", "{\"exp\":\"" + (NOW + 60) + "\"}", KEY_64),
                        KEY_64,
                        Outcome.VALID),
                Arguments.of(
                        "unknown header",
                        signed("{\"alg\":\"HS256\",\"kid\":\"1\"}", VALID_CLAIMS, KEY_64),
                        KEY_64,
                        Outcome.VALID),
                Arguments.of(
                        "empty crit",
                        signed("{\"alg\":\"HS256\",\"crit\":[]}", VALID_CLAIMS, KEY_64),
                        KEY_64,
                        Outcome.VALID),
                Arguments.of("expired", hs("HS256", "{\"exp\":" + (NOW - 10) + "}", KEY_64), KEY_64, Outcome.EXPIRED),
                Arguments.of(
                        "not yet valid", hs("HS256", "{\"nbf\":" + (NOW + 600) + "}", KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of("wrong key", hs("HS256", VALID_CLAIMS, KEY_64), JwtEncoderTest.key(65), Outcome.INVALID),
                Arguments.of(
                        "key shorter than algorithm requires",
                        hs("HS512", VALID_CLAIMS, JwtEncoderTest.key(48)),
                        JwtEncoderTest.key(48),
                        Outcome.INVALID),
                Arguments.of(
                        "tampered payload", tamperPayload(hs("HS256", VALID_CLAIMS, KEY_64)), KEY_64, Outcome.INVALID),
                Arguments.of(
                        "alg none", b64("{\"alg\":\"none\"}") + "." + b64(VALID_CLAIMS) + ".", KEY_64, Outcome.INVALID),
                Arguments.of(
                        "alg none with signature",
                        signed("{\"alg\":\"none\"}", VALID_CLAIMS, KEY_64),
                        KEY_64,
                        Outcome.INVALID),
                Arguments.of(
                        "lowercase alg", signed("{\"alg\":\"hs256\"}", VALID_CLAIMS, KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of("RS256 alg", signed("{\"alg\":\"RS256\"}", VALID_CLAIMS, KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of("missing alg", signed("{}", VALID_CLAIMS, KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of(
                        "critical header",
                        signed("{\"alg\":\"HS256\",\"crit\":[\"exp\"],\"exp\":1}", VALID_CLAIMS, KEY_64),
                        KEY_64,
                        Outcome.INVALID),
                Arguments.of(
                        "compressed payload",
                        signed("{\"alg\":\"HS256\",\"zip\":\"DEF\"}", VALID_CLAIMS, KEY_64),
                        KEY_64,
                        Outcome.INVALID),
                Arguments.of(
                        "content type",
                        signed("{\"alg\":\"HS256\",\"cty\":\"JWT\"}", VALID_CLAIMS, KEY_64),
                        KEY_64,
                        Outcome.INVALID),
                Arguments.of(
                        "payload is not JSON", signed("{\"alg\":\"HS256\"}", "hello", KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of(
                        "payload is JSON array", signed("{\"alg\":\"HS256\"}", "[1]", KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of("sub is not a string", hs("HS256", "{\"sub\":1}", KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of("exp is not a number", hs("HS256", "{\"exp\":true}", KEY_64), KEY_64, Outcome.INVALID),
                Arguments.of(
                        "header is not JSON", b64("x") + "." + b64(VALID_CLAIMS) + ".c2ln", KEY_64, Outcome.INVALID),
                Arguments.of("two parts", "a.b", KEY_64, Outcome.INVALID),
                Arguments.of("four parts", "a.b.c.d", KEY_64, Outcome.INVALID),
                Arguments.of(
                        "missing signature",
                        b64("{\"alg\":\"HS256\"}") + "." + b64(VALID_CLAIMS) + ".",
                        KEY_64,
                        Outcome.INVALID),
                Arguments.of("whitespace", hs("HS256", VALID_CLAIMS, KEY_64) + " ", KEY_64, Outcome.INVALID),
                Arguments.of("not base64url", "@@@." + b64(VALID_CLAIMS) + ".c2ln", KEY_64, Outcome.INVALID),
                Arguments.of("malformed", "malformed", KEY_64, Outcome.INVALID));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tokens")
    void shouldVerifyToken(String description, String token, String signingKey, Outcome expected) {
        // when.
        Outcome actual = ours(token, signingKey);

        // then.
        assertThat(actual).isEqualTo(expected);
    }

    private JwtDecoder decoder(String signingKey) {
        return new JwtDecoder(new HmacVerificationStrategy(signingKey), jsonCodec);
    }

    private Outcome ours(String token, String signingKey) {
        try {
            decoder(signingKey).decode(token);
            return Outcome.VALID;
        } catch (ExpiredJwtTokenException e) {
            return Outcome.EXPIRED;
        } catch (InvalidJwtTokenException e) {
            return Outcome.INVALID;
        }
    }

    private static String hs(String alg, String claims, String signingKey) {
        return signed("{\"alg\":\"" + alg + "\"}", claims, signingKey);
    }

    /**
     * Signs arbitrary header and payload with the HMAC-SHA algorithm named in the header, HS256 by default.
     */
    private static String signed(String header, String payload, String signingKey) {
        String alg = header.contains("HS512") ? "HS512" : header.contains("HS384") ? "HS384" : "HS256";
        return JwtTestTokens.builder().headerJson(header).payload(payload).signWith(signingKey, alg);
    }

    private static String tamperPayload(String token) {
        String[] parts = token.split("\\.");
        return parts[0] + "." + b64("{\"sub\":\"attacker\"}") + "." + parts[2];
    }

    private static String b64(String value) {
        return JwtTestTokens.base64Url(value);
    }

    enum Outcome {
        VALID,
        EXPIRED,
        INVALID
    }
}
