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
package com.axelixlabs.axelix.master.service;

import java.util.List;
import java.util.Optional;

import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.spec.McpSchema;
import org.jspecify.annotations.Nullable;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.master.api.external.contract.response.McpTool;
import com.axelixlabs.axelix.master.api.external.contract.response.McpToolAnnotations;
import com.axelixlabs.axelix.master.api.external.contract.response.McpToolFeedResponse;
import com.axelixlabs.axelix.master.api.external.contract.response.McpToolStatus;

/**
 * Default implementation of {@link McpToolsService}.
 *
 * @author Sergey Cherksov
 * @author Mikhail Polivakha
 */
@Service
public class DefaultMcpToolsService implements McpToolsService {

    private final McpSyncServer mcpSyncServer;

    public DefaultMcpToolsService(@Lazy McpSyncServer mcpSyncServer) {
        this.mcpSyncServer = mcpSyncServer;
    }

    public McpToolFeedResponse getMcpToolsFeed() {

        List<McpTool> mcpTools =
                mcpSyncServer.listTools().stream().map(this::createTool).toList();

        return new McpToolFeedResponse().tools(mcpTools);
    }

    private McpTool createTool(McpSchema.Tool mcpTool) {

        return new McpTool()
                .title(mcpTool.title())
                .description(getDescription(mcpTool))
                .annotations(createAnnotations(mcpTool.annotations()))
                .status(McpToolStatus.UP);
    }

    private static @Nullable String getDescription(McpSchema.Tool mcpTool) {
        return Optional.ofNullable(mcpTool.annotations())
                .map(McpSchema.ToolAnnotations::title)
                .orElse(mcpTool.description());
    }

    private McpToolAnnotations createAnnotations(McpSchema.ToolAnnotations annotations) {
        return new McpToolAnnotations()
                .readOnlyHint(annotations.readOnlyHint())
                .destructiveHint(annotations.destructiveHint())
                .idempotentHint(annotations.idempotentHint())
                .openWorldHint(annotations.openWorldHint());
    }
}
