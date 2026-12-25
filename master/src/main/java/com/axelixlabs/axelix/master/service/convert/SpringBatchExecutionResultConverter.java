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

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.stereotype.Component;

import com.axelixlabs.axelix.common.contract.metadata.BatchJobExecution;
import com.axelixlabs.axelix.common.contract.metadata.BatchStepExecution;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult.StepExecution;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.service.discovery.DiscoveredInstanceProfile.Refresh;
import com.axelixlabs.axelix.master.service.discovery.DiscoveredInstanceProfile.Registration;

/**
 * Converts reported Spring Batch history to persistent execution results.
 *
 * @author Nikita Kirillov
 */
@Component
public class SpringBatchExecutionResultConverter {

    public List<SpringBatchExecutionResult> convert(Registration registration) {
        return convert(
                registration.instance(), registration.metadata().getInsights().getSpringBatchExecutionHistory());
    }

    public List<SpringBatchExecutionResult> convert(Refresh refresh) {
        return convert(refresh.instance(), refresh.masterPing().getSpringBatchExecutionHistory());
    }

    public List<SpringBatchExecutionResult> convert(Instance instance, @Nullable List<BatchJobExecution> executions) {
        if (executions == null || executions.isEmpty()) {
            return List.of();
        }

        long receivedAtMillis = Instant.now().toEpochMilli();
        return executions.stream()
                .map(execution -> toResult(instance, execution, receivedAtMillis))
                .toList();
    }

    private static SpringBatchExecutionResult toResult(
            Instance instance, BatchJobExecution execution, long receivedAtMillis) {
        return new SpringBatchExecutionResult(
                execution.getObservationId(),
                instance.applicationId().groupId(),
                instance.applicationId().artifactId(),
                instance.id().instanceId(),
                instance.name(),
                execution.getBeanName(),
                execution.getJobName(),
                execution.getExecutionId(),
                execution.getJobInstanceId(),
                execution.getStatus(),
                execution.getExitCode(),
                execution.getExitDescription(),
                execution.getCreatedAt(),
                execution.getStartedAt(),
                execution.getDurationMillis(),
                receivedAtMillis,
                execution.getStepExecutionCount(),
                execution.getSteps().stream()
                        .map(SpringBatchExecutionResultConverter::toStepExecution)
                        .toList());
    }

    private static StepExecution toStepExecution(BatchStepExecution step) {
        return new StepExecution(
                step.getExecutionId(),
                step.getName(),
                step.getStatus(),
                step.getExitCode(),
                step.getExitDescription(),
                step.getStartedAt(),
                step.getEndedAt(),
                step.getReadCount(),
                step.getWriteCount(),
                step.getFilterCount(),
                step.getReadSkipCount(),
                step.getProcessSkipCount(),
                step.getWriteSkipCount(),
                step.getCommitCount(),
                step.getRollbackCount());
    }
}
