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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;

import org.springframework.scheduling.SchedulingAwareRunnable;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.Task;
import org.springframework.scheduling.support.ScheduledMethodRunnable;
import org.springframework.util.ReflectionUtils;

import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskLaunchType;

/**
 * The runnable of the task declared by a single {@code @Scheduled} annotation. Its id tells apart the tasks of the
 * repeatable {@code @Scheduled} annotations of the same method.
 *
 * <p>The execution of a regular task is recorded right here. The execution of a reactive task ends only when its
 * publisher completes, so it is recorded by the {@link ScheduledTaskExecutionObservationHandler}.
 *
 * <p>Once discovered by the task service, the runnable also owns its current schedule and cancellation handle.
 * Tasks supplied by other Spring task holders can be managed by ID without annotation metadata.
 *
 * @author Mikhail Polivakha
 * @author Sergey Chaerkasov
 * @author Vyacheslav Yanin
 * @author Nikita Kirillov
 * @author Aleksei Ermakov
 */
public final class ScheduledAnnotationRunnable implements SchedulingAwareRunnable {

    private static final ThreadLocal<@Nullable ScheduledAnnotationRunnable> CURRENT_REACTIVE_TASK = new ThreadLocal<>();

    private static final Field FUTURE_FIELD =
            Objects.requireNonNull(ReflectionUtils.findField(ScheduledTask.class, "future"));

    static {
        ReflectionUtils.makeAccessible(FUTURE_FIELD);
    }

    private final Runnable delegate;
    private final String id;
    private final @Nullable String qualifier;
    private final boolean reactive;
    private final Object target;
    private final @Nullable Method method;
    private final @Nullable ScheduledTaskExecutionHistory history;
    private final ScheduledTaskLaunchType launchType;

    private @Nullable ZoneId explicitCronZone;
    private @Nullable Task task;
    private @Nullable ScheduledTask originalSchedule;
    private @Nullable ScheduledFuture<?> future;

    /**
     * @param target the bean declaring the annotated method.
     * @param method the annotated method.
     */
    public ScheduledAnnotationRunnable(
            Runnable delegate,
            String id,
            @Nullable String qualifier,
            boolean reactive,
            Object target,
            Method method,
            ScheduledTaskExecutionHistory history) {
        this(delegate, id, qualifier, reactive, target, method, history, ScheduledTaskLaunchType.SCHEDULED);
    }

    private ScheduledAnnotationRunnable(
            Runnable delegate,
            String id,
            @Nullable String qualifier,
            boolean reactive,
            Object target,
            @Nullable Method method,
            @Nullable ScheduledTaskExecutionHistory history,
            ScheduledTaskLaunchType launchType) {
        this.delegate = delegate;
        this.id = id;
        this.qualifier = qualifier;
        this.reactive = reactive;
        this.target = target;
        this.method = method;
        this.history = history;
        this.launchType = launchType;
    }

    /**
     * @return the runnable of the same task, whose executions are recorded as the manually launched ones.
     */
    public ScheduledAnnotationRunnable manual() {
        return new ScheduledAnnotationRunnable(
                delegate, id, qualifier, reactive, target, method, history, ScheduledTaskLaunchType.MANUAL);
    }

    static @Nullable ScheduledAnnotationRunnable from(Runnable runnable) {
        if (runnable instanceof ScheduledAnnotationRunnable scheduledAnnotationRunnable) {
            return scheduledAnnotationRunnable;
        }
        if (runnable instanceof ScheduledMethodView scheduledMethodView) {
            return scheduledMethodView.task;
        }
        // Spring wraps Task runnables to track their execution outcomes, including on rescheduling.
        if (runnable.getClass()
                .getName()
                .equals("org.springframework.scheduling.config.Task$OutcomeTrackingRunnable")) {
            Field delegate = ReflectionUtils.findField(runnable.getClass(), "runnable");
            if (delegate != null) {
                ReflectionUtils.makeAccessible(delegate);
                Object wrapped = ReflectionUtils.getField(delegate, runnable);
                return wrapped instanceof Runnable wrappedRunnable ? from(wrappedRunnable) : null;
            }
        }
        return null;
    }

    static ScheduledAnnotationRunnable forRunnable(Runnable delegate) {
        ScheduledAnnotationRunnable annotated = from(delegate);
        if (annotated != null) {
            return annotated;
        }
        // Tasks registered outside our annotation processor retain their original runnable and ID.
        return new ScheduledAnnotationRunnable(
                delegate, delegate.toString(), null, false, delegate, null, null, ScheduledTaskLaunchType.SCHEDULED);
    }

    void attach(ScheduledTask scheduled) {
        task = scheduled.getTask();
        // Spring may assign its future after discovery when refresh listeners run asynchronously.
        originalSchedule = scheduled;
    }

    public synchronized Task getTask() {
        return Objects.requireNonNull(task);
    }

    public synchronized boolean isEnabled() {
        ScheduledFuture<?> future = getFuture();
        return future != null && !future.isCancelled();
    }

    synchronized @Nullable Long nextExecutionTime() {
        ScheduledFuture<?> future = getFuture();
        if (future == null || future.isDone()) {
            return null;
        }
        long delay = future.getDelay(TimeUnit.MILLISECONDS);
        return delay > 0 ? System.currentTimeMillis() + delay : null;
    }

    synchronized void cancel(boolean interrupt) {
        ScheduledFuture<?> future = getFuture();
        if (future != null) {
            future.cancel(interrupt);
        }
    }

    private @Nullable ScheduledFuture<?> getFuture() {
        ScheduledTask scheduled = originalSchedule;
        // Spring exposes cancellation but no accessor for the original scheduling handle.
        return scheduled != null ? (ScheduledFuture<?>) ReflectionUtils.getField(FUTURE_FIELD, scheduled) : future;
    }

    public synchronized void replaceScheduledState(@Nullable ScheduledFuture<?> future, Task task) {
        cancel(false);
        // A replacement may have no future when its trigger is exhausted; do not fall back to Spring's handle.
        this.originalSchedule = null;
        this.future = future;
        this.task = task;
    }

    void setExplicitCronZone(@Nullable ZoneId zone) {
        this.explicitCronZone = zone;
    }

    @Nullable
    ZoneId explicitCronZone() {
        return explicitCronZone;
    }

    boolean hasAnnotatedMethod() {
        return method != null;
    }

    public @Nullable String getClassName() {
        return method == null ? null : method.getDeclaringClass().getName();
    }

    public @Nullable String getMethodName() {
        return method == null ? null : method.getName();
    }

    public String getId() {
        return id;
    }

    @Override
    public void run() {
        if (history == null) {
            delegate.run();
        } else if (reactive) {
            runReactive();
        } else {
            history.recordExecution(id, launchType, delegate);
        }
    }

    private void runReactive() {
        CURRENT_REACTIVE_TASK.set(this);
        try {
            delegate.run();
        } finally {
            CURRENT_REACTIVE_TASK.remove();
        }
    }

    /**
     * @return the reactive task that the current thread is subscribing to, if any.
     */
    static @Nullable ScheduledAnnotationRunnable currentReactiveTask() {
        return CURRENT_REACTIVE_TASK.get();
    }

    /**
     * @return the runnable to schedule the task with: the {@link ScheduledMethodView} for a regular task,
     * this runnable for a reactive one.
     */
    public Runnable schedulable() {
        if (method == null) {
            return delegate;
        }
        return reactive ? this : new ScheduledMethodView(this, method);
    }

    ScheduledTaskLaunchType getLaunchType() {
        return launchType;
    }

    @Override
    public boolean isLongLived() {
        return delegate instanceof SchedulingAwareRunnable schedulingAwareRunnable
                && schedulingAwareRunnable.isLongLived();
    }

    /**
     * The qualifier of the scheduler that the task is routed to. Overrides the method that exists since Spring
     * Framework 6.1, so it deliberately has no {@code @Override}.
     */
    public @Nullable String getQualifier() {
        return qualifier;
    }

    /**
     * A simple {@link ScheduledMethodRunnable} that delegates to the regular task, for the libraries expecting the
     * runnable of a {@code @Scheduled} method to be the {@link ScheduledMethodRunnable}, e.g. ShedLock.
     */
    private static final class ScheduledMethodView extends ScheduledMethodRunnable implements SchedulingAwareRunnable {

        private final ScheduledAnnotationRunnable task;

        private ScheduledMethodView(ScheduledAnnotationRunnable task, Method method) {
            super(task.target, method);
            this.task = task;
        }

        @Override
        public void run() {
            task.run();
        }

        @Override
        public boolean isLongLived() {
            return task.isLongLived();
        }

        public @Nullable String getQualifier() {
            return task.getQualifier();
        }
    }
}
