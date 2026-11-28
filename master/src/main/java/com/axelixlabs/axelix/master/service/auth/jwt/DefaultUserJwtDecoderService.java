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
package com.axelixlabs.axelix.master.service.auth.jwt;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.util.Assert;

import com.axelixlabs.axelix.common.auth.core.JwtAlgorithm;
import com.axelixlabs.axelix.common.auth.exception.ExpiredJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.InvalidJwtTokenException;
import com.axelixlabs.axelix.common.auth.exception.JwtParsingException;
import com.axelixlabs.axelix.common.auth.service.JwtClaims;
import com.axelixlabs.axelix.common.auth.service.JwtDecoder;
import com.axelixlabs.axelix.common.auth.service.JwtJsonCodec;
import com.axelixlabs.axelix.common.auth.service.JwtVerificationStrategyFactory;
import com.axelixlabs.axelix.master.domain.auth.Authority;
import com.axelixlabs.axelix.master.domain.auth.DefaultRole;
import com.axelixlabs.axelix.master.domain.auth.PasswordlessUser;
import com.axelixlabs.axelix.master.domain.auth.Role;
import com.axelixlabs.axelix.master.domain.auth.TokenClaim;
import com.axelixlabs.axelix.master.service.auth.AuthoritiesService;

/**
 * Default implementation of {@link UserJwtDecoderService}.
 *
 * @since 22.07.2025
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 */
public class DefaultUserJwtDecoderService implements UserJwtDecoderService {

    private final JwtDecoder jwtDecoder;
    private final AuthoritiesService authoritiesService;

    public DefaultUserJwtDecoderService(
            AuthoritiesService authoritiesService, JwtAlgorithm algorithm, String signingKey, JwtJsonCodec jsonCodec) {
        Assert.notNull(algorithm, "The jwt signing algorithm is not specified, although it is required");
        Assert.notNull(signingKey, "The jwt signing key is not specified, although it is required");

        this.authoritiesService = authoritiesService;
        this.jwtDecoder = new JwtDecoder(
                JwtVerificationStrategyFactory.createVerificationStrategy(algorithm, signingKey), jsonCodec);
    }

    @Override
    public PasswordlessUser decodeTokenToUser(String token)
            throws ExpiredJwtTokenException, InvalidJwtTokenException, JwtParsingException {

        try {
            JwtClaims claims = jwtDecoder.decode(token);
            return new PasswordlessUser(extractUserId(claims), extractUsername(claims), extractRoles(claims));
        } catch (JwtParsingException e) {
            throw new JwtParsingException(e);
        } catch (ExpiredJwtTokenException | InvalidJwtTokenException e) {
            throw e;
        } catch (Exception e) {
            throw new JwtParsingException("Unexpected error while decoding JWT token", e);
        }
    }

    private String extractUserId(JwtClaims claims) {
        return Optional.ofNullable(claims.get(TokenClaim.USER_ID.getEncoding(), String.class))
                .orElseThrow(() -> new JwtParsingException(String.format(
                        "'%s' claim is required in the incoming JWT token", TokenClaim.USER_ID.getEncoding())));
    }

    private String extractUsername(JwtClaims claims) {
        return Optional.ofNullable(claims.getSubject())
                .orElseThrow(() -> new JwtParsingException("'sub' claim is required in the incoming JWT token"));
    }

    private Set<Role> extractRoles(JwtClaims claims) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rolesClaim = claims.get(TokenClaim.ROLES.getEncoding(), List.class);

        Map<String, Authority> catalog =
                authoritiesService.getAll().stream().collect(Collectors.toMap(Authority::getName, Function.identity()));

        return Optional.ofNullable(rolesClaim).orElse(List.of()).stream()
                .map(role -> mapToRole(role, catalog))
                .collect(Collectors.toSet());
    }

    private Role mapToRole(Map<String, Object> roleMap, Map<String, Authority> catalog) {
        String roleName = (String) roleMap.get(TokenClaim.ROLE_NAME.getEncoding());

        if (roleName == null) {
            throw new JwtParsingException("Role name is null in JWT token");
        }

        @SuppressWarnings("unchecked")
        List<String> authoritiesList =
                (List<String>) roleMap.getOrDefault(TokenClaim.AUTHORITIES.getEncoding(), List.of());

        Set<Authority> authorities = authoritiesList.stream()
                .map(catalog::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> components =
                (List<Map<String, Object>>) roleMap.getOrDefault("components", List.of());

        Set<Role> componentRoles =
                components.stream().map(role -> mapToRole(role, catalog)).collect(Collectors.toSet());

        return new DefaultRole(roleName, authorities, componentRoles);
    }
}
