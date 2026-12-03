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
package com.axelixlabs.axelix.master;

import java.util.Set;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.axelixlabs.axelix.master.api.infrastructure.InfrastructureApiPaths;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the actuator health endpoint on the master returns a valid result
 * and is available without authentication.
 *
 * @author Mikhil Polivakha
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class ActuatorHealthEndpointTest {

    private static final Set<String> VALID_HEALTH_STATUSES = Set.of("UP", "DOWN", "OUT_OF_SERVICE", "UNKNOWN");

    // The RestTestClientBuilder is intentionally not used here, since we do not require any auth to access
    // settings API.
    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void actuatorHealthReturnsValidResultWithoutAuth() {
        EntityExchangeResult<String> response = restTestClient
                .get()
                .uri(InfrastructureApiPaths.HEALTH_STATUS_PATH)
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .contentType(MediaType.APPLICATION_JSON)
                .expectBody(String.class)
                .returnResult();

        JsonNode body = objectMapper.readTree(response.getResponseBody());
        assertThat(body.has("status")).isTrue();
        assertThat(body.get("status").asString()).isIn(VALID_HEALTH_STATUSES);
    }
}
