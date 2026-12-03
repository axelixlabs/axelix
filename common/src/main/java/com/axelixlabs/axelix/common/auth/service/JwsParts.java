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

import java.util.Base64;
import java.util.Collection;
import java.util.Map;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.JwtParsingException;

/**
 * A JWT in the JWS Compact Serialization format (RFC 7515, Section 7.1) split into its parts.
 *
 * <p>Parsing does not verify the signature. The payload is only decoded from Base64Url,
 * it is parsed as JSON by {@link #readClaims(JwtJsonCodec)} once the signature has been verified.</p>
 *
 * @author Artemiy Degtyarev
 */
@NullMarked
public final class JwsParts {

    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();

    private final Map<String, @Nullable Object> header;

    private final String signingInput;

    private final byte[] payload;

    private final byte[] signature;

    private JwsParts(Map<String, @Nullable Object> header, String signingInput, byte[] payload, byte[] signature) {
        this.header = header;
        this.signingInput = signingInput;
        this.payload = payload;
        this.signature = signature;
    }

    /**
     * @throws JwtParsingException if the token is blank
     * @throws InvalidJwtTokenException if the token is malformed or its header contains parameters
     *         that change how the token must be processed and are not supported
     */
    public static JwsParts parse(@Nullable String token, JwtJsonCodec jsonCodec)
            throws JwtParsingException, InvalidJwtTokenException {
        if (token == null || token.isBlank()) {
            throw new JwtParsingException("JWT token cannot be null or blank");
        }
        for (int i = 0; i < token.length(); i++) {
            if (Character.isWhitespace(token.charAt(i))) {
                throw new InvalidJwtTokenException("JWT token may not contain whitespace");
            }
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw new InvalidJwtTokenException("JWT token must consist of exactly 3 parts, got " + parts.length);
        }
        if (parts[0].isEmpty() || parts[2].isEmpty()) {
            throw new InvalidJwtTokenException("JWT token must have a protected header and a signature");
        }

        Map<String, @Nullable Object> header = readJson(jsonCodec, decode(parts[0], "header"), "header");
        verifyHeaderParameters(header);
        return new JwsParts(
                header, parts[0] + '.' + parts[1], decode(parts[1], "payload"), decode(parts[2], "signature"));
    }

    /**
     * @return the {@code alg} header parameter
     */
    public @Nullable Object getAlgorithm() {
        return header.get("alg");
    }

    /**
     * @return the JWS Signing Input, i.e. the encoded header and payload joined with a dot
     */
    public String getSigningInput() {
        return signingInput;
    }

    public byte[] getSignature() {
        return signature.clone();
    }

    /**
     * Parses the payload as a JWT claims set. Must only be called once the signature has been verified.
     *
     * @throws InvalidJwtTokenException if the payload is not a valid JWT claims set
     */
    public JwtClaims readClaims(JwtJsonCodec jsonCodec) throws InvalidJwtTokenException {
        return new JwtClaims(readJson(jsonCodec, payload, "payload"));
    }

    private static byte[] decode(String part, String name) {
        try {
            return BASE64_URL_DECODER.decode(part);
        } catch (IllegalArgumentException e) {
            throw new InvalidJwtTokenException("Invalid Base64Url JWT " + name, e);
        }
    }

    private static Map<String, @Nullable Object> readJson(JwtJsonCodec jsonCodec, byte[] json, String name) {
        try {
            return jsonCodec.read(json);
        } catch (IllegalArgumentException e) {
            throw new InvalidJwtTokenException("JWT " + name + " is not a JSON object", e);
        }
    }

    /**
     * Rejects the header parameters that change how the token must be processed and are not supported:
     * critical extensions (RFC 7515, Section 4.1.11), compressed payload (RFC 7516, Section 4.1.3) and
     * an explicit content type, which means the payload is not a JSON claims set (RFC 7519, Section 5.2).
     */
    private static void verifyHeaderParameters(Map<String, @Nullable Object> header) {
        Object crit = header.get("crit");
        if (crit != null && !(crit instanceof Collection && ((Collection<?>) crit).isEmpty())) {
            throw new InvalidJwtTokenException("Unsupported critical JWT header parameters: " + crit);
        }
        if (header.containsKey("zip")) {
            throw new InvalidJwtTokenException("Compressed JWT payloads are not supported");
        }
        if (header.containsKey("cty")) {
            throw new InvalidJwtTokenException("JWT payload is expected to be a JSON claims set");
        }
    }
}
