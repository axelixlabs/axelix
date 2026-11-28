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
package com.axelixlabs.axelix.master.service.auth.oauth;

import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.common.auth.exception.JwtParsingException;
import com.axelixlabs.axelix.common.testfixtures.JwtTestTokens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JwkPublicKeys}.
 *
 * @author Artemiy Degtyarev
 */
class JwkPublicKeysTest {

    static Stream<PublicKey> supportedKeys() throws Exception {
        return Stream.of(rsa(), ec("secp256r1"), ec("secp384r1"), ec("secp521r1"));
    }

    @ParameterizedTest
    @MethodSource("supportedKeys")
    void shouldBuildPublicKeyFromJwk(PublicKey expected) throws Exception {
        // given.
        Map<String, Object> jwks =
                Map.of("keys", List.of(JwtTestTokens.jwk(rsa(), "other"), JwtTestTokens.jwk(expected, "wanted")));

        // when.
        PublicKey key = JwkPublicKeys.findByKeyId(jwks, "wanted");

        // then.
        assertThat(key).isEqualTo(expected);
    }

    @Test
    void shouldFailWhenKeyIdIsUnknown() throws Exception {
        // given.
        Map<String, Object> jwks = Map.of("keys", List.of(JwtTestTokens.jwk(rsa(), "rsa")));

        // when / then.
        assertThatThrownBy(() -> JwkPublicKeys.findByKeyId(jwks, "unknown")).isInstanceOf(JwtParsingException.class);
    }

    @Test
    void shouldRejectOctetKeyPair() {
        // given.
        Map<String, Object> jwks = Map.of(
                "keys",
                List.of(Map.of(
                        "kid",
                        "okp",
                        "kty",
                        "OKP",
                        "crv",
                        "Ed25519",
                        "x",
                        "11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo")));

        // when / then.
        assertThatThrownBy(() -> JwkPublicKeys.findByKeyId(jwks, "okp")).isInstanceOf(JwtParsingException.class);
    }

    @Test
    void shouldRejectEcPointThatIsNotOnTheCurve() throws Exception {
        // given.
        Map<String, Object> jwk = new HashMap<>(JwtTestTokens.jwk(ec("secp256r1"), "ec"));
        jwk.put("y", jwk.get("x"));

        // when / then.
        assertThatThrownBy(() -> JwkPublicKeys.findByKeyId(Map.of("keys", List.of(jwk)), "ec"))
                .isInstanceOf(JwtParsingException.class);
    }

    @Test
    void shouldRejectMalformedKeySets() {
        // when / then.
        assertThatThrownBy(() -> JwkPublicKeys.findByKeyId(Map.of(), "k")).isInstanceOf(JwtParsingException.class);
        assertThatThrownBy(() -> JwkPublicKeys.findByKeyId(
                        Map.of("keys", List.of(Map.of("kid", "k", "kty", "RSA", "e", "AQAB"))), "k"))
                .isInstanceOf(JwtParsingException.class);
        assertThatThrownBy(() -> JwkPublicKeys.findByKeyId(
                        Map.of("keys", List.of(Map.of("kid", "k", "kty", "oct", "k", "AQAB"))), "k"))
                .isInstanceOf(JwtParsingException.class);
    }

    private static PublicKey rsa() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair().getPublic();
    }

    private static PublicKey ec(String curve) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec(curve));
        return generator.generateKeyPair().getPublic();
    }
}
