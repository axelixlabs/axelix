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
package com.axelixlabs.axelix.common.testfixtures;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.ECKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PSSParameterSpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Builds and inspects JWTs in tests independently of the production JWT code and of any JWT library.
 *
 * <p>Supports HS256/384/512, RS256/384/512, PS256/384/512 and ES256/384/512 signatures.</p>
 */
public final class JwtTestTokens {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private JwtTestTokens() {}

    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return the header of the token
     */
    public static Map<String, Object> header(String token) {
        return readJson(Base64.getUrlDecoder().decode(token.split("\\.")[0]));
    }

    /**
     * @return the claims of the token, without verifying its signature
     */
    public static Claims claims(String token) {
        return new Claims(readJson(Base64.getUrlDecoder().decode(token.split("\\.")[1])));
    }

    /**
     * @return the claims of the token, after verifying its HMAC signature with the given key
     * @throws AssertionError if the signature does not match
     */
    public static Claims verifiedClaims(String token, String hmacKey) {
        String[] parts = token.split("\\.");
        String alg = (String) readJson(Base64.getUrlDecoder().decode(parts[0])).get("alg");
        byte[] expected = hmac(alg, hmacKey, parts[0] + '.' + parts[1]);
        if (!MessageDigest.isEqual(expected, Base64.getUrlDecoder().decode(parts[2]))) {
            throw new AssertionError("JWT signature does not match the key");
        }
        return claims(token);
    }

    /**
     * @return the public JWK (RFC 7517) of an RSA or EC key
     */
    public static Map<String, Object> jwk(PublicKey key, String keyId) {
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kid", keyId);
        if (key instanceof RSAPublicKey) {
            RSAPublicKey rsa = (RSAPublicKey) key;
            jwk.put("kty", "RSA");
            jwk.put("n", unsigned(rsa.getModulus(), 0));
            jwk.put("e", unsigned(rsa.getPublicExponent(), 0));
        } else {
            ECPublicKey ec = (ECPublicKey) key;
            int length = fieldLength(ec);
            jwk.put("kty", "EC");
            jwk.put("crv", "P-" + (length == 66 ? 521 : length * 8));
            jwk.put("x", unsigned(ec.getW().getAffineX(), length));
            jwk.put("y", unsigned(ec.getW().getAffineY(), length));
        }
        return jwk;
    }

    public static String base64Url(String value) {
        return ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    public static final class Builder {

        private final Map<String, Object> header = new LinkedHashMap<>();

        private final Map<String, Object> claims = new LinkedHashMap<>();

        private String headerJson;

        private String payload;

        public Builder subject(String subject) {
            return claim("sub", subject);
        }

        public Builder issuer(String issuer) {
            return claim("iss", issuer);
        }

        public Builder audience(String audience) {
            return claim("aud", audience);
        }

        public Builder issuedAt(Instant issuedAt) {
            return claim("iat", issuedAt.getEpochSecond());
        }

        public Builder issuedAt(Date issuedAt) {
            return issuedAt(issuedAt.toInstant());
        }

        public Builder expiration(Instant expiration) {
            return claim("exp", expiration.getEpochSecond());
        }

        public Builder expiration(Date expiration) {
            return expiration(expiration.toInstant());
        }

        public Builder notBefore(Instant notBefore) {
            return claim("nbf", notBefore.getEpochSecond());
        }

        public Builder claim(String name, Object value) {
            claims.put(name, value);
            return this;
        }

        public Builder keyId(String keyId) {
            return header("kid", keyId);
        }

        public Builder header(String name, Object value) {
            header.put(name, value);
            return this;
        }

        /**
         * Replaces the header with the given JSON, which is signed as is.
         */
        public Builder headerJson(String headerJson) {
            this.headerJson = headerJson;
            return this;
        }

        /**
         * Replaces the claims with the given payload, which is signed as is.
         */
        public Builder payload(String payload) {
            this.payload = payload;
            return this;
        }

        public String signWith(String hmacKey) {
            return signWith(hmacKey, "HS256");
        }

        public String signWith(String hmacKey, String alg) {
            String signingInput = signingInput(alg);
            return signingInput + '.' + ENCODER.encodeToString(hmac(alg, hmacKey, signingInput));
        }

        /**
         * Signs with RS256 for an RSA key and with ES256/384/512 for an EC key, depending on its curve.
         */
        public String signWith(PrivateKey key) {
            if (!(key instanceof ECKey)) {
                return signWith(key, "RS256");
            }
            int length = fieldLength((ECKey) key);
            return signWith(key, length == 32 ? "ES256" : length == 48 ? "ES384" : "ES512");
        }

        public String signWith(PrivateKey key, String alg) {
            String signingInput = signingInput(alg);
            return signingInput + '.' + ENCODER.encodeToString(sign(alg, key, signingInput));
        }

        /**
         * @return an unsecured JWT with {@code "alg":"none"} and an empty signature
         */
        public String unsecured() {
            return signingInput("none") + '.';
        }

        private String signingInput(String alg) {
            Map<String, Object> fullHeader = new LinkedHashMap<>();
            fullHeader.put("alg", alg);
            fullHeader.putAll(header);
            String encodedHeader =
                    headerJson != null ? base64Url(headerJson) : ENCODER.encodeToString(writeJson(fullHeader));
            String encodedPayload = payload != null ? base64Url(payload) : ENCODER.encodeToString(writeJson(claims));
            return encodedHeader + '.' + encodedPayload;
        }
    }

    /**
     * Claims of a JWT. NumericDate claims are exposed as {@link Instant}s.
     */
    public static final class Claims extends LinkedHashMap<String, Object> {

        private Claims(Map<String, Object> claims) {
            super(claims);
        }

        public String getSubject() {
            return (String) get("sub");
        }

        public Instant getIssuedAt() {
            return instant("iat");
        }

        public Instant getExpiration() {
            return instant("exp");
        }

        public <T> T get(String name, Class<T> type) {
            return type.cast(get(name));
        }

        private Instant instant(String name) {
            Object value = get(name);
            return value == null ? null : Instant.ofEpochSecond(((Number) value).longValue());
        }
    }

    private static byte[] hmac(String alg, String key, String signingInput) {
        String jcaName = "HmacSHA" + alg.substring(2);
        try {
            Mac mac = Mac.getInstance(jcaName);
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), jcaName));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] sign(String alg, PrivateKey key, String signingInput) {
        String bits = alg.substring(2);
        try {
            Signature signature;
            if (alg.startsWith("RS")) {
                signature = Signature.getInstance("SHA" + bits + "withRSA");
            } else if (alg.startsWith("PS")) {
                String digest = "SHA-" + bits;
                signature = Signature.getInstance("RSASSA-PSS");
                signature.setParameter(new PSSParameterSpec(
                        digest, "MGF1", new MGF1ParameterSpec(digest), Integer.parseInt(bits) / 8, 1));
            } else {
                signature = Signature.getInstance("SHA" + bits + "withECDSAinP1363Format");
            }
            signature.initSign(key);
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signature.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int fieldLength(ECKey key) {
        return (key.getParams().getCurve().getField().getFieldSize() + 7) / 8;
    }

    private static String unsigned(BigInteger value, int length) {
        byte[] bytes = value.toByteArray();
        if (bytes[0] == 0 && bytes.length > 1) {
            bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        if (bytes.length < length) {
            byte[] padded = new byte[length];
            System.arraycopy(bytes, 0, padded, length - bytes.length, bytes.length);
            bytes = padded;
        }
        return ENCODER.encodeToString(bytes);
    }

    private static byte[] writeJson(Map<String, Object> value) {
        try {
            return OBJECT_MAPPER.writeValueAsBytes(value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Map<String, Object> readJson(byte[] json) {
        try {
            return OBJECT_MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
