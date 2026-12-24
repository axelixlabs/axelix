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

import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/**
 * Provides Spring Batch job execution statistics and history for managed instances.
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

    /**
     * Returns a page of executions and statistics for the requested job across the application's instances.
     *
     * @param instanceId an instance of the application whose job history is requested.
     * @param beanName the name of the Spring bean that defines the job.
     * @param jobName the Spring Batch job name.
     * @param page the zero-based page number.
     * @param size the maximum number of executions on a page.
     * @return the requested page of job executions, most recent first, with statistics across the full history.
     * @throws InstanceNotFoundException if the instance is unknown.
     * @throws BadRequestException if the page is negative or the size is less than 1.
     */
    SpringBatchExecutionHistoryResponse findHistory(
            InstanceId instanceId, String beanName, String jobName, int page, int size)
            throws InstanceNotFoundException, BadRequestException;
}
