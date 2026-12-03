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
package com.axelixlabs.axelix.master.service.auth;

import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.axelixlabs.axelix.common.auth.core.JwtAlgorithm;
import com.axelixlabs.axelix.common.auth.core.TechUser;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;
import com.axelixlabs.axelix.common.auth.service.tech.DefaultTechUserJwtDeserializer;
import com.axelixlabs.axelix.common.auth.service.tech.DefaultTechUserJwtSerializer;
import com.axelixlabs.axelix.common.testfixtures.JwtTestTokens;
import com.axelixlabs.axelix.master.domain.auth.Authority;
import com.axelixlabs.axelix.master.domain.auth.DefaultRole;
import com.axelixlabs.axelix.master.domain.auth.DefaultSecurityContext;
import com.axelixlabs.axelix.master.domain.auth.OssAuthority;
import com.axelixlabs.axelix.master.domain.auth.PasswordlessUser;
import com.axelixlabs.axelix.master.service.auth.jwt.DefaultUserJwtDecoderService;
import com.axelixlabs.axelix.master.service.auth.jwt.DefaultUserJwtEncoderService;
import com.axelixlabs.axelix.master.service.auth.jwt.Jackson3JwtJsonCodec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link StarterAuthenticationTokenProvider}.
 *
 * @author Mikhail Polivakha
 */
class StarterAuthenticationTokenProviderTest {

    private static final String SIGNING_KEY =
            "22573444698685aa77750b88ad6e99ef1f94a7a909bc7df63f7a80666208c201ab7a584e6e05e6c9d0aa94b723f843ff";
    private final ScopedValueSecurityContextExecutor securityContextExecutor = new ScopedValueSecurityContextExecutor();
    private final DefaultUserJwtEncoderService encoder = new DefaultUserJwtEncoderService(
            JwtAlgorithm.HMAC512, SIGNING_KEY, Duration.ofMinutes(5), new Jackson3JwtJsonCodec());
    private final StarterAuthenticationTokenProvider tokenProvider = new StarterAuthenticationTokenProvider(
            securityContextExecutor,
            encoder,
            new DefaultTechUserJwtSerializer(JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec()),
            new DefaultUserJwtDecoderService(
                    modernAuthoritiesService(), JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec()));

    @ParameterizedTest
    @ValueSource(strings = {"1.1.0", "1.1.1", "1.2.0", "1.2.1", "1.2.2"})
    void shouldPreserveCallerIdentityAndAuthoritiesForLegacyStarters(String version) {
        // given.
        PasswordlessUser caller = new PasswordlessUser(
                "user-id",
                "operator",
                Set.of(new DefaultRole(
                        "operator",
                        Set.of(() -> "caches:clear"),
                        Set.of(new DefaultRole(
                                "reader", Set.of(() -> "environment.values:read", () -> "custom:permission"))))));
        String callerToken = encoder.generateToken(caller);

        // when.
        String token = securityContextExecutor.callWithinSecurityContext(
                () -> tokenProvider.tokenFor(version), new DefaultSecurityContext(callerToken, caller));

        // then.
        PasswordlessUser decoded = new DefaultUserJwtDecoderService(
                        legacyAuthoritiesService(), JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec())
                .decodeTokenToUser(token);
        assertThat(decoded.getId()).isEqualTo(caller.getId());
        assertThat(decoded.getUsername()).isEqualTo(caller.getUsername());
        assertThat(decoded.getRoles()).singleElement().satisfies(role -> {
            assertThat(role.name()).isEqualTo("operator");
            assertThat(role.authorities()).containsExactly(OssAuthority.CACHES_CLEAR);
            assertThat(role.components()).singleElement().satisfies(component -> {
                assertThat(component.name()).isEqualTo("reader");
                assertThat(component.authorities()).containsExactly(OssAuthority.ENV_VALUES_READ);
            });
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.3.0"})
    void shouldUseMasterIdentityWithoutCallerContextForModernStarters(String version) {
        // when.
        String token = tokenProvider.tokenFor(version);

        // then.
        assertThat(new DefaultTechUserJwtDeserializer(JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec())
                        .deserialize(token))
                .isEqualTo(TechUser.MASTER);
        assertThat(JwtTestTokens.verifiedClaims(token, SIGNING_KEY)).containsOnlyKeys("sub", "iat", "exp");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.1.0", "1.2.0"})
    void shouldRequireCallerContextForLegacyStarters(String version) {
        // when / then.
        assertThatThrownBy(() -> tokenProvider.tokenFor(version)).isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"unknown", " ", "1.3"})
    void shouldRejectUnknownVersions(String version) {
        // when / then.
        assertThatThrownBy(() -> tokenProvider.tokenFor(version)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldUseDiscoveryTokenAcceptedByBothProtocolGenerations() {
        // when.
        String token = tokenProvider.discoveryToken();

        // then.
        PasswordlessUser legacyUser = new DefaultUserJwtDecoderService(
                        legacyAuthoritiesService(), JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec())
                .decodeTokenToUser(token);
        assertThat(legacyUser.getId()).isEqualTo(TechUser.MASTER.getId());
        assertThat(legacyUser.getUsername()).isEqualTo(TechUser.MASTER.getId());
        assertThat(legacyUser.getRoles()).isEmpty();
        JwtTestTokens.Claims claims = JwtTestTokens.verifiedClaims(token, SIGNING_KEY);
        assertThat(Duration.between(claims.getIssuedAt(), claims.getExpiration()))
                .isEqualTo(Duration.ofMinutes(5));
        assertThat(new DefaultTechUserJwtDeserializer(JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec())
                        .deserialize(token))
                .isEqualTo(TechUser.MASTER);
    }

    @ParameterizedTest
    @EnumSource(OssAuthority.class)
    void shouldTranslateEveryLegacyAuthority(OssAuthority authority) {
        // given.
        PasswordlessUser caller =
                new PasswordlessUser("id", "operator", Set.of(new DefaultRole("role", Set.of(authority::getCodename))));
        String callerToken = encoder.generateToken(caller);

        // when.
        String token = securityContextExecutor.callWithinSecurityContext(
                () -> tokenProvider.tokenFor("1.2.2"), new DefaultSecurityContext(callerToken, caller));

        // then.
        PasswordlessUser decoded = new DefaultUserJwtDecoderService(
                        legacyAuthoritiesService(), JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec())
                .decodeTokenToUser(token);
        assertThat(decoded.getRoles())
                .singleElement()
                .satisfies(role -> assertThat(role.authorities()).containsExactly(authority));
    }

    @Test
    void shouldPreserveCallerWithoutRoles() {
        // given.
        PasswordlessUser caller = new PasswordlessUser("id", "operator", Set.of());
        String callerToken = encoder.generateToken(caller);

        // when.
        String token = securityContextExecutor.callWithinSecurityContext(
                () -> tokenProvider.tokenFor("1.2.2"), new DefaultSecurityContext(callerToken, caller));

        // then.
        PasswordlessUser decoded = new DefaultUserJwtDecoderService(
                        legacyAuthoritiesService(), JwtAlgorithm.HMAC512, SIGNING_KEY, new Jackson3JwtJsonCodec())
                .decodeTokenToUser(token);
        assertThat(decoded.getId()).isEqualTo("id");
        assertThat(decoded.getRoles()).isEmpty();
    }

    @Test
    void shouldRejectInvalidCallerToken() {
        // when / then.
        assertThatThrownBy(() -> securityContextExecutor.callWithinSecurityContext(
                        () -> tokenProvider.tokenFor("1.2.2"),
                        new DefaultSecurityContext("invalid", new PasswordlessUser("id", "operator", Set.of()))))
                .isInstanceOf(InvalidJwtTokenException.class);
    }

    private AuthoritiesService modernAuthoritiesService() {
        AuthoritiesService service = mock(AuthoritiesService.class);
        Set<Authority> authorities = Arrays.stream(OssAuthority.values())
                .map(authority -> (Authority) authority::getCodename)
                .collect(Collectors.toSet());
        authorities.add(() -> "custom:permission");
        when(service.getAll()).thenReturn(authorities);
        return service;
    }

    private AuthoritiesService legacyAuthoritiesService() {
        AuthoritiesService service = mock(AuthoritiesService.class);
        when(service.getAll()).thenReturn(OssAuthority.asSet());
        return service;
    }
}
