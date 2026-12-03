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

/**
 * Strategy interface for computing JWS signatures (RFC 7515) with a specific algorithm and key.
 *
 * <p>Implementations are only responsible for the cryptography, the token itself
 * is assembled by {@link JwtEncoder}.</p>
 *
 * @since 25.07.2025
 * @author Nikita Kirillov
 */
public interface JwtSigningStrategy {

    /**
     * @return the JWS {@code alg} header parameter value, e.g. {@code HS256}
     */
    String getAlgorithm();

    /**
     * @param signingInput the JWS Signing Input, i.e. the ASCII representation of the encoded header
     *                     and payload joined with a dot
     * @return the signature
     */
    byte[] sign(byte[] signingInput);
}
