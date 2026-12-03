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
package com.axelixlabs.axelix.master.utils;

import java.time.Duration;
import java.util.Set;

import org.springframework.boot.web.server.servlet.context.ServletWebServerInitializedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.axelixlabs.axelix.common.auth.core.AuthenticationSchemes;
import com.axelixlabs.axelix.common.auth.core.TechUser;
import com.axelixlabs.axelix.common.auth.service.tech.TechUserJwtSerializer;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.CookieProperties;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.JwtProperties;
import com.axelixlabs.axelix.master.domain.auth.DefaultRole;
import com.axelixlabs.axelix.master.domain.auth.Role;
import com.axelixlabs.axelix.master.domain.auth.User;
import com.axelixlabs.axelix.master.service.auth.jwt.DefaultUserJwtEncoderService;
import com.axelixlabs.axelix.master.service.auth.jwt.UserJwtEncoderService;
import com.axelixlabs.axelix.master.testfixtures.TestAuthorities;
import com.axelixlabs.axelix.master.testfixtures.TestRoles;
import com.axelixlabs.axelix.master.testfixtures.UserUtils;

/**
 * Configuration for the tests that cover the HTTP API side.
 *
 * @author Mikhail Polivakha
 * @author Sergey Cherkasov
 * @author Nikita Kirillov
 */
@Component
public class RestTestClientBuilder {

    private static final String HOST = "http://localhost:";

    // We cannot use @LocalServerPort here since at the time of this
    // bean initialization, the webserver is not yet started, so, we
    // kind of have to lean towards a listener here.
    private int testTomcatServerPort;

    private final UserJwtEncoderService defaultUserJwtEncoderService;
    private final UserJwtEncoderService expiredUserJwtEncoderService;
    private final TechUserJwtSerializer techUserJwtSerializer;

    @EventListener
    public void handleServletWebServerInitializedEvent(ServletWebServerInitializedEvent event) {
        this.testTomcatServerPort = event.getWebServer().getPort();
    }

    public RestTestClientBuilder(
            JwtProperties jwtProperties,
            UserJwtEncoderService defaultUserJwtEncoderService,
            TechUserJwtSerializer techUserJwtSerializer) {
        this.techUserJwtSerializer = techUserJwtSerializer;
        this.defaultUserJwtEncoderService = defaultUserJwtEncoderService;
        this.expiredUserJwtEncoderService =
                new DefaultUserJwtEncoderService(jwtProperties.algorithm(), jwtProperties.signingKey(), Duration.ZERO);
    }

    public IdentityAwareRestTestClient asViewer() {
        return withRole(TestRoles.VIEWER);
    }

    public IdentityAwareRestTestClient asEditor() {
        return withRole(TestRoles.EDITOR);
    }

    public IdentityAwareRestTestClient asUsersFeedViewer() {
        return withRole(new DefaultRole("USERS_FEED_VIEWER", Set.of(TestAuthorities.USERS_VIEW)));
    }

    public IdentityAwareRestTestClient asUsersFeedEditor() {
        return withRole(new DefaultRole("USERS_FEED_EDITOR", Set.of(TestAuthorities.USERS_MANAGEMENT)));
    }

    public IdentityAwareRestTestClient withRole(Role role) {
        User user = UserUtils.fromRoles(role);

        String token = defaultUserJwtEncoderService.generateToken(user);

        return buildWithToken(user, token);
    }

    public RestTestClient withTechUserTokenInAuthorizationHeader(TechUser techUser) {
        return buildWithTokenInAuthorizationHeader(techUserJwtSerializer.serialize(techUser));
    }

    // START: Bad token auth scenarios
    public RestTestClient withExpiredToken() {
        User user = UserUtils.fromRoles();

        String expiredToken = expiredUserJwtEncoderService.generateToken(user);

        return buildWithToken(user, expiredToken);
    }

    public RestTestClient withMalformedToken() {
        String malformedToken = "malformed token";

        return buildWithToken(malformedToken);
    }

    public RestTestClient withExpiredTokenInAuthHeader() {
        String expiredToken = generateExpiredToken();

        return buildWithTokenInAuthorizationHeader(expiredToken);
    }

    public RestTestClient withMalformedTokenInAuthHeader() {
        String malformedToken = "malformed token";

        return buildWithTokenInAuthorizationHeader(malformedToken);
    }

    public RestTestClient withoutToken() {
        return baseClientBuilder().build();
    }
    // END: Bad token auth scenarios

    private IdentityAwareRestTestClient buildWithToken(User user, String token) {
        return new IdentityAwareRestTestClient(user, buildWithToken(token));
    }

    private RestTestClient buildWithToken(String token) {
        return baseClientBuilder()
                .defaultHeader(HttpHeaders.COOKIE, "%s=%s".formatted(CookieProperties.AUTH_COOKIE_NAME, token))
                .build();
    }

    private RestTestClient buildWithTokenInAuthorizationHeader(String token) {
        return baseClientBuilder()
                .defaultHeader(HttpHeaders.AUTHORIZATION, AuthenticationSchemes.BEARER.prefix() + token)
                .build();
    }

    private RestTestClient.Builder<?> baseClientBuilder() {
        return RestTestClient.bindToServer().baseUrl(HOST + testTomcatServerPort);
    }

    private String generateExpiredToken() {
        return expiredUserJwtEncoderService.generateToken(UserUtils.fromRoles());
    }
}
