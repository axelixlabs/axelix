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
import java.security.MessageDigest;

import org.jspecify.annotations.NullMarked;

import com.axelixlabs.axelix.common.auth.core.JwtAlgorithm;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;

/**
 * {@link JwtVerificationStrategy} implementation that verifies HMAC-SHA signatures.
 *
 * <p>Any of HS256, HS384 and HS512 is accepted as long as the key is at least as long as the
 * algorithm's hash output (RFC 7518, Section 3.2).</p>
 *
 * @since 25.07.2025
 * @author Nikita Kirillov
 * @author Artemiy Degtyarev
 */
@NullMarked
public class HmacVerificationStrategy implements JwtVerificationStrategy {

    private final byte[] key;

    /**
     * @throws IllegalArgumentException if the key is too short for any HMAC-SHA algorithm
     */
    public HmacVerificationStrategy(String signingKey) throws IllegalArgumentException {
        this.key = signingKey.getBytes(StandardCharsets.UTF_8);
        int minKeyLength = JwtAlgorithm.HMAC256.getMinKeyLength();
        if (key.length < minKeyLength) {
            throw new IllegalArgumentException("The secret key is too weak for any HMAC-SHA algorithm. "
                    + "It must be at least " + minKeyLength + " bytes.");
        }
    }

    @Override
    public void verify(String algorithm, byte[] signingInput, byte[] signature) throws InvalidJwtTokenException {
        JwtAlgorithm hmacAlgorithm = resolve(algorithm);
        if (key.length < hmacAlgorithm.getMinKeyLength()) {
            throw new InvalidJwtTokenException("The signing key is too weak for the " + algorithm + " algorithm");
        }
        if (!MessageDigest.isEqual(Hmac.compute(hmacAlgorithm, key, signingInput), signature)) {
            throw new InvalidJwtTokenException("JWT signature does not match locally computed signature");
        }
    }

    private static JwtAlgorithm resolve(String algorithm) {
        for (JwtAlgorithm candidate : JwtAlgorithm.values()) {
            if (candidate.getAlgorithmName().equals(algorithm)) {
                return candidate;
            }
        }
        throw new InvalidJwtTokenException("Unsupported JWT signature algorithm '" + algorithm + "'");
    }
}
