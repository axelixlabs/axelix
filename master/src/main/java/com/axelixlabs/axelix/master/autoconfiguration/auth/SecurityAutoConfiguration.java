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
package com.axelixlabs.axelix.master.autoconfiguration.auth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;

import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestClient;

import com.axelixlabs.axelix.common.auth.core.JwtDefaults;
import com.axelixlabs.axelix.common.auth.service.JwtJsonCodec;
import com.axelixlabs.axelix.common.auth.service.tech.DefaultTechUserJwtDeserializer;
import com.axelixlabs.axelix.common.auth.service.tech.DefaultTechUserJwtSerializer;
import com.axelixlabs.axelix.common.auth.service.tech.TechUserJwtDeserializer;
import com.axelixlabs.axelix.common.auth.service.tech.TechUserJwtSerializer;
import com.axelixlabs.axelix.common.utils.Lazy;
import com.axelixlabs.axelix.master.api.external.response.settings.AuthenticationOption;
import com.axelixlabs.axelix.master.api.external.response.settings.LocalAuthenticationOption;
import com.axelixlabs.axelix.master.api.external.response.settings.OidcAuthenticationOption;
import com.axelixlabs.axelix.master.api.external.response.settings.SuperAdminAuthenticationOption;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.CookieProperties;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.JwtProperties;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.OAuth2Properties;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.SuperAdminConfigurationProperties;
import com.axelixlabs.axelix.master.autoconfiguration.mcp.ConditionalOnMcpServerEnabled;
import com.axelixlabs.axelix.master.domain.auth.SecurityContextExecutor;
import com.axelixlabs.axelix.master.filter.auth.ExternalApiCookieAuthorizationFilter;
import com.axelixlabs.axelix.master.filter.auth.ExternalAuthenticationApiFilter;
import com.axelixlabs.axelix.master.filter.auth.requestcontext.MasterRequestContextInitFilter;
import com.axelixlabs.axelix.master.mcp.auth.McpEndpointResolver;
import com.axelixlabs.axelix.master.mcp.auth.handler.BasicMcpAuthenticationHandler;
import com.axelixlabs.axelix.master.mcp.auth.handler.BearerMcpAuthenticationHandler;
import com.axelixlabs.axelix.master.mcp.auth.handler.McpAuthenticationHandler;
import com.axelixlabs.axelix.master.repository.AuthorityRepository;
import com.axelixlabs.axelix.master.service.auth.AuthoritiesService;
import com.axelixlabs.axelix.master.service.auth.Authorizer;
import com.axelixlabs.axelix.master.service.auth.CookieService;
import com.axelixlabs.axelix.master.service.auth.DefaultAuthoritiesService;
import com.axelixlabs.axelix.master.service.auth.DefaultAuthorizer;
import com.axelixlabs.axelix.master.service.auth.DefaultCookieService;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoint;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpointResolver;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.auth.StarterAuthenticationTokenProvider;
import com.axelixlabs.axelix.master.service.auth.SuperAdminPasswordEncoder;
import com.axelixlabs.axelix.master.service.auth.basic.CompositeUserAuthenticator;
import com.axelixlabs.axelix.master.service.auth.basic.DatabaseUserAuthenticator;
import com.axelixlabs.axelix.master.service.auth.basic.SuperAdminUserAuthenticator;
import com.axelixlabs.axelix.master.service.auth.basic.UserAuthenticator;
import com.axelixlabs.axelix.master.service.auth.intercept.web.OnWebSuccessfulResult;
import com.axelixlabs.axelix.master.service.auth.jwt.DefaultUserJwtDecoderService;
import com.axelixlabs.axelix.master.service.auth.jwt.DefaultUserJwtEncoderService;
import com.axelixlabs.axelix.master.service.auth.jwt.Jackson3JwtJsonCodec;
import com.axelixlabs.axelix.master.service.auth.jwt.UserJwtDecoderService;
import com.axelixlabs.axelix.master.service.auth.jwt.UserJwtEncoderService;
import com.axelixlabs.axelix.master.service.auth.oauth.DefaultOidcClient;
import com.axelixlabs.axelix.master.service.auth.oauth.JmesPathJsonInspector;
import com.axelixlabs.axelix.master.service.auth.oauth.OidcAuthorizeEndpointAdditionalParametersProvider;
import com.axelixlabs.axelix.master.service.auth.oauth.OidcClient;
import com.axelixlabs.axelix.master.service.auth.oauth.OidcMetadataProvider;
import com.axelixlabs.axelix.master.service.auth.oauth.UserInfoJsonAccessor;
import com.axelixlabs.axelix.master.service.state.auth.RoleService;
import com.axelixlabs.axelix.master.service.state.auth.UserService;

/**
 * Autoconfiguration for security.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 * @author Sergey Cherkasov
 * @author Ilya Naumov
 */
@AutoConfiguration
public class SecurityAutoConfiguration {

    public static final String OAUTH_LOGIN_PROPERTIES_PREFIX = "axelix.master.auth.options.oauth2";
    public static final String SUPER_ADMIN_LOGIN_PROPERTIES_PREFIX = "axelix.master.auth.options.super-admin";
    public static final String LOCAL_LOGIN_PROPERTIES_PREFIX = "axelix.master.auth.options.local";

    @Bean
    public MasterWebEndpointResolver masterWebEndpointResolver(ObjectProvider<MasterWebEndpoint> contributedEndpoints) {
        List<MasterWebEndpoint> endpoints = new ArrayList<>(MasterWebEndpoints.oss());
        contributedEndpoints.forEach(endpoints::add);
        return new MasterWebEndpointResolver(endpoints);
    }

    @Bean
    public Authorizer authorizer() {
        return new DefaultAuthorizer();
    }

    /**
     * The main password encoder to be used in both database & super-admin credentials.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Primary
    public UserAuthenticator compositeUserAuthenticator(List<UserAuthenticator> userAuthenticators) {
        return new CompositeUserAuthenticator(userAuthenticators);
    }

    @Bean
    @ConditionalOnMcpServerEnabled
    public McpAuthenticationHandler basicAuthMcpAuthenticationHandler(UserAuthenticator userAuthenticator) {
        return new BasicMcpAuthenticationHandler(userAuthenticator);
    }

    @Bean
    public AuthoritiesService authoritiesService(AuthorityRepository authorityRepository) {

        return new DefaultAuthoritiesService(authorityRepository);
    }

    @Bean
    public MasterRequestContextInitFilter masterRequestContextInitFilter(
            MasterWebEndpointResolver masterWebEndpointResolver,
            ObjectProvider<McpServerStreamableHttpProperties> mcpProperties,
            ObjectProvider<McpEndpointResolver> mcpEndpointResolver) {

        return new MasterRequestContextInitFilter(mcpEndpointResolver, masterWebEndpointResolver, mcpProperties);
    }

    @Bean
    public ExternalAuthenticationApiFilter externalAuthenticationApiFilter(
            UserJwtDecoderService userJwtDecoderService,
            ObjectProvider<OnWebSuccessfulResult> onSuccessfulResultInterceptors) {
        return new ExternalAuthenticationApiFilter(
                userJwtDecoderService, onSuccessfulResultInterceptors.stream().toList());
    }

    /**
     * Autoconfiguration for the JWT-related part.
     */
    @AutoConfiguration
    @EnableConfigurationProperties(JwtProperties.class)
    public static class JwtAutoConfiguration {

        @Bean
        public TechUserJwtDeserializer techUserJwtDeserializer(JwtProperties jwtProperties, JwtJsonCodec jwtJsonCodec) {
            return new DefaultTechUserJwtDeserializer(
                    jwtProperties.algorithm(), jwtProperties.signingKey(), jwtJsonCodec);
        }

        @Bean
        public JwtJsonCodec jwtJsonCodec() {
            return new Jackson3JwtJsonCodec();
        }

        @Bean
        public TechUserJwtSerializer techUserJwtSerializer(JwtProperties jwtProperties, JwtJsonCodec jwtJsonCodec) {
            return new DefaultTechUserJwtSerializer(
                    jwtProperties.algorithm(), jwtProperties.signingKey(), jwtJsonCodec);
        }

        @Bean
        public StarterAuthenticationTokenProvider starterAuthenticationTokenProvider(
                SecurityContextExecutor securityContextExecutor,
                UserJwtEncoderService userJwtEncoderService,
                TechUserJwtSerializer techUserJwtSerializer,
                UserJwtDecoderService userJwtDecoderService) {
            return new StarterAuthenticationTokenProvider(
                    securityContextExecutor, userJwtEncoderService, techUserJwtSerializer, userJwtDecoderService);
        }

        private static final Logger log = LoggerFactory.getLogger(JwtAutoConfiguration.class);

        @Bean
        public UserJwtEncoderService jwtEncoderService(JwtProperties jwtProperties, JwtJsonCodec jwtJsonCodec) {
            if (JwtDefaults.isDefaultSigningKey(jwtProperties.signingKey())) {
                log.warn(JwtDefaults.MASTER_DEFAULT_SIGNING_KEY_IN_USE_WARNING_MESSAGE);
            }
            return new DefaultUserJwtEncoderService(
                    jwtProperties.algorithm(), jwtProperties.signingKey(), jwtProperties.lifespan(), jwtJsonCodec);
        }

        @Bean
        public UserJwtDecoderService jwtDecoderService(
                JwtProperties jwtProperties, AuthoritiesService authoritiesService, JwtJsonCodec jwtJsonCodec) {
            return new DefaultUserJwtDecoderService(
                    authoritiesService, jwtProperties.algorithm(), jwtProperties.signingKey(), jwtJsonCodec);
        }
    }

    /**
     * Autoconfiguration for cookie.
     */
    @AutoConfiguration(after = JwtAutoConfiguration.class)
    @EnableConfigurationProperties(CookieProperties.class)
    public static class CookieAutoConfiguration {

        @Bean
        public CookieService cookieService(CookieProperties cookieProperties, JwtProperties jwtProperties) {
            return new DefaultCookieService(cookieProperties, jwtProperties);
        }

        @Bean
        public ExternalApiCookieAuthorizationFilter cookieBasedJwtAuthorizationFilter(
                UserJwtDecoderService userJwtDecoderService,
                Authorizer authorizer,
                SecurityContextExecutor securityContextExecutor,
                ObjectProvider<OnWebSuccessfulResult> iamEvaluationInterceptors) {

            return new ExternalApiCookieAuthorizationFilter(
                    securityContextExecutor,
                    userJwtDecoderService,
                    authorizer,
                    iamEvaluationInterceptors.orderedStream().toList());
        }
    }

    /**
     * Autoconfiguration for {@link LocalAuthenticationOption}.
     */
    @AutoConfiguration
    @ConditionalOnProperty(prefix = LOCAL_LOGIN_PROPERTIES_PREFIX, name = "enabled", havingValue = "true")
    public static class LocalLoginAutoConfiguration {

        @Bean
        public AuthenticationOption localAuthenticationOption() {
            return new LocalAuthenticationOption();
        }

        @Bean
        public DatabaseUserAuthenticator databaseUserAuthenticator(
                UserService userService, RoleService roleService, PasswordEncoder passwordEncoder) {
            return new DatabaseUserAuthenticator(userService, roleService, passwordEncoder);
        }
    }

    /**
     * Autoconfiguration for {@link SuperAdminAuthenticationOption}.
     */
    @AutoConfiguration
    @EnableConfigurationProperties(SuperAdminConfigurationProperties.class)
    public static class SuperAdminLoginAutoConfiguration {

        @Bean
        public AuthenticationOption superAdminAuthenticationOption() {
            return new SuperAdminAuthenticationOption();
        }

        @Bean
        public SuperAdminUserAuthenticator staticCredentialsUserAuthenticator(
                SuperAdminConfigurationProperties staticCredentialsConfig,
                PasswordEncoder passwordEncoder,
                AuthoritiesService authoritiesService) {
            return new SuperAdminUserAuthenticator(
                    staticCredentialsConfig, new SuperAdminPasswordEncoder(passwordEncoder), authoritiesService);
        }
    }

    /**
     * Autoconfiguration for OAuth2/OIDC security option.
     */
    @AutoConfiguration
    @ConditionalOnProperty(prefix = OAUTH_LOGIN_PROPERTIES_PREFIX, name = "enabled", havingValue = "true")
    @EnableConfigurationProperties(OAuth2Properties.class)
    public static class OAuth2LoginAutoConfiguration {

        @Bean
        @ConditionalOnMcpServerEnabled
        public McpAuthenticationHandler bearerMcpAuthenticationHandler(
                OidcClient oidcClient,
                UserInfoJsonAccessor userInfoJsonAccessor,
                UserService userService,
                OAuth2Properties oAuth2Properties) {
            return new BearerMcpAuthenticationHandler(oidcClient, userInfoJsonAccessor, userService, oAuth2Properties);
        }

        @Bean
        public AuthenticationOption authSettingsOAuth2(
                ObjectProvider<OidcAuthorizeEndpointAdditionalParametersProvider> providers,
                OAuth2Properties oAuth2Properties,
                OidcMetadataProvider oidcMetadataProvider) {

            Map<String, String> additionalParameters = new HashMap<>();

            providers.orderedStream().forEach(provider -> additionalParameters.putAll(provider.contribute()));

            return new OidcAuthenticationOption(
                    oAuth2Properties.scopes(),
                    oAuth2Properties.clientId(),
                    oAuth2Properties.redirectUri(),
                    additionalParameters,
                    Lazy.of(oidcMetadataProvider::getAuthorizationEndpoint));
        }

        @Bean
        public OidcClient oidcClient(
                RestClient restClient,
                OAuth2Properties oAuth2Properties,
                OidcMetadataProvider oidcMetadataProvider,
                ObjectMapper objectMapper) {
            return new DefaultOidcClient(restClient, oAuth2Properties, oidcMetadataProvider, objectMapper);
        }

        @Bean
        public OidcMetadataProvider oidcMetadataProvider(RestClient restClient, OAuth2Properties oAuth2Properties) {
            return new OidcMetadataProvider(restClient, oAuth2Properties.issuerUri());
        }

        @Bean
        public JmesPathJsonInspector jmesPathJsonInspector() {
            return new JmesPathJsonInspector();
        }

        @Bean
        public UserInfoJsonAccessor userInfoJsonAccessor(
                JmesPathJsonInspector jmesPathJsonInspector,
                OAuth2Properties oAuth2Properties,
                RoleService roleService) {
            return new UserInfoJsonAccessor(jmesPathJsonInspector, oAuth2Properties, roleService);
        }
    }
}
