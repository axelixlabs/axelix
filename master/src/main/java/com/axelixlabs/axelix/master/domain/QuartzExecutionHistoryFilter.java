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
package com.axelixlabs.axelix.master.domain;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;

/**
 * Filters the execution history of a Quartz job.
 *
 * @param type the execution type, or null for all types.
 * @param triggerName the trigger name, or null for all triggers.
 * @param triggerGroup the trigger group, provided together with its name.
 * @param failedOnly whether to include only failed executions.
 * @author Nikita Kirillov
 */
public record QuartzExecutionHistoryFilter(
        @Nullable QuartzJobExecutionType type,
        @Nullable String triggerName,
        @Nullable String triggerGroup,
        boolean failedOnly) {}
