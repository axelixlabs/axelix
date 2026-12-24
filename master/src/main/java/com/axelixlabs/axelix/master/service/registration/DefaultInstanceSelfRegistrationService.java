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
package com.axelixlabs.axelix.master.service.registration;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.axelixlabs.axelix.common.contract.heartbeatv2.HeartBeatMetadataV2;
import com.axelixlabs.axelix.common.contract.initialregistrationrequest.InitialSelfRegistrationRequest;
import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.master.domain.MemoryUsage;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.ScheduledTaskExecutionResult;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.InstanceFactory;
import com.axelixlabs.axelix.master.service.batch.SpringBatchExecutionHistoryService;
import com.axelixlabs.axelix.master.service.convert.QuartzExecutionResultConverter;
import com.axelixlabs.axelix.master.service.convert.ScheduledTaskExecutionResultConverter;
import com.axelixlabs.axelix.master.service.convert.SpringBatchExecutionResultConverter;
import com.axelixlabs.axelix.master.service.ecosystem.DependencyAnalysisService;
import com.axelixlabs.axelix.master.service.quartz.QuartzExecutionHistoryService;
import com.axelixlabs.axelix.master.service.scheduled.ScheduledTaskExecutionHistoryService;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;

/**
 * Default implementation for interface {@code InstanceSelfRegistrationService}
 *
 * @author Vyacheslav Yanin
 */
@Service
public class DefaultInstanceSelfRegistrationService implements InstanceSelfRegistrationService {

    private final InstanceFactory instanceFactory;
    private final ScheduledTaskExecutionResultConverter scheduledTaskExecutionResultConverter;
    private final QuartzExecutionResultConverter quartzExecutionResultConverter;
    private final SpringBatchExecutionResultConverter springBatchExecutionResultConverter;
    private final TransactionTemplate transactionTemplate;
    private final InstanceRegistry instanceRegistry;
    private final DatabaseHistoricalApplicationSnapshotService databaseHistoricalApplicationSnapshotService;
    private final ScheduledTaskExecutionHistoryService scheduledTaskExecutionHistoryService;
    private final QuartzExecutionHistoryService quartzExecutionHistoryService;
    private final SpringBatchExecutionHistoryService springBatchExecutionHistoryService;
    private final DependencyAnalysisService dependencyAnalysisService;

    public DefaultInstanceSelfRegistrationService(
            InstanceFactory instanceFactory,
            ScheduledTaskExecutionResultConverter scheduledTaskExecutionResultConverter,
            QuartzExecutionResultConverter quartzExecutionResultConverter,
            SpringBatchExecutionResultConverter springBatchExecutionResultConverter,
            TransactionTemplate transactionTemplate,
            InstanceRegistry instanceRegistry,
            DatabaseHistoricalApplicationSnapshotService databaseHistoricalApplicationSnapshotService,
            ScheduledTaskExecutionHistoryService scheduledTaskExecutionHistoryService,
            QuartzExecutionHistoryService quartzExecutionHistoryService,
            SpringBatchExecutionHistoryService springBatchExecutionHistoryService,
            DependencyAnalysisService dependencyAnalysisService) {
        this.instanceFactory = instanceFactory;
        this.scheduledTaskExecutionResultConverter = scheduledTaskExecutionResultConverter;
        this.quartzExecutionResultConverter = quartzExecutionResultConverter;
        this.springBatchExecutionResultConverter = springBatchExecutionResultConverter;
        this.transactionTemplate = transactionTemplate;
        this.instanceRegistry = instanceRegistry;
        this.databaseHistoricalApplicationSnapshotService = databaseHistoricalApplicationSnapshotService;
        this.scheduledTaskExecutionHistoryService = scheduledTaskExecutionHistoryService;
        this.quartzExecutionHistoryService = quartzExecutionHistoryService;
        this.springBatchExecutionHistoryService = springBatchExecutionHistoryService;
        this.dependencyAnalysisService = dependencyAnalysisService;
    }

    @Override
    public void register(InitialSelfRegistrationRequest request) {
        BasicRegistrationMetadata metadata = request.getBasicRegistrationMetadata();

        Instance instance = instanceFactory.createInstance(
                request.getInstanceId(),
                request.getInstanceName(),
                request.getDeploymentAt(),
                Instant.now(),
                request.getInstanceActuatorUrl(),
                metadata);

        Set<ScheduledTaskExecutionResult> scheduledTaskExecutionResults =
                scheduledTaskExecutionResultConverter.convert(request);
        Set<QuartzExecutionResult> quartzExecutionResults = quartzExecutionResultConverter.convert(request);
        List<SpringBatchExecutionResult> springBatchExecutionResults = springBatchExecutionResultConverter.convert(
                instance, metadata.getInsights().getSpringBatchExecutionHistory());

        transactionTemplate.executeWithoutResult(_ -> {
            instanceRegistry.register(instance);
            databaseHistoricalApplicationSnapshotService.reloadCurrentState(metadata);
            scheduledTaskExecutionHistoryService.append(scheduledTaskExecutionResults);
            quartzExecutionHistoryService.append(quartzExecutionResults);
            springBatchExecutionHistoryService.appendHistory(springBatchExecutionResults);
            if (metadata.getSbom() != null) {
                dependencyAnalysisService.store(instance, metadata.getSbom());
            }
        });
    }

    @Override
    public void acceptHeartbeat(Instance instance, HeartBeatMetadataV2 heartBeatMetadataV2) {
        Instance.InstanceStatus status =
                Instance.InstanceStatus.fromHealthStatus(heartBeatMetadataV2.getHealthStatus());
        Set<ScheduledTaskExecutionResult> scheduledTaskExecutionResults =
                scheduledTaskExecutionResultConverter.convert(instance, heartBeatMetadataV2);
        Set<QuartzExecutionResult> quartzExecutionResults =
                quartzExecutionResultConverter.convert(instance, heartBeatMetadataV2);
        List<SpringBatchExecutionResult> springBatchExecutionResults = springBatchExecutionResultConverter.convert(
                instance, heartBeatMetadataV2.getSpringBatchExecutionHistory());

        transactionTemplate.executeWithoutResult(_ -> {
            instanceRegistry.refreshFromHeartbeat(
                    InstanceId.of(heartBeatMetadataV2.getInstanceId()),
                    status,
                    new MemoryUsage(heartBeatMetadataV2.getMemoryDetails().getHeap()));
            databaseHistoricalApplicationSnapshotService.reloadTransactions(
                    instance.applicationId(), heartBeatMetadataV2.getTransactions());
            scheduledTaskExecutionHistoryService.append(scheduledTaskExecutionResults);
            quartzExecutionHistoryService.append(quartzExecutionResults);
            springBatchExecutionHistoryService.appendHistory(springBatchExecutionResults);
        });
    }
}
