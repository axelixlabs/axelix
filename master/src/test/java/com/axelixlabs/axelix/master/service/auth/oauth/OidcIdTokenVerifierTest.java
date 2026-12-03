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

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Base64;
import java.util.stream.Stream;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.common.auth.exception.ExpiredJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;
import com.axelixlabs.axelix.common.testfixtures.JwtTestTokens;
import com.axelixlabs.axelix.master.service.auth.jwt.Jackson3JwtJsonCodec;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OidcIdTokenVerifier}.
 *
 *
 * @author Artemiy Degtyarev
 */
class OidcIdTokenVerifierTest {

    private static final String ISSUER = "https://idp.example.com";
    private static final String CLIENT_ID = "axelix";

    private static final KeyPair RSA_2048 = rsa(2048);
    private static final KeyPair RSA_1024 = rsa(1024);
    private static final KeyPair EC_P256 = ec("secp256r1");
    private static final KeyPair EC_P384 = ec("secp384r1");
    private static final KeyPair EC_P521 = ec("secp521r1");

    private static final long NOW = Instant.now().getEpochSecond();

    private static final String CLAIMS = claims("\"iss\":\"" + ISSUER + "\",\"aud\":\"" + CLIENT_ID + "\"");

    private final OidcIdTokenVerifier verifier = new OidcIdTokenVerifier(new Jackson3JwtJsonCodec());

    static Stream<Arguments> tokens() {
        return Stream.of(
                Arguments.of("RS256", sign("RS256", CLAIMS, RSA_2048), RSA_2048.getPublic(), Outcome.VALID),
                Arguments.of("RS384", sign("RS384", CLAIMS, RSA_2048), RSA_2048.getPublic(), Outcome.VALID),
                Arguments.of("RS512", sign("RS512", CLAIMS, RSA_2048), RSA_2048.getPublic(), Outcome.VALID),
                Arguments.of("PS256", sign("PS256", CLAIMS, RSA_2048), RSA_2048.getPublic(), Outcome.VALID),
                Arguments.of("PS384", sign("PS384", CLAIMS, RSA_2048), RSA_2048.getPublic(), Outcome.VALID),
                Arguments.of("PS512", sign("PS512", CLAIMS, RSA_2048), RSA_2048.getPublic(), Outcome.VALID),
                Arguments.of("ES256", sign("ES256", CLAIMS, EC_P256), EC_P256.getPublic(), Outcome.VALID),
                Arguments.of("ES384", sign("ES384", CLAIMS, EC_P384), EC_P384.getPublic(), Outcome.VALID),
                Arguments.of("ES512", sign("ES512", CLAIMS, EC_P521), EC_P521.getPublic(), Outcome.VALID),
                Arguments.of(
                        "audience array",
                        sign(
                                "RS256",
                                claims("\"iss\":\"" + ISSUER + "\",\"aud\":[\"other\",\"" + CLIENT_ID + "\"]"),
                                RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.VALID),
                Arguments.of(
                        "kid header",
                        sign("{\"alg\":\"RS256\",\"kid\":\"k1\"}", CLAIMS, RSA_2048, "RS256"),
                        RSA_2048.getPublic(),
                        Outcome.VALID),
                Arguments.of(
                        "expired",
                        sign(
                                "RS256",
                                "{\"iss\":\"" + ISSUER + "\",\"aud\":\"" + CLIENT_ID + "\",\"exp\":" + (NOW - 60) + "}",
                                RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.EXPIRED),
                Arguments.of(
                        "not yet valid",
                        sign(
                                "RS256",
                                claims("\"iss\":\"" + ISSUER + "\",\"aud\":\"" + CLIENT_ID + "\",\"nbf\":"
                                        + (NOW + 600)),
                                RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "wrong issuer",
                        sign("RS256", claims("\"iss\":\"https://evil\",\"aud\":\"" + CLIENT_ID + "\""), RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "missing issuer",
                        sign("RS256", claims("\"aud\":\"" + CLIENT_ID + "\""), RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "wrong audience",
                        sign("RS256", claims("\"iss\":\"" + ISSUER + "\",\"aud\":\"other\""), RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "missing audience",
                        sign("RS256", claims("\"iss\":\"" + ISSUER + "\""), RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "non-string audience",
                        sign("RS256", claims("\"iss\":\"" + ISSUER + "\",\"aud\":[1]"), RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "other RSA key",
                        sign("RS256", CLAIMS, RSA_2048),
                        rsa(2048).getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "RSA key shorter than 2048 bits",
                        sign("RS256", CLAIMS, RSA_1024),
                        RSA_1024.getPublic(),
                        Outcome.INVALID),
                Arguments.of("EC key for RS256", sign("RS256", CLAIMS, RSA_2048), EC_P256.getPublic(), Outcome.INVALID),
                Arguments.of(
                        "RSA key for ES256", sign("ES256", CLAIMS, EC_P256), RSA_2048.getPublic(), Outcome.INVALID),
                Arguments.of(
                        "ES256 with P-384 key",
                        sign("ES384", "{\"alg\":\"ES256\"}", CLAIMS, EC_P384),
                        EC_P384.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "ES256 zero signature",
                        zeroSignature(sign("ES256", CLAIMS, EC_P256), 64),
                        EC_P256.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "ES256 short signature",
                        zeroSignature(sign("ES256", CLAIMS, EC_P256), 63),
                        EC_P256.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "HS256 signed with public key",
                        hmacWithPublicKey(RSA_2048.getPublic()),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "alg none",
                        b64("{\"alg\":\"none\"}") + "." + b64(CLAIMS) + ".",
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "EdDSA alg",
                        sign("RS256", "{\"alg\":\"EdDSA\"}", CLAIMS, RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "tampered payload",
                        tamperPayload(sign("RS256", CLAIMS, RSA_2048)),
                        RSA_2048.getPublic(),
                        Outcome.INVALID),
                Arguments.of(
                        "critical header",
                        sign("RS256", "{\"alg\":\"RS256\",\"crit\":[\"x\"],\"x\":1}", CLAIMS, RSA_2048),
                        RSA_2048.getPublic(),
                        Outcome.INVALID));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tokens")
    void shouldVerifyToken(String description, String token, PublicKey key, Outcome expected) {
        // when.
        Outcome actual = ours(token, key);

        // then.
        assertThat(actual).isEqualTo(expected);
    }

    private Outcome ours(String token, PublicKey key) {
        try {
            verifier.verify(token, key, ISSUER, CLIENT_ID);
            return Outcome.VALID;
        } catch (ExpiredJwtTokenException e) {
            return Outcome.EXPIRED;
        } catch (InvalidJwtTokenException e) {
            return Outcome.INVALID;
        }
    }

    private static String claims(String members) {
        return "{" + members + ",\"sub\":\"user\",\"iat\":" + NOW + ",\"exp\":" + (NOW + 3600) + "}";
    }

    private static String sign(String alg, String claims, KeyPair keyPair) {
        return sign(alg, "{\"alg\":\"" + alg + "\"}", claims, keyPair);
    }

    private static String sign(String header, String claims, KeyPair keyPair, String alg) {
        return sign(alg, header, claims, keyPair);
    }

    /**
     * Signs arbitrary header and claims with the JCA algorithm that corresponds to {@code alg}.
     */
    private static String sign(String alg, String header, String claims, KeyPair keyPair) {
        return JwtTestTokens.builder().headerJson(header).payload(claims).signWith(keyPair.getPrivate(), alg);
    }

    private static String hmacWithPublicKey(PublicKey publicKey) {
        String signingInput = b64("{\"alg\":\"HS256\"}") + "." + b64(CLAIMS);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(publicKey.getEncoded(), "HmacSHA256"));
            byte[] signature = mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String zeroSignature(String token, int length) {
        return token.substring(0, token.lastIndexOf('.') + 1)
                + Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[length]);
    }

    private static String tamperPayload(String token) {
        String[] parts = token.split("\\.");
        return parts[0] + "." + b64(claims("\"iss\":\"" + ISSUER + "\",\"aud\":\"" + CLIENT_ID + "\",\"admin\":true"))
                + "." + parts[2];
    }

    private static String b64(String value) {
        return JwtTestTokens.base64Url(value);
    }

    private static KeyPair rsa(int bits) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(bits);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyPair ec(String curve) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec(curve));
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    enum Outcome {
        VALID,
        EXPIRED,
        INVALID
    }
}
