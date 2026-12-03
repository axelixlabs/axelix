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
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzJobs;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJob;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobsRequest;
import com.axelixlabs.axelix.common.domain.http.HttpPayload;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobsResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobsResponse.Job;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoints;
import com.axelixlabs.axelix.master.domain.QuartzJobIdentity;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.serde.DefaultJacksonMessageDeserializationStrategy;
import com.axelixlabs.axelix.master.service.serde.JacksonMessageSerializationStrategy;
import com.axelixlabs.axelix.master.service.serde.MessageDeserializationStrategy;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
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
    public QuartzJobExecutionHistoryResponse getExecutionHistory(
            InstanceId instanceId,
            String schedulerName,
            String jobName,
            String jobGroup,
            @Nullable QuartzJobExecutionType type,
            int page,
            int size) {
        return executionHistoryService.findHistory(instanceId, schedulerName, jobName, jobGroup, type, page, size);
    }

    @Override
    public void deleteExecutionHistory(InstanceId instanceId, String schedulerName, String jobName, String jobGroup) {
        executionHistoryService.deleteHistory(instanceId, schedulerName, jobName, jobGroup);
    }
}
