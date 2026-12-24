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
package com.axelixlabs.axelix.master.service.batch;

import java.util.List;

import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;

/**
 * Provides Spring-Batch jobs of managed instances with their execution statistics and history.
 *
 * @author Nikita Kirillov
 */
public interface SpringBatchExecutionHistoryService {

    /**
     * Appends job executions that have not already been recorded.
     *
     * @param executions the executions reported by managed instances.
     */
    void appendHistory(List<SpringBatchExecutionResult> executions);
}
