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
package com.axelixlabs.axelix.master.api.external.response;

import java.util.List;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.axelixlabs.axelix.master.api.external.contract.response.McpTool;
import com.axelixlabs.axelix.master.api.external.contract.response.McpToolAnnotations;
import com.axelixlabs.axelix.master.api.external.contract.response.McpToolFeedResponse;
import com.axelixlabs.axelix.master.api.external.contract.response.McpToolStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the OpenAPI-generated MCP tools feed models serialize with the exact JSON shape
 * of the hand-written records they replaced when processed by Jackson 3 (the databind version
 * used by Master), including null inclusion and enum values.
 */
class McpToolFeedResponseSerializationTest {

    private final JsonMapper jsonMapper = new JsonMapper();

    @Test // GH-2215
    void shouldSerializeNullTitleDescriptionAndHintsAsPresentNulls() {
        // given.
        McpToolFeedResponse feed = new McpToolFeedResponse()
                .tools(List.of(new McpTool()
                        .title(null)
                        .description(null)
                        .annotations(new McpToolAnnotations()
                                .readOnlyHint(null)
                                .destructiveHint(null)
                                .idempotentHint(null)
                                .openWorldHint(null))
                        .status(McpToolStatus.UP)));

        // when.
        JsonNode json = jsonMapper.readTree(jsonMapper.writeValueAsString(feed));

        // then.
        JsonNode tool = json.get("tools").get(0);
        assertThat(tool.get("title").isNull()).isTrue();
        assertThat(tool.get("description").isNull()).isTrue();
        assertThat(tool.get("status").asString()).isEqualTo("UP");

        JsonNode annotations = tool.get("annotations");
        assertThat(annotations.get("readOnlyHint").isNull()).isTrue();
        assertThat(annotations.get("destructiveHint").isNull()).isTrue();
        assertThat(annotations.get("idempotentHint").isNull()).isTrue();
        assertThat(annotations.get("openWorldHint").isNull()).isTrue();
    }

    @Test // GH-2215
    void shouldRoundTripNonNullValuesAndDisableStatus() {
        // given.
        McpToolFeedResponse feed = new McpToolFeedResponse()
                .tools(List.of(new McpTool()
                        .title("Beans Feed")
                        .description("List of all the beans available in the ApplicationContext")
                        .annotations(new McpToolAnnotations()
                                .readOnlyHint(true)
                                .destructiveHint(false)
                                .idempotentHint(true)
                                .openWorldHint(false))
                        .status(McpToolStatus.DISABLE)));

        // when.
        String json = jsonMapper.writeValueAsString(feed);
        McpToolFeedResponse deserialized = jsonMapper.readValue(json, McpToolFeedResponse.class);

        // then.
        assertThat(json).contains("\"status\":\"DISABLE\"");
        assertThat(deserialized.getTools()).hasSize(1);

        McpTool tool = deserialized.getTools().get(0);
        assertThat(tool.getTitle()).isEqualTo("Beans Feed");
        assertThat(tool.getDescription()).isEqualTo("List of all the beans available in the ApplicationContext");
        assertThat(tool.getStatus()).isEqualTo(McpToolStatus.DISABLE);
        assertThat(tool.getAnnotations().getReadOnlyHint()).isTrue();
        assertThat(tool.getAnnotations().getDestructiveHint()).isFalse();
        assertThat(tool.getAnnotations().getIdempotentHint()).isTrue();
        assertThat(tool.getAnnotations().getOpenWorldHint()).isFalse();
    }
}
