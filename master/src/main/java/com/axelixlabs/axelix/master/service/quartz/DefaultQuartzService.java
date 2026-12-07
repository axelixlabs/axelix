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
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzJobs;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJob;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobsRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerCronExpressionModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerExecuteRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerIntervalModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerParametersValidationResponse;
import com.axelixlabs.axelix.common.domain.http.HttpPayload;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobsResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobsResponse.Job;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoints;
import com.axelixlabs.axelix.master.domain.QuartzExecutionHistoryFilter;
import com.axelixlabs.axelix.master.domain.QuartzJobIdentity;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.serde.DefaultJacksonMessageDeserializationStrategy;
import com.axelixlabs.axelix.master.service.serde.JacksonMessageSerializationStrategy;
import com.axelixlabs.axelix.master.service.serde.MessageDeserializationStrategy;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;
import com.axelixlabs.axelix.master.service.transport.EndpointInvoker;

/**
 * Default implementation of {@link QuartzService}.
 *
 * @author Nikita Kirillov
 */
@Service
public class DefaultQuartzService implements QuartzService {

    private final EndpointInvoker endpointInvoker;
    private final JacksonMessageSerializationStrategy serializationStrategy;
    private final MessageDeserializationStrategy<InstanceQuartzJobs> jobsDeserializationStrategy;
    private final MessageDeserializationStrategy<QuartzTriggerParametersValidationResponse>
            validationDeserializationStrategy;
    private final InstanceRegistry instanceRegistry;
    private final QuartzExecutionHistoryService executionHistoryService;

    public DefaultQuartzService(
            EndpointInvoker endpointInvoker,
            JacksonMessageSerializationStrategy serializationStrategy,
            ObjectMapper objectMapper,
            InstanceRegistry instanceRegistry,
            QuartzExecutionHistoryService executionHistoryService) {
        this.endpointInvoker = endpointInvoker;
        this.serializationStrategy = serializationStrategy;
        this.jobsDeserializationStrategy =
                new DefaultJacksonMessageDeserializationStrategy<>(objectMapper, InstanceQuartzJobs.class);
        this.validationDeserializationStrategy = new DefaultJacksonMessageDeserializationStrategy<>(
                objectMapper, QuartzTriggerParametersValidationResponse.class);
        this.instanceRegistry = instanceRegistry;
        this.executionHistoryService = executionHistoryService;
    }

    @Override
    public QuartzJobsResponse getQuartzJobs(InstanceId instanceId, QuartzJobsRequest request) {
        Instance instance = instanceRegistry.getOrThrow(instanceId);
        HttpPayload payload = HttpPayload.json(serializationStrategy.serialize(request));
        byte[] body = endpointInvoker.invoke(instanceId, ActuatorEndpoints.GET_QUARTZ_JOBS, payload);
        InstanceQuartzJobs jobs = jobsDeserializationStrategy.deserialize(body);

        Map<QuartzJobIdentity, Double> successRates = executionHistoryService.findSuccessRates(
                instance.applicationId(),
                request.getSchedulerName(),
                jobs.getJobs().stream().map(QuartzJob::getName).collect(Collectors.toSet()));

        return new QuartzJobsResponse(
                jobs.getJobs().stream()
                        .map(job -> new Job(
                                job.getName(),
                                job.getGroup(),
                                job.getClassName(),
                                job.getDescription(),
                                job.getConcurrentExecutionDisallowed(),
                                job.getRequestsRecovery(),
                                job.getDurable(),
                                job.getPersistJobDataAfterExecution(),
                                job.getTriggers(),
                                successRates.get(new QuartzJobIdentity(job.getName(), job.getGroup()))))
                        .toList(),
                jobs.getExecutions());
    }

    @Override
    public QuartzTriggerParametersValidationResponse validateQuartzTriggerParameters(
            InstanceId instanceId, QuartzTriggerExecuteRequest request) {
        validateTriggerParameterRequestFields(
                request.getSchedulerName(),
                request.getTriggerName(),
                request.getTriggerGroup(),
                request.getParameters());
        HttpPayload payload = HttpPayload.json(serializationStrategy.serialize(request));
        byte[] body = endpointInvoker.invoke(instanceId, ActuatorEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS, payload);
        return validationDeserializationStrategy.deserialize(body);
    }

    @Override
    public void executeQuartzTrigger(InstanceId instanceId, QuartzTriggerExecuteRequest request) {
        validateTriggerParameterRequestFields(
                request.getSchedulerName(),
                request.getTriggerName(),
                request.getTriggerGroup(),
                request.getParameters());
        HttpPayload payload = HttpPayload.json(serializationStrategy.serialize(request));
        endpointInvoker.invokeNoValue(instanceId, ActuatorEndpoints.EXECUTE_QUARTZ_TRIGGER, payload);
    }

    @Override
    public void modifyQuartzTriggerCronExpression(
            InstanceId instanceId, QuartzTriggerCronExpressionModifyRequest request) {
        if (request.getSchedulerName() == null
                || request.getTriggerName() == null
                || request.getTriggerGroup() == null
                || request.getCronExpression() == null) {
            throw new BadRequestException("Required Quartz trigger request fields are missing");
        }
        HttpPayload payload = HttpPayload.json(serializationStrategy.serialize(request));
        endpointInvoker.invokeNoValue(instanceId, ActuatorEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION, payload);
    }

    @Override
    public void modifyQuartzTriggerInterval(InstanceId instanceId, QuartzTriggerIntervalModifyRequest request) {
        if (request.getSchedulerName() == null
                || request.getTriggerName() == null
                || request.getTriggerGroup() == null
                || request.getIntervalMillis() == null
                || request.getIntervalMillis() <= 0) {
            throw new BadRequestException(
                    "Required Quartz trigger request fields are missing or the interval is not positive");
        }
        HttpPayload payload = HttpPayload.json(serializationStrategy.serialize(request));
        endpointInvoker.invokeNoValue(instanceId, ActuatorEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL, payload);
    }

    @Override
    public QuartzJobExecutionHistoryResponse getExecutionHistory(
            InstanceId instanceId,
            String schedulerName,
            String jobName,
            String jobGroup,
            QuartzExecutionHistoryFilter filter,
            int page,
            int size) {
        return executionHistoryService.findHistory(instanceId, schedulerName, jobName, jobGroup, filter, page, size);
    }

    @Override
    public void deleteExecutionHistory(InstanceId instanceId, String schedulerName, String jobName, String jobGroup) {
        executionHistoryService.deleteHistory(instanceId, schedulerName, jobName, jobGroup);
    }

    private void validateTriggerParameterRequestFields(
            @Nullable String schedulerName,
            @Nullable String triggerName,
            @Nullable String triggerGroup,
            @Nullable Map<String, String> parameters) {
        if (schedulerName == null
                || triggerName == null
                || triggerGroup == null
                || parameters == null
                || parameters.values().stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException("Required Quartz trigger request fields or parameter values are missing");
        }
    }
}
