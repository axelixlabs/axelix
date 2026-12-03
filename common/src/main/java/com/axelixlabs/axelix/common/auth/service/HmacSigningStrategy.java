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

import com.axelixlabs.axelix.common.auth.core.JwtAlgorithm;

/**
 * {@link JwtSigningStrategy} implementation that signs JWT tokens using HMAC-SHA algorithms.
 *
 * @since 25.07.2025
 * @author Nikita Kirillov
 */
@NullMarked
public class HmacSigningStrategy implements JwtSigningStrategy {

    private final JwtAlgorithm algorithm;

    private final byte[] key;

    /**
     * @throws IllegalArgumentException if the key is shorter than the algorithm requires (RFC 7518, Section 3.2)
     */
    public HmacSigningStrategy(JwtAlgorithm algorithm, String signingKey) throws IllegalArgumentException {
        this.algorithm = algorithm;
        this.key = signingKey.getBytes(StandardCharsets.UTF_8);
        if (key.length < algorithm.getMinKeyLength()) {
            throw new IllegalArgumentException("The secret key is too weak for " + algorithm.getAlgorithmName()
                    + " algorithm. It must be at least " + algorithm.getMinKeyLength() + " bytes.");
        }
    }

    @Override
    public String getAlgorithm() {
        return algorithm.getAlgorithmName();
    }

    @Override
    public byte[] sign(byte[] signingInput) {
        return Hmac.compute(algorithm, key, signingInput);
    }
}
