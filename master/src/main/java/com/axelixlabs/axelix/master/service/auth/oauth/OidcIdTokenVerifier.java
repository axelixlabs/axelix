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
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PSSParameterSpec;
import java.util.Arrays;
import java.util.Collection;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.auth.exception.ExpiredJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.JwtParsingException;
import com.axelixlabs.axelix.common.auth.service.JwsParts;
import com.axelixlabs.axelix.common.auth.service.JwtClaims;
import com.axelixlabs.axelix.common.auth.service.JwtJsonCodec;

/**
 * Verifies the signature and the standard claims of an OIDC ID token signed with an asymmetric key.
 *
 * <p>Supported algorithms are RS256/384/512, PS256/384/512 and ES256/384/512 (RFC 7518, Section 3).
 * RSA keys must be at least 2048 bits long, EC keys must be on the curve the algorithm requires.
 * The {@code exp} and {@code nbf} claims are validated without clock skew, {@code iss} must equal the
 * expected issuer and {@code aud} must contain the expected audience.</p>
 *
 * @author Artemiy Degtyarev
 */
@NullMarked
final class OidcIdTokenVerifier {

    private static final int MIN_RSA_KEY_BIT_LENGTH = 2048;

    private final JwtJsonCodec jsonCodec;

    OidcIdTokenVerifier(JwtJsonCodec jsonCodec) {
        this.jsonCodec = jsonCodec;
    }

    /**
     * @throws ExpiredJwtTokenException if the token has expired
     * @throws InvalidJwtTokenException if the token is malformed, its signature is invalid, the key is not
     *         suitable for the token's algorithm, the token is not yet valid, or {@code iss}/{@code aud} do not match
     * @throws JwtParsingException if the token is blank
     */
    JwtClaims verify(String idToken, PublicKey key, String issuer, String audience)
            throws ExpiredJwtTokenException, InvalidJwtTokenException, JwtParsingException {
        JwsParts jws = JwsParts.parse(idToken, jsonCodec);
        Algorithm algorithm = Algorithm.resolve(jws.getAlgorithm());
        algorithm.verify(key, jws.getSigningInput().getBytes(StandardCharsets.US_ASCII), jws.getSignature());

        JwtClaims claims = jws.readClaims(jsonCodec);
        claims.verifyTimestamps();
        verifyIssuer(claims, issuer);
        verifyAudience(claims, audience);
        return claims;
    }

    private static void verifyIssuer(JwtClaims claims, String issuer) {
        String actual = claims.getIssuer();
        if (actual == null || actual.isEmpty()) {
            throw new InvalidJwtTokenException("Missing 'iss' claim. Expected value: " + issuer);
        }
        if (!actual.equals(issuer)) {
            throw new InvalidJwtTokenException("Expected 'iss' claim to be: " + issuer + ", but was: " + actual);
        }
    }

    private static void verifyAudience(JwtClaims claims, String audience) {
        Object actual = claims.asMap().get(JwtClaims.AUDIENCE);
        if (actual instanceof String value) {
            if (value.isEmpty()) {
                throw new InvalidJwtTokenException("Missing 'aud' claim. Expected value: " + audience);
            }
            if (!value.equals(audience)) {
                throw new InvalidJwtTokenException("Expected 'aud' claim to contain: " + audience);
            }
            return;
        }
        if (actual instanceof Collection<?> values) {
            if (!values.stream().allMatch(String.class::isInstance)) {
                throw new InvalidJwtTokenException("JWT claim 'aud' must contain strings only");
            }
            if (values.stream().allMatch(value -> ((String) value).isEmpty())) {
                throw new InvalidJwtTokenException("Missing 'aud' claim. Expected value: " + audience);
            }
            if (!values.contains(audience)) {
                throw new InvalidJwtTokenException("Expected 'aud' claim to contain: " + audience);
            }
            return;
        }
        if (actual == null) {
            throw new InvalidJwtTokenException("Missing 'aud' claim. Expected value: " + audience);
        }
        throw new InvalidJwtTokenException("JWT claim 'aud' must be a string or an array of strings");
    }

    private enum Algorithm {
        RS256("SHA256withRSA", null, 0),
        RS384("SHA384withRSA", null, 0),
        RS512("SHA512withRSA", null, 0),
        PS256("RSASSA-PSS", pss("SHA-256", 32), 0),
        PS384("RSASSA-PSS", pss("SHA-384", 48), 0),
        PS512("RSASSA-PSS", pss("SHA-512", 64), 0),
        ES256("SHA256withECDSAinP1363Format", null, 256),
        ES384("SHA384withECDSAinP1363Format", null, 384),
        ES512("SHA512withECDSAinP1363Format", null, 521);

        private final String jcaName;

        private final @Nullable PSSParameterSpec pssParameters;

        /**
         * The EC curve order bit length, or 0 for RSA algorithms.
         */
        private final int ecOrderBitLength;

        Algorithm(String jcaName, @Nullable PSSParameterSpec pssParameters, int ecOrderBitLength) {
            this.jcaName = jcaName;
            this.pssParameters = pssParameters;
            this.ecOrderBitLength = ecOrderBitLength;
        }

        static Algorithm resolve(@Nullable Object alg) {
            return Arrays.stream(values())
                    .filter(algorithm -> algorithm.name().equals(alg))
                    .findFirst()
                    .orElseThrow(
                            () -> new InvalidJwtTokenException("Unsupported JWT signature algorithm '" + alg + "'"));
        }

        void verify(PublicKey key, byte[] signingInput, byte[] signature) {
            if (ecOrderBitLength == 0) {
                verifyRsaKey(key);
            } else {
                verifyEcKeyAndSignature(key, signature);
            }
            boolean valid;
            try {
                Signature verifier = Signature.getInstance(jcaName);
                if (pssParameters != null) {
                    verifier.setParameter(pssParameters);
                }
                verifier.initVerify(key);
                verifier.update(signingInput);
                valid = verifier.verify(signature);
            } catch (GeneralSecurityException e) {
                throw new InvalidJwtTokenException("Unable to verify " + name() + " JWT signature", e);
            }
            if (!valid) {
                throw new InvalidJwtTokenException("JWT signature does not match locally computed signature");
            }
        }

        private void verifyRsaKey(PublicKey key) {
            if (!(key instanceof RSAPublicKey rsaKey)) {
                throw new InvalidJwtTokenException(name() + " JWT signature requires an RSA public key");
            }
            if (rsaKey.getModulus().bitLength() < MIN_RSA_KEY_BIT_LENGTH) {
                throw new InvalidJwtTokenException(
                        "RSA keys must be at least " + MIN_RSA_KEY_BIT_LENGTH + " bits long for " + name());
            }
        }

        /**
         * Besides the key, checks the R || S signature format of RFC 7518, Section 3.4, and that both R and S
         * are within [1, n - 1], which guards against CVE-2022-21449 on unpatched JVMs.
         */
        private void verifyEcKeyAndSignature(PublicKey key, byte[] signature) {
            if (!(key instanceof ECPublicKey ecKey)) {
                throw new InvalidJwtTokenException(name() + " JWT signature requires an EC public key");
            }
            BigInteger order = ecKey.getParams().getOrder();
            if (order.bitLength() != ecOrderBitLength) {
                throw new InvalidJwtTokenException(name() + " JWT signature requires an EC key on the curve with "
                        + ecOrderBitLength + "-bit order, but the key has " + order.bitLength() + "-bit order");
            }
            int fieldLength = (ecOrderBitLength + 7) / 8;
            if (signature.length != fieldLength * 2) {
                throw new InvalidJwtTokenException(name() + " JWT signature must be exactly " + fieldLength * 2
                        + " bytes, but was " + signature.length);
            }
            BigInteger r = new BigInteger(1, Arrays.copyOfRange(signature, 0, fieldLength));
            BigInteger s = new BigInteger(1, Arrays.copyOfRange(signature, fieldLength, signature.length));
            if (!isWithinOrder(r, order) || !isWithinOrder(s, order)) {
                throw new InvalidJwtTokenException("JWT signature does not match locally computed signature");
            }
        }

        private static boolean isWithinOrder(BigInteger value, BigInteger order) {
            return value.signum() > 0 && value.compareTo(order) < 0;
        }

        private static PSSParameterSpec pss(String digest, int saltLength) {
            return new PSSParameterSpec(digest, "MGF1", new MGF1ParameterSpec(digest), saltLength, 1);
        }
    }
}
