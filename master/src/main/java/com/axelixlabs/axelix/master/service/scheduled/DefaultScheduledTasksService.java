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
package com.axelixlabs.axelix.master.service.scheduled;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskRunnable;
import com.axelixlabs.axelix.common.contract.scheduledtask.ServiceScheduledTasks;
import com.axelixlabs.axelix.master.api.external.contract.CronTask;
import com.axelixlabs.axelix.master.api.external.contract.CustomTask;
import com.axelixlabs.axelix.master.api.external.contract.FixedDelayTask;
import com.axelixlabs.axelix.master.api.external.contract.FixedRateTask;
import com.axelixlabs.axelix.master.api.external.contract.ScheduledTasksResponse;
import com.axelixlabs.axelix.master.api.external.contract.ShedLockState;
import com.axelixlabs.axelix.master.api.external.response.scheduled.ScheduledTaskExecutionHistoryResponse;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoints;
import com.axelixlabs.axelix.master.domain.http.NoHttpPayload;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.serde.DefaultJacksonMessageDeserializationStrategy;
import com.axelixlabs.axelix.master.service.serde.MessageDeserializationStrategy;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;
import com.axelixlabs.axelix.master.service.transport.EndpointInvoker;

/**
 * Default {@link ScheduledTasksService}.
 *
 * @author Nikita Kirillov
 */
@Service
public class DefaultScheduledTasksService implements ScheduledTasksService {

    // TODO:
    //  to be removed in 1.6, this is here just because old starters
    //  do not send the data we need (i.e. class name and method name)
    @Deprecated(forRemoval = true, since = "1.3")
    private static final Pattern METHOD_TASK_ID = Pattern.compile(
            "^([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*(?:\\.[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*)\\.([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)(?:#(?:cron|fixedDelay|fixedRate)[0-9]+)?$");
    // TODO:
    //  to be removed in 1.6, this is here just because old starters
    //  do not send the data we need (i.e. class name and method name)
    @Deprecated(forRemoval = true, since = "1.3")
    private static final Pattern LAMBDA_TASK_ID = Pattern.compile(
            "^(.+)\\$\\$Lambda(?:\\$[0-9]+|/[0-9]+|/0x[0-9a-fA-F]+)(?:/0x[0-9a-fA-F]+)?(?:@[0-9a-fA-F]+)?$");

    // TODO:
    //  to be removed in 1.6, this is here just because old starters
    //  do not send the data we need (i.e. class name and method name)
    @Deprecated(forRemoval = true, since = "1.3")
    private static final Pattern CLASS_TASK_ID = Pattern.compile(
            "^([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*(?:\\.[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*)@[0-9a-fA-F]+$");

    private final EndpointInvoker endpointInvoker;
    private final MessageDeserializationStrategy<ServiceScheduledTasks> scheduledTasksDeserializationStrategy;
    private final InstanceRegistry instanceRegistry;
    private final ScheduledTaskExecutionHistoryService scheduledTaskExecutionHistoryService;

    public DefaultScheduledTasksService(
            EndpointInvoker endpointInvoker,
            ObjectMapper objectMapper,
            InstanceRegistry instanceRegistry,
            ScheduledTaskExecutionHistoryService scheduledTaskExecutionHistoryService) {
        this.endpointInvoker = endpointInvoker;
        this.scheduledTasksDeserializationStrategy =
                new DefaultJacksonMessageDeserializationStrategy<>(objectMapper, ServiceScheduledTasks.class);
        this.instanceRegistry = instanceRegistry;
        this.scheduledTaskExecutionHistoryService = scheduledTaskExecutionHistoryService;
    }

    @Override
    public ScheduledTasksResponse getScheduledTasks(InstanceId instanceId) {
        Instance instance = instanceRegistry.getOrThrow(instanceId);

        byte[] body = endpointInvoker.invoke(instanceId, ActuatorEndpoints.GET_SCHEDULED_TASKS, NoHttpPayload.INSTANCE);
        ServiceScheduledTasks tasks = scheduledTasksDeserializationStrategy.deserialize(body);
        Set<String> taskIds = new HashSet<>();
        tasks.getCron().forEach(task -> taskIds.add(task.getRunnable().getTarget()));
        tasks.getFixedDelay().forEach(task -> taskIds.add(task.getRunnable().getTarget()));
        tasks.getFixedRate().forEach(task -> taskIds.add(task.getRunnable().getTarget()));
        tasks.getCustom().forEach(task -> taskIds.add(task.getRunnable().getTarget()));

        Map<String, Double> successRates =
                scheduledTaskExecutionHistoryService.findSuccessRates(instance.applicationId(), taskIds);

        return new ScheduledTasksResponse()
                .cron(tasks.getCron().stream()
                        .map(task -> new CronTask()
                                .taskId(task.getRunnable().getTarget())
                                .className(className(task.getRunnable()))
                                .methodName(methodName(task.getRunnable()))
                                .expression(task.getExpression())
                                .timeZone(task.getTimeZone())
                                .timeZoneExplicit(task.getTimeZoneExplicit())
                                .enabled(task.getEnabled())
                                .nextExecutionTime(task.getNextExecutionTime())
                                .successRate(successRates.get(task.getRunnable().getTarget()))
                                .shedLock(shedLock(task.getShedLock())))
                        .toList())
                .fixedDelay(tasks.getFixedDelay().stream()
                        .map(task -> new FixedDelayTask()
                                .taskId(task.getRunnable().getTarget())
                                .className(className(task.getRunnable()))
                                .methodName(methodName(task.getRunnable()))
                                .interval(task.getInterval())
                                .initialDelay(task.getInitialDelay())
                                .enabled(task.getEnabled())
                                .nextExecutionTime(task.getNextExecutionTime())
                                .successRate(successRates.get(task.getRunnable().getTarget()))
                                .shedLock(shedLock(task.getShedLock())))
                        .toList())
                .fixedRate(tasks.getFixedRate().stream()
                        .map(task -> new FixedRateTask()
                                .taskId(task.getRunnable().getTarget())
                                .className(className(task.getRunnable()))
                                .methodName(methodName(task.getRunnable()))
                                .interval(task.getInterval())
                                .initialDelay(task.getInitialDelay())
                                .enabled(task.getEnabled())
                                .nextExecutionTime(task.getNextExecutionTime())
                                .successRate(successRates.get(task.getRunnable().getTarget()))
                                .shedLock(shedLock(task.getShedLock())))
                        .toList())
                .custom(tasks.getCustom().stream()
                        .map(task -> new CustomTask()
                                .taskId(task.getRunnable().getTarget())
                                .className(className(task.getRunnable()))
                                .methodName(methodName(task.getRunnable()))
                                .trigger(task.getTrigger())
                                .enabled(task.getEnabled())
                                .nextExecutionTime(task.getNextExecutionTime())
                                .successRate(successRates.get(task.getRunnable().getTarget()))
                                .shedLock(shedLock(task.getShedLock())))
                        .toList());
    }

    private static @Nullable ShedLockState shedLock(
            com.axelixlabs.axelix.common.contract.scheduledtask.@Nullable ShedLockState shedLock) {
        if (shedLock == null) {
            return null;
        }
        return new ShedLockState()
                .name(shedLock.getName())
                .releaseSupported(shedLock.getReleaseSupported())
                .held(shedLock.getHeld())
                .lockedBy(shedLock.getLockedBy())
                .lockedAt(shedLock.getLockedAt())
                .lockUntil(shedLock.getLockUntil());
    }

    private static String className(ScheduledTaskRunnable runnable) {
        if (runnable.getClassName() != null) {
            return runnable.getClassName();
        }
        Matcher lambda = LAMBDA_TASK_ID.matcher(runnable.getTarget());
        if (lambda.matches()) {
            return lambda.group(1);
        }
        Matcher object = CLASS_TASK_ID.matcher(runnable.getTarget());
        if (object.matches()) {
            return object.group(1);
        }
        Matcher matcher = METHOD_TASK_ID.matcher(runnable.getTarget());
        return matcher.matches() ? matcher.group(1) : "unknown";
    }

    private static String methodName(ScheduledTaskRunnable runnable) {
        if (runnable.getMethodName() != null) {
            return runnable.getMethodName();
        }
        if (LAMBDA_TASK_ID.matcher(runnable.getTarget()).matches()) {
            return "lambda";
        }
        Matcher matcher = METHOD_TASK_ID.matcher(runnable.getTarget());
        return matcher.matches() ? matcher.group(2) : "unknown";
    }

    @Override
    public ScheduledTaskExecutionHistoryResponse getExecutionHistory(
            InstanceId instanceId, String taskId, int page, int size) {
        if (page < 0 || size < 1) {
            throw new BadRequestException("The page must be at least 0 and the size at least 1");
        }
        Instance instance = instanceRegistry.getOrThrow(instanceId);

        return scheduledTaskExecutionHistoryService.findHistory(instance.applicationId(), taskId, page, size);
    }

    @Override
    public void deleteExecutionHistory(InstanceId instanceId, String taskId) {
        scheduledTaskExecutionHistoryService.deleteHistory(instanceId, taskId);
    }
}
