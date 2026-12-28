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
package com.axelixlabs.axelix.sbs.spring.autoconfiguration;

import org.springframework.batch.core.job.JobExecution;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.actuate.autoconfigure.endpoint.condition.ConditionalOnAvailableEndpoint;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

import com.axelixlabs.axelix.sbs.spring.autoconfiguration.annotations.AxelixAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.batch.AxelixSpringBatchEndpoint;
import com.axelixlabs.axelix.sbs.spring.core.batch.AxelixSpringBatchJobBeanPostProcessor;
import com.axelixlabs.axelix.sbs.spring.core.batch.AxelixSpringBatchService;
import com.axelixlabs.axelix.sbs.spring.core.batch.DefaultAxelixSpringBatchService;
import com.axelixlabs.axelix.sbs.spring.core.batch.DefaultSpringBatchJobLauncher;
import com.axelixlabs.axelix.sbs.spring.core.batch.SpringBatchExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.batch.SpringBatchJobLauncher;

/**
 * Auto-configuration for Axelix Spring Batch support.
 *
 * @author Nikita Kirillov
 */
@AxelixAutoConfiguration
@ConditionalOnClass(name = "org.springframework.batch.core.job.AbstractJob")
@ConditionalOnAvailableEndpoint(endpoint = AxelixSpringBatchEndpoint.class)
public class AxelixSpringBatchAutoConfiguration {

    @Bean
    public static SpringBatchExecutionHistory springBatchExecutionHistory() {
        return new SpringBatchExecutionHistory();
    }

    @Bean
    public static DefaultAxelixSpringBatchService axelixSpringBatchService(
            SpringBatchExecutionHistory springBatchExecutionHistory,
            ConfigurableListableBeanFactory beanFactory,
            SpringBatchJobLauncher jobLauncher) {
        return new DefaultAxelixSpringBatchService(springBatchExecutionHistory, beanFactory, jobLauncher);
    }

    @Bean
    public static AxelixSpringBatchJobBeanPostProcessor axelixSpringBatchJobBeanPostProcessor(
            AxelixSpringBatchService<JobExecution> axelixSpringBatchService) {
        return new AxelixSpringBatchJobBeanPostProcessor(axelixSpringBatchService);
    }

    @Bean
    public static SpringBatchJobLauncher springBatchJobLauncher() {
        return new DefaultSpringBatchJobLauncher();
    }

    @Bean
    public AxelixSpringBatchEndpoint axelixSpringBatchEndpoint(DefaultAxelixSpringBatchService batchService) {
        return new AxelixSpringBatchEndpoint(batchService);
    }
}
