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
package com.axelixlabs.axelix.sbs.spring.core.batch;

import java.lang.reflect.Field;
import java.util.List;
import java.util.stream.Collectors;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.support.GroupAwareJob;
import org.springframework.batch.core.job.AbstractJob;
import org.springframework.batch.core.job.SimpleJob;
import org.springframework.batch.core.job.flow.FlowJob;
import org.springframework.batch.core.job.flow.FlowStep;
import org.springframework.batch.core.partition.support.PartitionStep;
import org.springframework.batch.core.step.StepLocator;
import org.springframework.batch.core.step.item.ChunkOrientedTasklet;
import org.springframework.batch.core.step.job.JobStep;
import org.springframework.batch.core.step.tasklet.TaskletStep;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.support.ScopeNotActiveException;
import org.springframework.util.ReflectionUtils;

import com.axelixlabs.axelix.common.contract.batch.BatchJob;
import com.axelixlabs.axelix.common.contract.batch.BatchJobType;
import com.axelixlabs.axelix.common.contract.batch.BatchStep;
import com.axelixlabs.axelix.common.contract.batch.BatchStepType;

/**
 * Registers Spring Batch job beans and adds execution tracking to supported jobs.
 *
 * @author Nikita Kirillov
 */
public final class AxelixSpringBatchJobBeanPostProcessor implements BeanPostProcessor {

    private final SpringBatchExecutionHistory history;
    private final AxelixSpringBatchService<JobExecution> batchService;

    public AxelixSpringBatchJobBeanPostProcessor(
            SpringBatchExecutionHistory history, AxelixSpringBatchService<JobExecution> batchService) {
        this.history = history;
        this.batchService = batchService;
    }

    @Override
    public Object postProcessAfterInitialization(@NonNull Object bean, @NonNull String beanName) {
        if (bean instanceof Job) {
            Job target = unwrap((Job) bean, Job.class);
            Job delegate = findJobDelegate(target);
            if (delegate == null) {
                return bean;
            }

            String jobName = target.getName();
            AbstractJob standardJob = delegate instanceof AbstractJob ? (AbstractJob) delegate : null;
            BatchJob definition = new BatchJob()
                    .beanName(beanName)
                    .name(jobName)
                    .type(jobType(delegate))
                    .restartable(target.isRestartable())
                    .listenerAttached(standardJob != null)
                    .steps(describeSteps(delegate));

            batchService.register(definition);

            if (standardJob != null) {
                standardJob.registerJobExecutionListener(
                        new AxelixSpringBatchJobExecutionListener(history, batchService, beanName, jobName));
            }
        }

        return bean;
    }

    private static BatchJobType jobType(Job job) {
        if (job instanceof SimpleJob) {
            return BatchJobType.SIMPLE;
        }
        if (job instanceof FlowJob) {
            return BatchJobType.FLOW;
        }
        return BatchJobType.OTHER;
    }

    private static @Nullable List<BatchStep> describeSteps(Job job) {
        if (job instanceof StepLocator) {
            StepLocator locator = (StepLocator) job;
            try {
                return locator.getStepNames().stream()
                        .map(name -> describeStep(name, locator.getStep(name)))
                        .collect(Collectors.toUnmodifiableList());
            } catch (ScopeNotActiveException ignored) {
                // A scoped step can require an active job even to resolve its name.
                return null;
            }
        }
        return null;
    }

    private static BatchStep describeStep(String name, @Nullable Step step) {
        BatchStep definition = new BatchStep().name(name).type(BatchStepType.OTHER);
        if (step == null) {
            return definition;
        }

        Step target = unwrap(step, Step.class);
        definition.type(stepType(target));
        if (!AopUtils.isAopProxy(target)) {
            int startLimit = target.getStartLimit();
            definition
                    .allowStartIfComplete(target.isAllowStartIfComplete())
                    .startLimit(startLimit == Integer.MAX_VALUE ? "unlimited" : Integer.toString(startLimit));
        }
        return definition;
    }

    private static BatchStepType stepType(Step step) {
        Class<?> stepClass = AopUtils.getTargetClass(step);
        if (TaskletStep.class.isAssignableFrom(stepClass)) {
            if (step instanceof TaskletStep
                    && !AopUtils.isAopProxy(step)
                    && ((TaskletStep) step).getTasklet() instanceof ChunkOrientedTasklet) {
                return BatchStepType.CHUNK;
            }
            return BatchStepType.TASKLET;
        }
        if (FlowStep.class.isAssignableFrom(stepClass)) {
            return BatchStepType.FLOW;
        }
        if (PartitionStep.class.isAssignableFrom(stepClass)) {
            return BatchStepType.PARTITION;
        }
        if (JobStep.class.isAssignableFrom(stepClass)) {
            return BatchStepType.JOB;
        }
        return BatchStepType.OTHER;
    }

    private static <T> T unwrap(T bean, Class<T> type) {
        Object target = AopProxyUtils.getSingletonTarget(bean);
        while (type.isInstance(target)) {
            bean = type.cast(target);
            target = AopProxyUtils.getSingletonTarget(bean);
        }
        return bean;
    }

    private static @Nullable Job findJobDelegate(Job job) {
        while (job instanceof GroupAwareJob) {
            // An unresolved proxy has no singleton target we can inspect.
            if (AopUtils.isAopProxy(job)) {
                return null;
            }

            Field field = ReflectionUtils.findField(GroupAwareJob.class, "delegate");
            if (field == null) {
                return null;
            }

            ReflectionUtils.makeAccessible(field);
            Object delegate = ReflectionUtils.getField(field, job);
            if (delegate instanceof Job) {
                job = unwrap((Job) delegate, Job.class);
                continue;
            }
            return null;
        }

        if (AopUtils.isAopProxy(job)) {
            return null;
        }
        return job;
    }
}
