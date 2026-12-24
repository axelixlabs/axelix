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

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse.JobExecution;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse.Step;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse.Summary;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult.StepExecution;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.repository.SpringBatchExecutionResultRepository;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/**
 * Default implementation of {@link SpringBatchExecutionHistoryService}.
 *
 * @author Nikita Kirillov
 */
@Service
public class DefaultSpringBatchExecutionHistoryService implements SpringBatchExecutionHistoryService {

    private static final double P95 = 0.95;

    private final InstanceRegistry instanceRegistry;
    private final SpringBatchExecutionResultRepository executionResultRepository;

    public DefaultSpringBatchExecutionHistoryService(
            SpringBatchExecutionResultRepository executionResultRepository, InstanceRegistry instanceRegistry) {
        this.instanceRegistry = instanceRegistry;
        this.executionResultRepository = executionResultRepository;
    }

    @Override
    public void appendHistory(List<SpringBatchExecutionResult> executions) {
        if (executions.isEmpty()) {
            return;
        }

        List<String> ids = executions.stream()
                .map(SpringBatchExecutionResult::observationId)
                .toList();
        Set<String> seenIds = new HashSet<>(executionResultRepository.findStoredIds(ids));
        executionResultRepository.saveAll(executions.stream()
                .filter(execution -> seenIds.add(execution.observationId()))
                .toList());
    }

    @Override
    public SpringBatchExecutionHistoryResponse findHistory(
            InstanceId instanceId, String beanName, String jobName, int page, int size) {
        if (page < 0 || size < 1) {
            throw new BadRequestException("The page must be at least 0 and the size at least 1");
        }

        var instance = instanceRegistry.getOrThrow(instanceId);

        List<String> observationIds = executionResultRepository.findHistoryIds(
                instance.applicationId().groupId(), instance.applicationId().artifactId(), beanName, jobName);

        Map<String, SpringBatchExecutionResult> executionsById =
                executionResultRepository.findAllById(observationIds).stream()
                        .collect(Collectors.toMap(SpringBatchExecutionResult::observationId, Function.identity()));

        List<SpringBatchExecutionResult> executions = observationIds.stream()
                .map(executionsById::get)
                .filter(Objects::nonNull)
                .toList();

        int from = (int) Math.min((long) page * size, executions.size());
        int to = (int) Math.min((long) from + size, executions.size());

        return new SpringBatchExecutionHistoryResponse(
                summary(executions),
                executions.subList(from, to).stream()
                        .map(DefaultSpringBatchExecutionHistoryService::execution)
                        .toList(),
                executions.size(),
                page,
                size);
    }

    private static @Nullable Summary summary(List<SpringBatchExecutionResult> executions) {
        if (executions.isEmpty()) {
            return null;
        }

        long failedRuns = executions.stream()
                .filter(execution -> !"COMPLETED".equals(execution.status()))
                .count();
        long[] sortedDurationsMillis = executions.stream()
                .filter(execution -> execution.startedAt() != null && execution.endedAt() != null)
                .mapToLong(DefaultSpringBatchExecutionHistoryService::durationMillis)
                .sorted()
                .toArray();

        int middleIndex = sortedDurationsMillis.length / 2;
        double medianDurationMillis = sortedDurationsMillis.length == 0
                ? 0
                : sortedDurationsMillis.length % 2 == 0
                        ? sortedDurationsMillis[middleIndex - 1] / 2.0 + sortedDurationsMillis[middleIndex] / 2.0
                        : sortedDurationsMillis[middleIndex];

        SpringBatchExecutionResult lastExecution = executions.getFirst();
        return new Summary(
                lastExecution.startedAt() == null ? lastExecution.createdAt() : lastExecution.startedAt(),
                executions.size(),
                failedRuns,
                (executions.size() - failedRuns) * 100.0 / executions.size(),
                Math.round(Arrays.stream(sortedDurationsMillis).average().orElse(0)),
                medianDurationMillis,
                sortedDurationsMillis.length == 0
                        ? 0
                        : sortedDurationsMillis[(int) Math.ceil(P95 * sortedDurationsMillis.length) - 1],
                sortedDurationsMillis.length == 0 ? 0 : sortedDurationsMillis[sortedDurationsMillis.length - 1]);
    }

    private static long durationMillis(SpringBatchExecutionResult execution) {
        return Duration.between(
                        LocalDateTime.parse(Objects.requireNonNull(execution.startedAt())),
                        LocalDateTime.parse(Objects.requireNonNull(execution.endedAt())))
                .toMillis();
    }

    private static JobExecution execution(SpringBatchExecutionResult execution) {
        return new JobExecution(
                execution.observationId(),
                execution.beanName(),
                execution.jobName(),
                execution.instanceId(),
                execution.instanceName(),
                execution.executionId(),
                execution.jobInstanceId(),
                execution.status(),
                execution.exitCode(),
                execution.exitDescription(),
                execution.createdAt(),
                execution.startedAt(),
                execution.endedAt(),
                execution.stepExecutionCount(),
                execution.steps().stream()
                        .map(DefaultSpringBatchExecutionHistoryService::step)
                        .toList());
    }

    private static Step step(StepExecution step) {
        return new Step(
                step.executionId(),
                step.name(),
                step.status(),
                step.exitCode(),
                step.exitDescription(),
                step.startedAt(),
                step.endedAt(),
                step.readCount(),
                step.writeCount(),
                step.filterCount(),
                step.readSkipCount(),
                step.processSkipCount(),
                step.writeSkipCount(),
                step.commitCount(),
                step.rollbackCount());
    }
}
