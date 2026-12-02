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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse.Execution;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse.FailuresByErrorType;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse.Summary;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.repository.QuartzExecutionResultRepository;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/**
 * Default implementation of {@link QuartzExecutionHistoryService}.
 *
 * @author Nikita Kirillov
 */
@Service
public class DefaultQuartzExecutionHistoryService implements QuartzExecutionHistoryService {

    private static final double P95 = 0.95;

    private final InstanceRegistry instanceRegistry;
    private final QuartzExecutionResultRepository executionResultRepository;

    public DefaultQuartzExecutionHistoryService(
            InstanceRegistry instanceRegistry, QuartzExecutionResultRepository executionResultRepository) {
        this.instanceRegistry = instanceRegistry;
        this.executionResultRepository = executionResultRepository;
    }

    @Override
    public void append(Set<QuartzExecutionResult> results) {
        if (results.isEmpty()) {
            return;
        }
        List<String> ids = results.stream().map(QuartzExecutionResult::id).toList();
        Set<String> storedIds = executionResultRepository.findStoredIds(ids);
        executionResultRepository.saveAll(results.stream()
                .filter(result -> !storedIds.contains(result.id()))
                .toList());
    }

    @Override
    public void deleteHistory(InstanceId instanceId, String schedulerName, String jobName, String jobGroup)
            throws InstanceNotFoundException {
        var instance = instanceRegistry.getOrThrow(instanceId);
        executionResultRepository.deleteHistory(
                instance.applicationId().groupId(),
                instance.applicationId().artifactId(),
                schedulerName,
                jobName,
                jobGroup);
    }

    @Override
    public QuartzJobExecutionHistoryResponse findHistory(
            InstanceId instanceId,
            String schedulerName,
            String jobName,
            String jobGroup,
            @Nullable QuartzJobExecutionType type,
            int page,
            int size)
            throws InstanceNotFoundException, BadRequestException {
        if (page < 0 || size < 1) {
            throw new BadRequestException("The page must be at least 0 and the size at least 1");
        }
        var instance = instanceRegistry.getOrThrow(instanceId);

        List<QuartzExecutionResult> all = executionResultRepository.findHistory(
                instance.applicationId().groupId(),
                instance.applicationId().artifactId(),
                schedulerName,
                jobName,
                jobGroup);

        List<QuartzExecutionResult> filtered = type == null
                ? all
                : all.stream().filter(execution -> execution.type() == type).toList();
        int from = (int) Math.min((long) page * size, filtered.size());
        int to = (int) Math.min((long) from + size, filtered.size());
        return new QuartzJobExecutionHistoryResponse(
                summary(all),
                failuresByErrorType(all),
                filtered.subList(from, to).stream()
                        .map(DefaultQuartzExecutionHistoryService::execution)
                        .toList(),
                filtered.size(),
                page,
                size);
    }

    private static @Nullable Summary summary(List<QuartzExecutionResult> executions) {
        if (executions.isEmpty()) {
            return null;
        }
        long failed =
                executions.stream().filter(execution -> !execution.success()).count();
        long[] durations = executions.stream()
                .mapToLong(QuartzExecutionResult::durationMillis)
                .sorted()
                .toArray();
        int middle = durations.length / 2;
        double median =
                durations.length % 2 == 0 ? durations[middle - 1] / 2.0 + durations[middle] / 2.0 : durations[middle];
        return new Summary(
                executions.get(0).startedAt(),
                executions.size(),
                failed,
                (executions.size() - failed) * 100.0 / executions.size(),
                Math.round(Arrays.stream(durations).average().orElseThrow()),
                median,
                durations[(int) Math.ceil(P95 * durations.length) - 1],
                durations[durations.length - 1]);
    }

    private static List<FailuresByErrorType> failuresByErrorType(List<QuartzExecutionResult> executions) {
        Map<String, List<QuartzExecutionResult>> failures = new LinkedHashMap<>();
        for (QuartzExecutionResult execution : executions) {
            if (!execution.success()) {
                failures.computeIfAbsent(
                                Objects.requireNonNullElse(execution.errorType(), "Unknown"),
                                ignored -> new ArrayList<>())
                        .add(execution);
            }
        }
        return failures.entrySet().stream()
                .map(entry -> new FailuresByErrorType(
                        entry.getKey(),
                        entry.getValue().size(),
                        entry.getValue().get(0).errorMessage(),
                        entry.getValue().get(0).startedAt()))
                .sorted(Comparator.comparingLong(FailuresByErrorType::count).reversed())
                .toList();
    }

    private static Execution execution(QuartzExecutionResult execution) {
        return new Execution(
                execution.startedAt(),
                execution.instanceId(),
                execution.instanceName(),
                execution.schedulerName(),
                execution.jobName(),
                execution.jobGroup(),
                execution.triggerName(),
                execution.triggerGroup(),
                execution.durationMillis(),
                execution.success(),
                execution.errorType(),
                execution.errorMessage(),
                execution.type());
    }
}
