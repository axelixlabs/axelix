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

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;

/**
 * Tracks active and completed executions of a Spring Batch job bean.
 *
 * @author Nikita Kirillov
 */
final class AxelixSpringBatchJobExecutionListener implements JobExecutionListener {

    private static final Logger log = LoggerFactory.getLogger(AxelixSpringBatchJobExecutionListener.class);

    private final String jobName;
    private final String beanName;
    private final SpringBatchExecutionHistory history;
    private final AxelixSpringBatchService<JobExecution> batchService;

    AxelixSpringBatchJobExecutionListener(
            SpringBatchExecutionHistory history,
            AxelixSpringBatchService<JobExecution> batchService,
            String beanName,
            String jobName) {
        this.history = history;
        this.batchService = batchService;
        this.beanName = beanName;
        this.jobName = jobName;
    }

    @Override
    public void beforeJob(@NonNull JobExecution execution) {
        if (jobName.equals(execution.getJobInstance().getJobName())) {
            batchService.started(beanName, execution);
        }
    }

    @Override
    public void afterJob(@NonNull JobExecution execution) {
        if (!jobName.equals(execution.getJobInstance().getJobName())) {
            return;
        }
        try {
            batchService.finished(beanName, execution);
            history.record(SpringBatchExecutionMapper.toJobExecution(beanName, execution));
        } catch (RuntimeException e) {
            log.warn("Cannot record Spring Batch job execution {}", execution.getId(), e);
        }
    }
}
