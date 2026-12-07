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
package com.axelixlabs.axelix.master.mcp.tools;

import java.util.Map;

import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.Test;

import com.axelixlabs.axelix.master.mcp.McpEndpoints;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

class ScheduledTasksMcpServerToolsTest extends AbstractInstanceMcpServerToolsTest {

    @Test
    void shouldExecuteTaskOnlyOnTheSelectedInstance() throws InterruptedException {
        // when.
        String result = callTool(
                McpEndpoints.EXECUTE_SCHEDULED_TASK_TOOL_NAME,
                Map.of("instanceId", INSTANCE_ID, "taskId", "com.example.Jobs.refresh"));

        // then.
        assertThat(result).isEqualTo(DONE_RESPONSE);
        RecordedRequest request = instance.takeRequest();
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getPath()).isEqualTo(ACTUATOR_PATH + "/axelix-scheduled-tasks/execute");
        assertThatJson(request.getBody().readUtf8()).isEqualTo("""
                {"trigger":"com.example.Jobs.refresh"}
                """);
        assertThat(instance.requestCount()).isOne();
        assertThat(anotherInstance.requestCount()).isZero();
    }

    @Test
    void shouldReportAnExecutionRejectedByTheInstance() {
        // given.
        instance.respondWithBadRequest("/axelix-scheduled-tasks/execute");

        // when.
        callToolExpectingError(
                McpEndpoints.EXECUTE_SCHEDULED_TASK_TOOL_NAME,
                Map.of("instanceId", INSTANCE_ID, "taskId", "com.example.Jobs.refresh"));

        // then.
        assertThat(instance.requestCount()).isOne();
    }
}
