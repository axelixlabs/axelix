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

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.repository.JobRepository;

/**
 * Launches local job beans asynchronously using their own Batch repository.
 *
 * @author Nikita Kirillov
 */
public interface SpringBatchJobLauncher {

    /**
     * Submits the job to the executor and returns the execution created by Batch.
     *
     * @throws InvalidSpringBatchJobParametersException if the job rejects the parameters
     * @throws SpringBatchJobLaunchConflictException if the job instance is already running, has completed, or cannot be restarted
     * @throws SpringBatchLaunchRejectedException if a worker cannot be reserved before creating the execution
     */
    JobExecution launch(Job job, JobRepository repository, JobParameters parameters)
            throws InvalidSpringBatchJobParametersException, SpringBatchJobLaunchConflictException,
                    SpringBatchLaunchRejectedException;
}
