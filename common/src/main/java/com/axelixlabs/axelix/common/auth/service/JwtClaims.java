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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.auth.exception.ExpiredJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;

/**
 * Claims of a JWT whose signature has already been verified.
 *
 * <p>Registered claims are validated on construction: {@code iss}, {@code sub} and {@code jti} must be strings,
 * while {@code exp}, {@code nbf} and {@code iat} must be NumericDate values, i.e. seconds since the epoch
 * expressed as a JSON number or a numeric string.</p>
 *
 * @author Artemiy Degtyarev
 */
@NullMarked
public final class JwtClaims {

    public static final String ISSUER = "iss";
    public static final String SUBJECT = "sub";
    public static final String AUDIENCE = "aud";
    public static final String EXPIRATION = "exp";
    public static final String NOT_BEFORE = "nbf";
    public static final String ISSUED_AT = "iat";
    public static final String ID = "jti";

    private final Map<String, @Nullable Object> claims;

    /**
     * @param claims members of the JWT payload JSON object
     * @throws InvalidJwtTokenException if a registered claim has an unexpected type
     */
    public JwtClaims(Map<String, @Nullable Object> claims) throws InvalidJwtTokenException {
        this.claims = Collections.unmodifiableMap(new LinkedHashMap<>(claims));
        for (String name : new String[] {ISSUER, SUBJECT, ID}) {
            get(name, String.class);
        }
        for (String name : new String[] {EXPIRATION, NOT_BEFORE, ISSUED_AT}) {
            getNumericDate(name);
        }
    }

    public @Nullable String getIssuer() {
        return get(ISSUER, String.class);
    }

    public @Nullable String getSubject() {
        return get(SUBJECT, String.class);
    }

    public @Nullable Instant getExpiration() {
        return getNumericDate(EXPIRATION);
    }

    public @Nullable Instant getNotBefore() {
        return getNumericDate(NOT_BEFORE);
    }

    public @Nullable Instant getIssuedAt() {
        return getNumericDate(ISSUED_AT);
    }

    /**
     * @param name claim name
     * @param type expected type of the claim value
     * @return the claim value, or {@code null} if the claim is absent
     * @throws InvalidJwtTokenException if the claim value is not of the expected type
     */
    public <T> @Nullable T get(String name, Class<T> type) throws InvalidJwtTokenException {
        Object value = claims.get(name);
        if (value == null) {
            return null;
        }
        if (!type.isInstance(value)) {
            throw new InvalidJwtTokenException(String.format(
                    "JWT claim '%s' is expected to be of type %s, but is %s",
                    name, type.getSimpleName(), value.getClass().getSimpleName()));
        }
        return type.cast(value);
    }

    /**
     * Validates the {@code exp} and {@code nbf} claims against the current time without clock skew.
     *
     * @throws ExpiredJwtTokenException if the token has expired
     * @throws InvalidJwtTokenException if the token must not be accepted yet
     */
    public void verifyTimestamps() throws ExpiredJwtTokenException, InvalidJwtTokenException {
        Instant now = Instant.now();
        Instant expiration = getExpiration();
        if (expiration != null && now.isAfter(expiration)) {
            throw new ExpiredJwtTokenException("JWT expired at " + expiration + ". Current time: " + now);
        }
        Instant notBefore = getNotBefore();
        if (notBefore != null && now.isBefore(notBefore)) {
            throw new InvalidJwtTokenException(
                    "JWT must not be accepted before " + notBefore + ". Current time: " + now);
        }
    }

    /**
     * @return all claims as an unmodifiable map
     */
    public Map<String, @Nullable Object> asMap() {
        return claims;
    }

    private @Nullable Instant getNumericDate(String name) {
        Object value = claims.get(name);
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return Instant.ofEpochSecond(((Number) value).longValue());
        }
        if (value instanceof String) {
            try {
                return Instant.ofEpochSecond(Long.parseLong((String) value));
            } catch (NumberFormatException e) {
                throw new InvalidJwtTokenException(String.format("JWT claim '%s' is not a valid NumericDate", name), e);
            }
        }
        throw new InvalidJwtTokenException(String.format("JWT claim '%s' is not a valid NumericDate", name));
    }
}
