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

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.security.spec.EllipticCurve;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.auth.exception.JwtParsingException;

/**
 * Builds {@link PublicKey}s from a JSON Web Key Set (RFC 7517).
 *
 * <p>Supported key types are RSA and EC on the P-256, P-384 and P-521 curves (RFC 7518, Section 6).</p>
 *
 * @author Artemiy Degtyarev
 */
@NullMarked
final class JwkPublicKeys {

    private static final Map<String, String> EC_CURVES =
            Map.of("P-256", "secp256r1", "P-384", "secp384r1", "P-521", "secp521r1");

    private JwkPublicKeys() {}

    /**
     * @param jwks the JWK Set JSON object
     * @param keyId the {@code kid} of the key to find
     * @return the public key of the first JWK with the given {@code kid}
     * @throws JwtParsingException if the JWK Set is malformed, contains no such key, or the key is not supported
     */
    static PublicKey findByKeyId(Map<String, Object> jwks, String keyId) throws JwtParsingException {
        if (!(jwks.get("keys") instanceof List<?> keys)) {
            throw new JwtParsingException("JWK Set must contain the 'keys' array");
        }
        for (Object key : keys) {
            if (key instanceof Map<?, ?> jwk && keyId.equals(jwk.get("kid"))) {
                return toPublicKey(jwk);
            }
        }
        throw new JwtParsingException("Public key not found for kid: " + keyId);
    }

    private static PublicKey toPublicKey(Map<?, ?> jwk) {
        Object keyType = jwk.get("kty");
        if ("RSA".equals(keyType)) {
            return rsa(jwk);
        }
        if ("EC".equals(keyType)) {
            return ec(jwk);
        }
        if ("OKP".equals(keyType)) {
            throw new JwtParsingException("EdDSA/OKP keys are not supported yet. Currently supported: RSA, EC.");
        }
        throw new JwtParsingException("Unsupported key type: " + keyType);
    }

    private static PublicKey rsa(Map<?, ?> jwk) {
        RSAPublicKeySpec spec = new RSAPublicKeySpec(integer(jwk, "n"), integer(jwk, "e"));
        try {
            return KeyFactory.getInstance("RSA").generatePublic(spec);
        } catch (GeneralSecurityException e) {
            throw new JwtParsingException("Failed to build RSA public key for kid: " + jwk.get("kid"), e);
        }
    }

    private static PublicKey ec(Map<?, ?> jwk) {
        String curveName = EC_CURVES.get(jwk.get("crv"));
        if (curveName == null) {
            throw new JwtParsingException("Unsupported EC curve: " + jwk.get("crv"));
        }
        try {
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec(curveName));
            ECParameterSpec curve = parameters.getParameterSpec(ECParameterSpec.class);
            ECPoint point = new ECPoint(integer(jwk, "x"), integer(jwk, "y"));
            if (!isOnCurve(point, curve.getCurve())) {
                throw new JwtParsingException("EC public key point is not on the " + jwk.get("crv") + " curve");
            }
            return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, curve));
        } catch (GeneralSecurityException e) {
            throw new JwtParsingException("Failed to build EC public key for kid: " + jwk.get("kid"), e);
        }
    }

    /**
     * Checks that y^2 = x^3 + ax + b (mod p), so that a crafted point cannot be used as the public key.
     */
    private static boolean isOnCurve(ECPoint point, EllipticCurve curve) {
        BigInteger p = ((ECFieldFp) curve.getField()).getP();
        BigInteger x = point.getAffineX();
        BigInteger y = point.getAffineY();
        if (x.signum() < 0 || x.compareTo(p) >= 0 || y.signum() < 0 || y.compareTo(p) >= 0) {
            return false;
        }
        BigInteger left = y.multiply(y).mod(p);
        BigInteger right =
                x.pow(3).add(curve.getA().multiply(x)).add(curve.getB()).mod(p);
        return left.equals(right);
    }

    private static BigInteger integer(Map<?, ?> jwk, String name) {
        @Nullable Object value = jwk.get(name);
        if (!(value instanceof String encoded) || encoded.isEmpty()) {
            throw new JwtParsingException("JWK parameter '" + name + "' is missing for kid: " + jwk.get("kid"));
        }
        try {
            return new BigInteger(1, Base64.getUrlDecoder().decode(encoded));
        } catch (IllegalArgumentException e) {
            throw new JwtParsingException("JWK parameter '" + name + "' is not valid Base64Url", e);
        }
    }
}
