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

import org.jspecify.annotations.NullMarked;

import com.axelixlabs.axelix.common.auth.exception.ExpiredJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.JwtParsingException;

/**
 * Verifies and parses JWTs in the JWS Compact Serialization format (RFC 7515, Section 7.1).
 *
 * <p>The {@code exp} and {@code nbf} claims are validated without clock skew.</p>
 *
 * @author Artemiy Degtyarev
 */
@NullMarked
public final class JwtDecoder {

    private final JwtVerificationStrategy verificationStrategy;

    private final JwtJsonCodec jsonCodec;

    public JwtDecoder(JwtVerificationStrategy verificationStrategy, JwtJsonCodec jsonCodec) {
        this.verificationStrategy = verificationStrategy;
        this.jsonCodec = jsonCodec;
    }

    /**
     * @param token the JWT to verify and parse
     * @return verified JWT claims
     * @throws ExpiredJwtTokenException if the token has expired
     * @throws InvalidJwtTokenException if the token is malformed, its signature is invalid,
     *         it is not yet valid, or the key is not suitable for the token's algorithm
     * @throws JwtParsingException if the token is blank
     */
    public JwtClaims decode(String token)
            throws ExpiredJwtTokenException, InvalidJwtTokenException, JwtParsingException {
        JwsParts jws = JwsParts.parse(token, jsonCodec);
        if (!(jws.getAlgorithm() instanceof String)) {
            throw new InvalidJwtTokenException("Unsupported JWT signature algorithm '" + jws.getAlgorithm() + "'");
        }
        verificationStrategy.verify(
                (String) jws.getAlgorithm(),
                jws.getSigningInput().getBytes(StandardCharsets.US_ASCII),
                jws.getSignature());

        JwtClaims claims = jws.readClaims(jsonCodec);
        claims.verifyTimestamps();
        return claims;
    }
}
