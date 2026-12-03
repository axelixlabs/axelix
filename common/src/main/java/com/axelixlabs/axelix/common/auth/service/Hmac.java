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

import java.security.GeneralSecurityException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.jspecify.annotations.NullMarked;

import com.axelixlabs.axelix.common.auth.core.JwtAlgorithm;

/**
 * HMAC-SHA computation shared by {@link HmacSigningStrategy} and {@link HmacVerificationStrategy}.
 *
 * @author Artemiy Degtyarev
 */
@NullMarked
final class Hmac {

    private Hmac() {}

    static byte[] compute(JwtAlgorithm algorithm, byte[] key, byte[] data) {
        String jcaName = jcaName(algorithm);
        try {
            Mac mac = Mac.getInstance(jcaName);
            mac.init(new SecretKeySpec(key, jcaName));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to compute " + jcaName, e);
        }
    }

    private static String jcaName(JwtAlgorithm algorithm) {
        switch (algorithm) {
            case HMAC256:
                return "HmacSHA256";
            case HMAC384:
                return "HmacSHA384";
            case HMAC512:
                return "HmacSHA512";
            default:
                throw new IllegalArgumentException("Unsupported HMAC algorithm: " + algorithm);
        }
    }
}
