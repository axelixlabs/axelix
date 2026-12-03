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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;

import org.jspecify.annotations.NullMarked;

import com.axelixlabs.axelix.common.auth.exception.JwtTokenGenerationException;

/**
 * Creates signed JWTs in the JWS Compact Serialization format (RFC 7515, Section 7.1).
 *
 * @author Artemiy Degtyarev
 */
@NullMarked
public final class JwtEncoder {

    private static final Base64.Encoder BASE64_URL_ENCODER =
            Base64.getUrlEncoder().withoutPadding();

    private final JwtSigningStrategy signingStrategy;

    private final JwtJsonCodec jsonCodec;

    private final String encodedHeader;

    public JwtEncoder(JwtSigningStrategy signingStrategy, JwtJsonCodec jsonCodec) {
        this.signingStrategy = signingStrategy;
        this.jsonCodec = jsonCodec;
        this.encodedHeader = BASE64_URL_ENCODER.encodeToString(
                jsonCodec.write(Collections.singletonMap("alg", signingStrategy.getAlgorithm())));
    }

    /**
     * @param claims the JWT claims, e.g. a JWT contract model or a {@link java.util.Map}
     * @return the signed JWT
     * @throws JwtTokenGenerationException if the claims cannot be serialized or signed
     */
    public String encode(Object claims) throws JwtTokenGenerationException {
        try {
            String signingInput = encodedHeader + '.' + BASE64_URL_ENCODER.encodeToString(jsonCodec.write(claims));
            byte[] signature = signingStrategy.sign(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + '.' + BASE64_URL_ENCODER.encodeToString(signature);
        } catch (Exception e) {
            throw new JwtTokenGenerationException("Failed to sign JWT token", e);
        }
    }
}
