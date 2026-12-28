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
package com.axelixlabs.axelix.master.api.external.endpoint.rbac;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.master.domain.iam.UserEntity;
import com.axelixlabs.axelix.master.repository.RoleRepository;
import com.axelixlabs.axelix.master.repository.UserRepository;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.state.auth.UserService;
import com.axelixlabs.axelix.master.testfixtures.TestRoles;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link RolesApi}.
 *
 * @author Sergey Cherkasov
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
        properties = {
            "axelix.master.auth.options.local.enabled=true",
            "axelix.master.auth.options.super-admin.credentials.username=admin",
            "axelix.master.auth.options.super-admin.credentials.password=admin",
        })
class RolesApiTest extends AbstractProtectedEndpointTest {

    private static final String ROLES_FEED_PATH = "/api/external/roles/feed";

    @Autowired
    private RestTestClientBuilder restClient;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @BeforeEach
    void cleanUsersTable() {
        List<String> ids = userRepository.findAll().stream().map(UserEntity::id).toList();
        if (!ids.isEmpty()) {
            userService.deleteByIds(ids);
        }
    }

    @Test
    void shouldReturnTheFeedOfTheBuiltInRoles() {
        // given.
        userService.createLocal(
                "alice",
                null,
                null,
                "alice@example.com",
                "aliceSecret",
                Set.of(roleRepository.findIdByName(TestRoles.EDITOR.name()).orElseThrow()));

        // language=json
        String expectedFeed = """
                [
                  {
                    "id": "00000000-0000-0000-0000-0000000000b1",
                    "name": "VIEWER",
                    "roleOrigin": "BUILT_IN",
                    "membersCount": 0,
                    "description": "Read-only access to the monitored applications."
                  },
                  {
                    "id": "00000000-0000-0000-0000-0000000000b2",
                    "name": "EDITOR",
                    "roleOrigin": "BUILT_IN",
                    "membersCount": 1,
                    "description": "Performs runtime operations on the monitored applications, including destructive ones such as clearing caches."
                  },
                  {
                    "id": "00000000-0000-0000-0000-0000000000b3",
                    "name": "ADMIN",
                    "roleOrigin": "BUILT_IN",
                    "membersCount": 0,
                    "description": "Everything an editor can do, plus reading sensitive configuration values."
                  }
                ]
                """;

        // when.
        IdentityAwareRestTestClient rolesViewer = restClient.asUsersFeedViewer();
        EntityExchangeResult<String> response =
                rolesViewer.get().uri(ROLES_FEED_PATH).exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).when(IGNORING_ARRAY_ORDER).isEqualTo(expectedFeed);
        assertSuccessfulCallback(MasterWebEndpoints.ROLES_READ, rolesViewer.getActor());
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(MasterWebEndpoints.ROLES_READ, ROLES_FEED_PATH));
    }
}
