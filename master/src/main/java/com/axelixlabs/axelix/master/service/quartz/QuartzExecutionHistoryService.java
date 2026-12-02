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
package com.axelixlabs.axelix.master.service.quartz;

import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.QuartzJobIdentity;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/**
 * Manages the persistent history of Quartz job executions reported by managed instances.
 *
 * @author Nikita Kirillov
 */
public interface QuartzExecutionHistoryService {

    /**
     * Appends execution results that have not already been recorded.
     */
    void append(Set<QuartzExecutionResult> results);

    /**
     * Returns execution success rates for the requested jobs across the application's instances.
     * Jobs without history are absent from the result.
     *
     * @param applicationId the application whose history is queried.
     * @param schedulerName the scheduler name.
     * @param jobNames the job names to include, across their groups.
     * @return the success percentages by job name and group.
     */
    Map<QuartzJobIdentity, Double> findSuccessRates(
            ApplicationId applicationId, String schedulerName, Set<String> jobNames);

    /**
     * Deletes the job's execution history across all instances of the application.
     *
     * @param instanceId an instance of the application whose job history is deleted.
     * @param schedulerName the scheduler name.
     * @param jobName the job name.
     * @param jobGroup the job group.
     * @throws InstanceNotFoundException if the instance is unknown.
     */
    void deleteHistory(InstanceId instanceId, String schedulerName, String jobName, String jobGroup)
            throws InstanceNotFoundException;

    /**
     * Returns a page of executions for the requested job across the application instances.
     *
     * @param instanceId an instance of the application whose job history is requested.
     * @param schedulerName the scheduler name.
     * @param jobName the job name.
     * @param jobGroup the job group.
     * @param type the execution type filter, or null for all types.
     * @param page the zero-based page number.
     * @param size the maximum number of executions on a page.
     * @return the filtered page of job executions and statistics across all execution types.
     * @throws InstanceNotFoundException if the instance is unknown.
     * @throws BadRequestException if the page is negative or the size is less than one.
     */
    QuartzJobExecutionHistoryResponse findHistory(
            InstanceId instanceId,
            String schedulerName,
            String jobName,
            String jobGroup,
            @Nullable QuartzJobExecutionType type,
            int page,
            int size)
            throws InstanceNotFoundException, BadRequestException;
}
