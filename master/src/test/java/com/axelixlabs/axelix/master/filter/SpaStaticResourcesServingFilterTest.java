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
package com.axelixlabs.axelix.master.filter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.StreamUtils;

import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests that static resources from the SPA dist are served correctly,
 * including SPA fallback to index.html for client routes.
 *
 * @author Mikhail Polivakha
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SpaStaticResourcesServingFilterTest {

    private static final String SPA_DIST = "spa-dist";

    @Autowired
    private RestTestClientBuilder restTemplateBuilder;

    @Test
    void servesExistingAsset() throws Exception {
        String expected =
                StreamUtils.copyToString(new ClassPathResource(SPA_DIST + "/assets/main.js").getInputStream(), UTF_8);

        RestTestClient rest = restTemplateBuilder.asViewer();
        EntityExchangeResult<String> response =
                rest.get().uri("/assets/main.js").exchange().returnResult(String.class);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).isEqualTo(expected);
        assertThat(response.getResponseHeaders().getContentType())
                .isEqualTo(MediaType.parseMediaType("text/javascript"));
    }

    @Test
    void servesExistingCss() throws Exception {
        String expected =
                StreamUtils.copyToString(new ClassPathResource(SPA_DIST + "/assets/style.css").getInputStream(), UTF_8);

        RestTestClient rest = restTemplateBuilder.asViewer();
        EntityExchangeResult<String> response =
                rest.get().uri("/assets/style.css").exchange().returnResult(String.class);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).isEqualTo(expected);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.parseMediaType("text/css"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/wallboard"})
    void shouldServesIndexHtml(String contextPath) throws Exception {
        String expected =
                StreamUtils.copyToString(new ClassPathResource(SPA_DIST + "/index.html").getInputStream(), UTF_8);

        RestTestClient rest = restTemplateBuilder.asViewer();
        EntityExchangeResult<String> response =
                rest.get().uri(contextPath).exchange().returnResult(String.class);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).isEqualTo(expected);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.parseMediaType("text/html"));
    }
}
