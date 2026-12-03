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

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ScheduledFuture;

import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.Task;

/**
 * {@link TaskRescheduler} that is capable to re-schedule the {@link FixedDelayTask} and
 * {@link FixedRateTask} tasks.
 *
 * @author Mikhail Polivakha
 * @author Sergey Chaerkasov
 * @author Dmitry Mazurov
 */
public final class IntervalBasedTaskRescheduler implements TaskRescheduler {

    private final TaskSchedulerProvider taskSchedulerProvider;

    public IntervalBasedTaskRescheduler(TaskSchedulerProvider taskSchedulerProvider) {
        this.taskSchedulerProvider = taskSchedulerProvider;
    }

    @Override
    public void reschedule(ScheduledAnnotationRunnable task, Task newTask) {
        if (newTask instanceof FixedDelayTask) {
            FixedDelayTask fixedDelayTask = (FixedDelayTask) newTask;
            TaskScheduler scheduler = taskSchedulerProvider.getTaskScheduler();
            ScheduledFuture<?> scheduledFuture = scheduler.scheduleWithFixedDelay(
                    newTask.getRunnable(),
                    scheduler.getClock().instant().plus(fixedDelayTask.getInitialDelay(), ChronoUnit.MILLIS),
                    Duration.of(fixedDelayTask.getInterval(), ChronoUnit.MILLIS));

            task.replaceScheduledState(scheduledFuture, newTask);
        }

        if (newTask instanceof FixedRateTask) {
            FixedRateTask fixedRateTask = (FixedRateTask) newTask;
            TaskScheduler scheduler = taskSchedulerProvider.getTaskScheduler();
            ScheduledFuture<?> scheduledFuture = scheduler.scheduleAtFixedRate(
                    newTask.getRunnable(),
                    scheduler.getClock().instant().plus(fixedRateTask.getInitialDelay(), ChronoUnit.MILLIS),
                    Duration.of(fixedRateTask.getInterval(), ChronoUnit.MILLIS));

            task.replaceScheduledState(scheduledFuture, newTask);
        }
    }

    @Override
    public boolean supports(ScheduledAnnotationRunnable task) {
        Task actualTask = task.getTask();

        return actualTask instanceof FixedRateTask || actualTask instanceof FixedDelayTask;
    }
}
