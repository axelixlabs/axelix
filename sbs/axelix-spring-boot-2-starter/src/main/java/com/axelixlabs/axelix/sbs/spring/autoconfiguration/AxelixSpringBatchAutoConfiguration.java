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

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

import com.axelixlabs.axelix.sbs.spring.autoconfiguration.annotations.AxelixAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.batch.AxelixSpringBatchJobBeanPostProcessor;
import com.axelixlabs.axelix.sbs.spring.core.batch.SpringBatchExecutionHistory;

/**
 * Enables collection of Spring Batch execution history when Batch is on the classpath.
 *
 * @author Nikita Kirillov
 */
@AxelixAutoConfiguration
@ConditionalOnClass(name = "org.springframework.batch.core.job.AbstractJob")
public class AxelixSpringBatchAutoConfiguration {

    @Bean
    static SpringBatchExecutionHistory springBatchExecutionHistory() {
        return new SpringBatchExecutionHistory();
    }

    @Bean
    static AxelixSpringBatchJobBeanPostProcessor axelixSpringBatchJobBeanPostProcessor(
            SpringBatchExecutionHistory history) {
        return new AxelixSpringBatchJobBeanPostProcessor(history);
    }
}
