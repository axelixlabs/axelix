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
package com.axelixlabs.axelix.master.api.external.endpoint;

import java.util.Set;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static com.axelixlabs.axelix.master.autoconfiguration.mcp.McpAutoConfiguration.MCP_CONFIGURATION_PROPERTIES_PREFIX;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_EXTRA_ARRAY_ITEMS;

/**
 * Integration tests for {@link McpToolApi}.
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {MCP_CONFIGURATION_PROPERTIES_PREFIX + ".enabled=true"})
public class McpToolApiTest extends AbstractProtectedEndpointTest {

    @Autowired
    private RestTestClientBuilder restClient;

    // language=json
    private static final String EXPECTED_MCP_TOOLS_FEED = """
            {
              "tools" : [
                  {
                    "title" : "Reset Loggers Level",
                    "description" : "Resets the logging level for a specific logger by its name",
                    "annotations" : {
                      "readOnlyHint" : false,
                      "destructiveHint" : true,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Change Group Loggers Level",
                    "description" : "Changes the logging level of a specific logger group by its name",
                    "annotations" : {
                      "readOnlyHint" : false,
                      "destructiveHint" : true,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Change Logger Level",
                    "description" : "Changes the logging level of a specific logger by its name",
                    "annotations" : {
                      "readOnlyHint" : false,
                      "destructiveHint" : true,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Find Loggers Group",
                    "description" : "Shows information about a logger group by its name (or assumed name)",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Find Logger",
                    "description" : "Shows information about a logger by its name (or assumed name)",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Logger Groups Feed",
                    "description" : "Provides a list of logging groups within this Spring Boot app",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Available Logging Levels",
                    "description" : "Provides the list of available logging levels inside this Spring Boot app",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Clear All Cache",
                    "description" : "Clears all caches inside the Spring Boot app",
                    "annotations" : {
                      "readOnlyHint" : false,
                      "destructiveHint" : true,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Clear Specific Cache",
                    "description" : "Clears a specific cache inside a given Cache Manager",
                    "annotations" : {
                      "readOnlyHint" : false,
                      "destructiveHint" : true,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Caches Feed",
                    "description" : "Provides the list of all caches (along with Cache Managers) inside this Spring Boot app",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Beans Feed",
                    "description" : "List of all the beans available in the ApplicationContext",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "@Conditional Feed",
                    "description" : "List that contain results of all @Conditional evaluations",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Config Props Beans",
                    "description" : "List of all the @ConfigurationProperties beans inside this Spring Boot app",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Properties",
                    "description" : "List of all the properties inside the Spring Boot application",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Scheduled Task Execution History",
                    "description" : "Execution history of a scheduled task across application instances",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Execute Scheduled Task",
                    "description" : "Run a scheduled task on one instance",
                    "annotations" : {
                      "readOnlyHint" : false,
                      "destructiveHint" : true,
                      "idempotentHint" : false,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Scheduled Tasks",
                    "description" : "List of all scheduled tasks inside this Spring Boot app",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  },
                  {
                    "title" : "Instances Feed",
                    "description" : "List of all Spring Boot applications instances currently deployed",
                    "annotations" : {
                      "readOnlyHint" : true,
                      "destructiveHint" : false,
                      "idempotentHint" : true,
                      "openWorldHint" : false
                    },
                    "status" : "UP"
                  }
              ]
            }
            """;

    @Test
    void shouldReturnMcpToolsFeed() {
        // when.
        IdentityAwareRestTestClient viewer = restClient.asViewer();

        EntityExchangeResult<String> response =
                viewer.get().uri("/api/external/mcp/tools-feed").exchange().returnResult(String.class);

        // then.
        assertThatJson(response.getResponseBody())
                .when(IGNORING_EXTRA_ARRAY_ITEMS)
                .when(IGNORING_ARRAY_ORDER)
                .isEqualTo(EXPECTED_MCP_TOOLS_FEED);
        assertSuccessfulCallback(MasterWebEndpoints.MCP_TOOLS_READ, viewer.getActor());
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(new TestableMasterWebEndpoint(MasterWebEndpoints.MCP_TOOLS_READ, "/api/external/mcp/tools-feed"));
    }
}
