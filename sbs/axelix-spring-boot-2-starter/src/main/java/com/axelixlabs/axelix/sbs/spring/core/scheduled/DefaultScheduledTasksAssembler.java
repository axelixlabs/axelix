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
package com.axelixlabs.axelix.sbs.spring.core.scheduled;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.Task;
import org.springframework.scheduling.config.TriggerTask;

import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledCronTask;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledCustomTask;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledFixedDelayTask;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledFixedRateTask;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskRunnable;
import com.axelixlabs.axelix.common.contract.scheduledtask.ServiceScheduledTasks;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

/**
 * Default implementation of {@link ScheduledTasksAssembler}.
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
public class DefaultScheduledTasksAssembler implements ScheduledTasksAssembler {

    private final ScheduledTaskService service;

    public DefaultScheduledTasksAssembler(ScheduledTaskService service) {
        this.service = service;
    }

    @Override
    public ServiceScheduledTasks assemble(@Nullable ShedLockService shedLock) {
        List<ScheduledCronTask> cron = new ArrayList<>();
        List<ScheduledFixedDelayTask> fixedDelay = new ArrayList<>();
        List<ScheduledFixedRateTask> fixedRate = new ArrayList<>();
        List<ScheduledCustomTask> custom = new ArrayList<>();

        List<ScheduledAnnotationRunnable> tasks = service.getAll().stream()
                .filter(ScheduledAnnotationRunnable::hasAnnotatedMethod)
                .collect(Collectors.toList());
        Map<String, ShedLockState> locks = shedLock == null
                ? Map.of()
                : shedLock.read(tasks.stream()
                        .collect(Collectors.toMap(
                                ScheduledAnnotationRunnable::getId, ScheduledAnnotationRunnable::schedulable)));
        tasks.forEach(
                task -> assembleScheduledTasks(task, locks.get(task.getId()), cron, fixedDelay, fixedRate, custom));

        return new ServiceScheduledTasks()
                .cron(cron)
                .fixedDelay(fixedDelay)
                .fixedRate(fixedRate)
                .custom(custom);
    }

    private void assembleScheduledTasks(
            ScheduledAnnotationRunnable runnable,
            @Nullable ShedLockState lock,
            List<ScheduledCronTask> cron,
            List<ScheduledFixedDelayTask> fixedDelay,
            List<ScheduledFixedRateTask> fixedRate,
            List<ScheduledCustomTask> custom) {

        Task task = runnable.getTask();

        if (task instanceof CronTask) {
            CronTask cronTask = (CronTask) task;
            cron.add(assembleCronTask(cronTask, runnable).shedLock(lock));
        } else if (task instanceof FixedRateTask) {
            FixedRateTask fixedRateTask = (FixedRateTask) task;
            fixedRate.add(assembleFixedRateTask(fixedRateTask, runnable).shedLock(lock));
        } else if (task instanceof FixedDelayTask) {
            FixedDelayTask fixedDelayTask = (FixedDelayTask) task;
            fixedDelay.add(assembleFixedDelayMap(fixedDelayTask, runnable).shedLock(lock));
        } else if (task instanceof TriggerTask) {
            TriggerTask customTriggerTask = (TriggerTask) task;
            custom.add(assembleCustomMap(customTriggerTask, runnable).shedLock(lock));
        }
    }

    private ScheduledCronTask assembleCronTask(CronTask task, ScheduledAnnotationRunnable runnable) {
        ZoneId zone = runnable.explicitCronZone();
        return new ScheduledCronTask()
                .runnable(new ScheduledTaskRunnable()
                        .target(runnable.getId())
                        .className(runnable.getClassName())
                        .methodName(runnable.getMethodName()))
                .expression(task.getExpression())
                .timeZone((zone == null ? ZoneId.systemDefault() : zone).getId())
                .timeZoneExplicit(zone != null)
                .enabled(runnable.isEnabled())
                .nextExecutionTime(runnable.nextExecutionTime());
    }

    private ScheduledFixedRateTask assembleFixedRateTask(FixedRateTask task, ScheduledAnnotationRunnable runnable) {
        return new ScheduledFixedRateTask()
                .runnable(new ScheduledTaskRunnable()
                        .target(runnable.getId())
                        .className(runnable.getClassName())
                        .methodName(runnable.getMethodName()))
                .interval(task.getInterval())
                .initialDelay(task.getInitialDelay())
                .enabled(runnable.isEnabled())
                .nextExecutionTime(runnable.nextExecutionTime());
    }

    private ScheduledFixedDelayTask assembleFixedDelayMap(FixedDelayTask task, ScheduledAnnotationRunnable runnable) {
        return new ScheduledFixedDelayTask()
                .runnable(new ScheduledTaskRunnable()
                        .target(runnable.getId())
                        .className(runnable.getClassName())
                        .methodName(runnable.getMethodName()))
                .interval(task.getInterval())
                .initialDelay(task.getInitialDelay())
                .enabled(runnable.isEnabled())
                .nextExecutionTime(runnable.nextExecutionTime());
    }

    private ScheduledCustomTask assembleCustomMap(TriggerTask task, ScheduledAnnotationRunnable runnable) {
        return new ScheduledCustomTask()
                .runnable(new ScheduledTaskRunnable()
                        .target(runnable.getId())
                        .className(runnable.getClassName())
                        .methodName(runnable.getMethodName()))
                .trigger(task.getTrigger().toString())
                .enabled(runnable.isEnabled())
                .nextExecutionTime(runnable.nextExecutionTime());
    }
}
