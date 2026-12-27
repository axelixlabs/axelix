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
package com.axelixlabs.axelix.master.api.external.endpoint.instance;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import com.axelixlabs.axelix.master.api.external.ApiPaths;
import com.axelixlabs.axelix.master.api.external.ExternalApiRestController;
import com.axelixlabs.axelix.master.api.external.response.springbatch.SpringBatchExecutionHistoryResponse;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoints;
import com.axelixlabs.axelix.master.domain.http.NoHttpPayload;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.batch.SpringBatchExecutionHistoryService;
import com.axelixlabs.axelix.master.service.transport.EndpointInvoker;

/**
 * The API for retrieving Spring Batch jobs and job execution history.
 *
 * @author Nikita Kirillov
 */
@ExternalApiRestController
public class SpringBatchApi {

    private final EndpointInvoker endpointInvoker;
    private final SpringBatchExecutionHistoryService springBatchExecutionHistoryService;

    public SpringBatchApi(
            EndpointInvoker endpointInvoker, SpringBatchExecutionHistoryService springBatchExecutionHistoryService) {
        this.endpointInvoker = endpointInvoker;
        this.springBatchExecutionHistoryService = springBatchExecutionHistoryService;
    }

    @GetMapping(path = ApiPaths.SpringBatchApi.JOBS)
    public ResponseEntity<byte[]> getJobs(@PathVariable("instanceId") String instanceId) {
        byte[] body = endpointInvoker.invoke(
                InstanceId.of(instanceId), ActuatorEndpoints.GET_SPRING_BATCH_JOBS, NoHttpPayload.INSTANCE);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }

    /**
     * @param instanceId an instance of the application whose job history is requested.
     * @param beanName   the name of the Spring bean that defines the job.
     * @param jobName    the Spring Batch job name.
     * @param page       the zero-based number of the page.
     * @param size       the maximum number of executions on a page, at least 1.
     * @return a page of executions for the requested job across the application's instances, most recent first.
     */
    @GetMapping(path = ApiPaths.SpringBatchApi.EXECUTION_HISTORY)
    public SpringBatchExecutionHistoryResponse getExecutionHistory(
            @PathVariable("instanceId") String instanceId,
            @RequestParam("beanName") String beanName,
            @RequestParam("jobName") String jobName,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "30") int size) {
        return springBatchExecutionHistoryService.findHistory(InstanceId.of(instanceId), beanName, jobName, page, size);
    }
}
