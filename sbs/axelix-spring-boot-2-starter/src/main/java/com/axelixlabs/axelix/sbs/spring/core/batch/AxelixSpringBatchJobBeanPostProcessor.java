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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.configuration.support.GroupAwareJob;
import org.springframework.batch.core.job.AbstractJob;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.util.ReflectionUtils;

/**
 * Adds the execution history listener to Spring Batch job beans.
 *
 * @author Nikita Kirillov
 */
public final class AxelixSpringBatchJobBeanPostProcessor implements BeanPostProcessor {

    private final SpringBatchExecutionHistory history;

    public AxelixSpringBatchJobBeanPostProcessor(SpringBatchExecutionHistory history) {
        this.history = history;
    }

    @Override
    public Object postProcessAfterInitialization(@NonNull Object bean, @NonNull String beanName) {
        if (bean instanceof Job) {
            Job target = unwrap((Job) bean);
            AbstractJob standardJob = findStandardJob(target);

            if (standardJob != null) {
                standardJob.registerJobExecutionListener(
                        new AxelixSpringBatchJobExecutionListener(history, beanName, target.getName()));
            }
        }

        return bean;
    }

    private static Job unwrap(Job job) {
        Object target = AopProxyUtils.getSingletonTarget(job);
        while (target instanceof Job) {
            job = (Job) target;
            target = AopProxyUtils.getSingletonTarget(job);
        }
        return job;
    }

    private static @Nullable AbstractJob findStandardJob(Job job) {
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
                job = unwrap((Job) delegate);
                continue;
            }
            return null;
        }

        if (AopUtils.isAopProxy(job)) {
            return null;
        }
        return job instanceof AbstractJob ? (AbstractJob) job : null;
    }
}
