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
package com.axelixlabs.axelix.master.service.convert;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;

import com.axelixlabs.axelix.common.contract.heartbeatv2.HeartBeatMetadataV2;
import com.axelixlabs.axelix.common.contract.initialregistrationrequest.InitialSelfRegistrationRequest;
import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionHistory;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.service.discovery.DiscoveredInstanceProfile;

/**
 * Converts Quartz execution history reported by managed instances into master records.
 *
 * @author Nikita Kirillov
 */
@Component
public class QuartzExecutionResultConverter {

    private static final Logger logger = LoggerFactory.getLogger(QuartzExecutionResultConverter.class);

    /**
     * Converts history from an instance registration discovered automatically.
     */
    public Set<QuartzExecutionResult> convert(DiscoveredInstanceProfile.Registration registration) {
        Instance instance = registration.instance();
        return convert(
                registration.metadata().getInsights().getQuartzExecutionHistory(),
                registration.metadata().getGroupId(),
                registration.metadata().getArtifactId(),
                instance.id().instanceId(),
                instance.name());
    }

    /**
     * Converts history from an instance self-registration request.
     */
    public Set<QuartzExecutionResult> convert(InitialSelfRegistrationRequest request) {
        BasicRegistrationMetadata metadata = request.getBasicRegistrationMetadata();
        return convert(
                metadata.getInsights().getQuartzExecutionHistory(),
                metadata.getGroupId(),
                metadata.getArtifactId(),
                request.getInstanceId(),
                request.getInstanceName());
    }

    public Set<QuartzExecutionResult> convert(DiscoveredInstanceProfile.Refresh refresh) {
        return convert(refresh.instance(), refresh.masterPing().getQuartzExecutionHistory());
    }

    public Set<QuartzExecutionResult> convert(Instance instance, HeartBeatMetadataV2 heartBeat) {
        return convert(instance, heartBeat.getQuartzExecutionHistory());
    }

    private Set<QuartzExecutionResult> convert(Instance instance, @Nullable List<QuartzJobExecutionHistory> history) {
        return convert(
                history,
                instance.applicationId().groupId(),
                instance.applicationId().artifactId(),
                instance.id().instanceId(),
                instance.name());
    }

    private Set<QuartzExecutionResult> convert(
            @Nullable List<QuartzJobExecutionHistory> history,
            String groupId,
            String artifactId,
            String instanceId,
            String instanceName) {
        if (history == null) {
            return Set.of();
        }
        return history.stream()
                .map(execution -> convert(execution, groupId, artifactId, instanceId, instanceName))
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private @Nullable QuartzExecutionResult convert(
            QuartzJobExecutionHistory execution,
            String groupId,
            String artifactId,
            String instanceId,
            String instanceName) {
        if (execution.getExecutionId() == null
                || execution.getSchedulerName() == null
                || execution.getJobName() == null
                || execution.getJobGroup() == null
                || execution.getTriggerName() == null
                || execution.getTriggerGroup() == null
                || execution.getStartedAt() == null
                || execution.getDurationMillis() == null
                || execution.getSuccess() == null) {
            logger.warn("A Quartz execution reported by instance {} misses required fields; skipping it", instanceId);
            return null;
        }

        Instant startedAt;
        try {
            startedAt = Instant.parse(execution.getStartedAt());
        } catch (DateTimeParseException exception) {
            logger.warn(
                    "Unable to parse Quartz execution timestamp from instance {}; skipping it", instanceId, exception);
            return null;
        }

        return new QuartzExecutionResult(
                id(instanceId, execution.getExecutionId()),
                groupId,
                artifactId,
                instanceId,
                instanceName,
                execution.getSchedulerName(),
                execution.getJobName(),
                execution.getJobGroup(),
                execution.getTriggerName(),
                execution.getTriggerGroup(),
                startedAt,
                execution.getDurationMillis(),
                execution.getSuccess(),
                execution.getErrorType(),
                execution.getErrorMessage());
    }

    private static String id(String instanceId, String executionId) {
        return UUID.nameUUIDFromBytes((instanceId + ":" + executionId).getBytes(StandardCharsets.UTF_8))
                .toString();
    }
}
