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

import org.jspecify.annotations.Nullable;

import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import com.axelixlabs.axelix.common.utils.Lazy;

/**
 * {@link ScheduledTaskRegistrar} that wraps the runnable of every task declared by a {@code @Scheduled} annotation
 * into the {@link ScheduledAnnotationRunnable}. The tasks registered in any other way, e.g. via
 * {@code SchedulingConfigurer}, are left as is.
 *
 * @author Nikita Kirillov
 */
public class AxelixScheduledTaskRegistrar extends ScheduledTaskRegistrar {

    private final ThreadLocal<@Nullable ScheduledAnnotationContext> processingContext = new ThreadLocal<>();

    @SuppressWarnings("NullAway.Init")
    private Lazy<ScheduledTaskExecutionHistory> history;

    void setHistory(Lazy<ScheduledTaskExecutionHistory> history) {
        this.history = history;
    }

    /**
     * Runs the processing of a {@code @Scheduled} annotation, during which the tasks are scheduled.
     *
     * @param zone the time zone declared by the annotation.
     * @param suffix the suffix of the task id, see {@link AxelixScheduledAnnotationBeanPostProcessor}.
     * @param target the bean declaring the annotated method.
     * @param method the annotated method.
     */
    void process(String suffix, ScheduledAnnotationZone zone, Object target, Method method, Runnable processing) {
        processingContext.set(new ScheduledAnnotationContext(suffix, zone, target, method));
        try {
            processing.run();
        } finally {
            processingContext.remove();
        }
    }

    void onValueResolved(String value, @Nullable String result) {
        ScheduledAnnotationContext annotation = processingContext.get();
        if (annotation != null) {
            annotation.zone.onValueResolved(value, result);
        }
    }

    @Override
    public @Nullable ScheduledTask scheduleCronTask(CronTask task) {
        ScheduledAnnotationContext annotation = processingContext.get();
        if (annotation == null) {
            return super.scheduleCronTask(task);
        }
        ScheduledCronTrigger trigger =
                ScheduledCronTrigger.create(task.getExpression(), annotation.zone.explicitZone());
        return super.scheduleCronTask(new CronTask(wrap(task.getRunnable(), annotation), trigger));
    }

    @Override
    public @Nullable ScheduledTask scheduleFixedDelayTask(FixedDelayTask task) {
        Runnable runnable = wrap(task.getRunnable());
        return super.scheduleFixedDelayTask(
                runnable == null ? task : new FixedDelayTask(runnable, task.getInterval(), task.getInitialDelay()));
    }

    @Override
    public @Nullable ScheduledTask scheduleFixedRateTask(FixedRateTask task) {
        Runnable runnable = wrap(task.getRunnable());
        return super.scheduleFixedRateTask(
                runnable == null ? task : new FixedRateTask(runnable, task.getInterval(), task.getInitialDelay()));
    }

    /**
     * @return the wrapped runnable, or {@code null} if the task is not being scheduled for a {@code @Scheduled}
     *         annotation. That is also the case when Spring schedules the task again, after it has been registered
     *         before the scheduler was resolved.
     */
    private @Nullable Runnable wrap(Runnable runnable) {
        ScheduledAnnotationContext annotation = processingContext.get();
        return annotation == null ? null : wrap(runnable, annotation);
    }

    private Runnable wrap(Runnable runnable, ScheduledAnnotationContext annotation) {
        return new ScheduledAnnotationRunnable(
                        runnable,
                        runnable + "#" + annotation.suffix,
                        annotation.target,
                        annotation.method,
                        history.require())
                .schedulable();
    }

    private static final class ScheduledAnnotationContext {

        private final String suffix;
        private final ScheduledAnnotationZone zone;
        private final Object target;
        private final Method method;

        /**
         * @param zone the time zone declared by the annotation.
         * @param suffix the suffix of the task id, see {@link AxelixScheduledAnnotationBeanPostProcessor}.
         * @param target the bean declaring the annotated method.
         * @param method the annotated method.
         */
        private ScheduledAnnotationContext(String suffix, ScheduledAnnotationZone zone, Object target, Method method) {
            this.suffix = suffix;
            this.zone = zone;
            this.target = target;
            this.method = method;
        }
    }
}
