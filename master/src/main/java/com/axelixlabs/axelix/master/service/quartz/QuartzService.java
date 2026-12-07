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

import com.axelixlabs.axelix.common.contract.quartz.QuartzJobsRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerCronExpressionModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerExecuteRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerIntervalModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerParametersValidationResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobsResponse;
import com.axelixlabs.axelix.master.domain.QuartzExecutionHistoryFilter;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/**
 * Provides Quartz jobs of managed instances with their execution statistics and history.
 *
 * @author Nikita Kirillov
 */
public interface QuartzService {

    /**
     * Returns the scheduler's jobs and current executions, with job success rates across all instances of the application.
     *
     * @param instanceId the instance whose scheduler is requested.
     * @param request the scheduler selection.
     * @return the jobs with their success rates, or null rates when no history is available, and current executions.
     * @throws InstanceNotFoundException if the instance is unknown.
     */
    QuartzJobsResponse getQuartzJobs(InstanceId instanceId, QuartzJobsRequest request);

    /**
     * Validates parameter overrides for a manual trigger execution without running the job.
     *
     * @throws BadRequestException if required request fields or parameter values are missing.
     */
    QuartzTriggerParametersValidationResponse validateQuartzTriggerParameters(
            InstanceId instanceId, QuartzTriggerExecuteRequest request);

    /**
     * Executes the trigger's job with parameter overrides.
     *
     * @throws BadRequestException if required request fields or parameter values are missing.
     */
    void executeQuartzTrigger(InstanceId instanceId, QuartzTriggerExecuteRequest request);

    /**
     * Updates the cron expression of a Quartz trigger.
     *
     * @throws BadRequestException if required request fields are missing.
     */
    void modifyQuartzTriggerCronExpression(InstanceId instanceId, QuartzTriggerCronExpressionModifyRequest request);

    /**
     * Updates the interval of a Quartz trigger.
     *
     * @throws BadRequestException if required request fields are missing or the interval is not positive.
     */
    void modifyQuartzTriggerInterval(InstanceId instanceId, QuartzTriggerIntervalModifyRequest request);

    /**
     * Returns a page of a job's executions across application instances, with statistics across the full job history.
     *
     * @param filter the execution history filters.
     * @throws InstanceNotFoundException if the instance is unknown.
     * @throws BadRequestException if pagination is invalid or only one trigger identifier is provided.
     */
    QuartzJobExecutionHistoryResponse getExecutionHistory(
            InstanceId instanceId,
            String schedulerName,
            String jobName,
            String jobGroup,
            QuartzExecutionHistoryFilter filter,
            int page,
            int size);

    /**
     * Deletes the job's execution history across all instances of the application.
     *
     * @throws InstanceNotFoundException if the instance is unknown.
     */
    void deleteExecutionHistory(InstanceId instanceId, String schedulerName, String jobName, String jobGroup);
}
