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

import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.launch.NoSuchJobException;
import org.springframework.boot.actuate.endpoint.web.annotation.RestControllerEndpoint;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.axelixlabs.axelix.common.contract.batch.InstanceSpringBatchJobs;
import com.axelixlabs.axelix.common.contract.batch.SpringBatchJobExecuteRequest;

/**
 * Axelix Actuator endpoint for Spring Batch.
 *
 * @author Nikita Kirillov
 */
@RestControllerEndpoint(id = "axelix-spring-batch")
public class AxelixSpringBatchEndpoint {

    private final DefaultAxelixSpringBatchService springBatchService;

    public AxelixSpringBatchEndpoint(DefaultAxelixSpringBatchService springBatchService) {
        this.springBatchService = springBatchService;
    }

    @GetMapping
    public InstanceSpringBatchJobs getBatchJobs() {
        return springBatchService.getBatchJobs();
    }

    @PostMapping("/execute")
    public ResponseEntity<Execution> executeJob(@RequestBody SpringBatchJobExecuteRequest request) {
        try {
            JobExecution execution = springBatchService.executeJob(request);
            return ResponseEntity.accepted()
                    .body(new Execution(execution.getId(), execution.getStatus().name()));
        } catch (InvalidSpringBatchJobParametersException e) {
            return ResponseEntity.badRequest().build();
        } catch (NoSuchJobException e) {
            return ResponseEntity.notFound().build();
        } catch (UnsupportedSpringBatchJobRepositoryException | SpringBatchJobLaunchConflictException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        } catch (SpringBatchLaunchRejectedException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    public record Execution(long executionId, String status) {}
}
