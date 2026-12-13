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

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.config.Task;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;

import com.axelixlabs.axelix.sbs.spring.core.scheduled.reschedule.TaskRescheduler;

/**
 * Service for managing scheduled tasks with enable/disable functionality.
 *
 * <p>The tasks that come from a {@code ScheduledTaskRegistrar} declared by the user without
 * {@code @EnableScheduling} cannot be re-scheduled (enabled again, or have the cron expression or interval
 * modified) or run manually, as the scheduler of the application is not available.
 *
 * @since 14.10.2025
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 * @author Sergey Chaerkasov
 * @author Vyacheslav Yanin
 * @author Dmitry Mazurov
 */
public final class ScheduledTaskService
        implements ApplicationContextAware, ApplicationListener<ContextRefreshedEvent>, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ScheduledTaskService.class);

    private final Collection<ScheduledTaskHolder> taskHolders;
    private final Map<String, ScheduledAnnotationRunnable> tasks = new ConcurrentHashMap<>();
    private final List<TaskRescheduler> taskReschedulers;
    private final TaskSchedulerProvider taskSchedulerProvider;

    private @Nullable ApplicationContext applicationContext;

    public ScheduledTaskService(
            Collection<ScheduledTaskHolder> taskHolders,
            List<TaskRescheduler> taskReschedulers,
            TaskSchedulerProvider taskSchedulerProvider) {
        this.taskHolders = taskHolders;
        this.taskReschedulers = taskReschedulers;
        this.taskSchedulerProvider = taskSchedulerProvider;
    }

    @Override
    public void setApplicationContext(@NonNull ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    @Override
    public void onApplicationEvent(@NonNull ContextRefreshedEvent event) {
        // The management child can refresh before Spring has scheduled the application's tasks.
        if (event.getApplicationContext() != applicationContext) {
            return;
        }

        for (ScheduledTaskHolder holder : taskHolders) {
            for (ScheduledTask scheduled : holder.getScheduledTasks()) {
                ScheduledAnnotationRunnable task = ScheduledAnnotationRunnable.forRunnable(
                        scheduled.getTask().getRunnable());
                tasks.computeIfAbsent(task.getId(), id -> {
                    task.attach(scheduled);
                    return task;
                });
            }
        }
    }

    public Collection<ScheduledAnnotationRunnable> getAll() {
        return List.copyOf(tasks.values());
    }

    ZoneId schedulerZone(Runnable runnable) {
        TaskScheduler scheduler = taskSchedulerProvider.getTaskScheduler();
        // TaskSchedulerRouter was introduced in Spring 6.1.
        String routerName = "org.springframework.scheduling.config.TaskSchedulerRouter";
        ClassLoader loader = TaskScheduler.class.getClassLoader();
        if (!ClassUtils.isPresent(routerName, loader)) {
            return scheduler.getClock().getZone();
        }
        Class<?> routerType = ClassUtils.resolveClassName(routerName, loader);
        if (!routerType.isInstance(scheduler)) {
            return scheduler.getClock().getZone();
        }
        // The router's own clock can differ from the clock of the scheduler selected for this runnable.
        Method select = Objects.requireNonNull(
                ReflectionUtils.findMethod(routerType, "determineTargetScheduler", Runnable.class));
        ReflectionUtils.makeAccessible(select);
        TaskScheduler target =
                (TaskScheduler) Objects.requireNonNull(ReflectionUtils.invokeMethod(select, scheduler, runnable));
        return target.getClock().getZone();
    }

    private ScheduledAnnotationRunnable findRequired(String id) {
        return find(id).orElseThrow(() -> new ScheduledTaskNotFoundException("Task not found: " + id));
    }

    /**
     * Enable the task with the given id. The task will resume its
     * execution according to it's configured schedule.
     *
     * @param taskId the id of the task to enable
     */
    public void enableTask(String taskId) {
        try {
            ScheduledAnnotationRunnable task = findRequired(taskId);

            for (TaskRescheduler taskRescheduler : taskReschedulers) {
                if (taskRescheduler.supports(task)) {
                    taskRescheduler.reschedule(task);
                }
            }
        } catch (ScheduledTaskNotFoundException e) {
            log.info("Failed to enable task: {}", taskId, e);
            throw e;
        }
    }

    /**
     * Find the task by the provided id.
     *
     * @param taskId the id of the task to find.
     */
    public Optional<ScheduledAnnotationRunnable> find(String taskId) {
        return Optional.ofNullable(tasks.get(taskId));
    }

    /**
     * Disable the task with the given id.
     *
     * @param taskId the id of the task to disable.
     * @param force if {@code true}, then thread that is running the task may be
     *              interrupted (if the thread is currently executing). If {@code false},
     *              then executing thread will be waited for until the end of execution.
     */
    public void disableTask(String taskId, boolean force) {
        try {
            ScheduledAnnotationRunnable task = findRequired(taskId);
            task.cancel(force);
            log.info("Disabled scheduled task: {}(force: {})", taskId, force);
        } catch (ScheduledTaskNotFoundException e) {
            log.info("Failed to disable task: {}", taskId, e);
            throw e;
        }
    }

    /**
     * Modify the cron expression for the task with the given id.
     *
     * @param taskId            the id of the task to re-schedule.
     * @param newCronExpression the new cron expression to apply.
     */
    public void modifyCronExpression(String taskId, String newCronExpression) {
        try {
            ScheduledAnnotationRunnable task = findRequired(taskId);

            Task current = task.getTask();
            ScheduledCronTrigger trigger =
                    current instanceof CronTask cron && cron.getTrigger() instanceof ScheduledCronTrigger previous
                            ? previous.withExpression(newCronExpression)
                            : new ScheduledCronTrigger(newCronExpression, ZoneId.systemDefault(), false);
            CronTask cronTask = new CronTask(task.schedulable(), trigger);

            for (TaskRescheduler taskRescheduler : taskReschedulers) {
                if (taskRescheduler.supports(task)) {
                    taskRescheduler.reschedule(task, cronTask);
                }
            }
        } catch (ScheduledTaskNotFoundException e) {
            log.info("Failed to modify CronExpression: {}", taskId, e);
            throw e;
        }
    }

    /**
     * Modify the interval for the task with the given id.
     *
     * @param taskId            the id of the task to re-schedule.
     * @param newInterval       the new interval to apply.
     */
    public void modifyInterval(String taskId, Duration newInterval) {
        try {
            ScheduledAnnotationRunnable task = findRequired(taskId);

            IntervalTask updatedTask = recreateIntervalTask(task.getTask(), task.schedulable(), newInterval);

            for (TaskRescheduler taskRescheduler : taskReschedulers) {
                if (taskRescheduler.supports(task)) {
                    taskRescheduler.reschedule(task, updatedTask);
                }
            }
        } catch (ScheduledTaskNotFoundException e) {
            log.info("Failed to Modify Interval: {}", taskId, e);
            throw e;
        }
    }

    /**
     * Allows forcing a task to run without affecting its schedule. The task runs on the scheduler of the
     * application, the same one as its scheduled runs.
     *
     * @param taskId  the id of the task to run forcibly.
     */
    public void executeScheduledTask(String taskId) {
        try {
            ScheduledAnnotationRunnable task = findRequired(taskId);

            // On Spring 6.1+ the runnable carries the qualifier of @Scheduled, by which the scheduler routes the
            // task. The errors are handled by the error handler of the scheduler.
            TaskScheduler scheduler = taskSchedulerProvider.getTaskScheduler();
            scheduler.schedule(task.manual().schedulable(), scheduler.getClock().instant());
        } catch (ScheduledTaskNotFoundException e) {
            log.warn("Task '{}' not found, cannot run now", taskId, e);
            throw e;
        }
    }

    private IntervalTask recreateIntervalTask(Task task, Runnable runnable, Duration interval) {
        if (task instanceof FixedDelayTask t) {
            return new FixedDelayTask(runnable, interval, t.getInitialDelayDuration());
        }
        if (task instanceof FixedRateTask t) {
            return new FixedRateTask(runnable, interval, t.getInitialDelayDuration());
        }
        throw new IllegalArgumentException("Unsupported IntervalTask type: " + task.getClass());
    }

    @Override
    public void close() {
        for (ScheduledAnnotationRunnable task : tasks.values()) {
            try {
                task.cancel(true);
            } catch (RuntimeException e) {
                log.error("Failed to cancel scheduled task {}", task.getId(), e);
            }
        }
        tasks.clear();
    }
}
