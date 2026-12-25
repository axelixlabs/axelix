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

import com.axelixlabs.axelix.common.contract.batch.BatchJob;
import com.axelixlabs.axelix.common.contract.batch.InstanceSpringBatchJobs;

/**
 * Provides the Spring Batch jobs and their active executions in this application instance.
 *
 * @param <E> the execution type used by the starter's Spring Batch version
 * @author Nikita Kirillov
 */
public interface AxelixSpringBatchService<E> {

    /**
     * Registers an initialized job bean or refreshes its definition while retaining active executions.
     */
    void register(BatchJob definition);

    /**
     * Tracks an execution that has started in the local process for the given job bean.
     */
    void started(String beanName, E execution);

    /**
     * Stops tracking the execution object previously supplied to {@link #started} and records its history.
     */
    void finished(String beanName, E execution);

    /**
     * Returns the local job definitions and their currently active executions.
     */
    InstanceSpringBatchJobs getBatchJobs();
}
