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
package com.axelixlabs.axelix.sbs.spring.core.quartz;

import org.quartz.CronExpression;

import org.springframework.boot.actuate.endpoint.web.annotation.RestControllerEndpoint;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzJobs;
import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzSchedulers;
import com.axelixlabs.axelix.common.contract.quartz.QuartzCronExpressionValidationRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzCronExpressionValidationResponse;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobExecuteRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobPauseRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobResumeRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobsRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerCronExpressionModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerExecuteRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerIntervalModifyRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerParametersValidationResponse;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerPauseRequest;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerResumeRequest;

/**
 * Custom Actuator endpoint that provides Quartz schedulers and jobs.
 *
 * @author Nikita Kirillov
 */
@RestControllerEndpoint(id = "axelix-quartz")
public class AxelixQuartzEndpoint {

    private final AxelixQuartzService quartzService;

    public AxelixQuartzEndpoint(AxelixQuartzService quartzService) {
        this.quartzService = quartzService;
    }

    @GetMapping
    public InstanceQuartzSchedulers getQuartzSchedulers() {
        return quartzService.getQuartzSchedulers();
    }

    @PostMapping("/validateCronExpression")
    public ResponseEntity<QuartzCronExpressionValidationResponse> validateCronExpression(
            @RequestBody QuartzCronExpressionValidationRequest request) {
        if (request.getCronExpression() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(new QuartzCronExpressionValidationResponse()
                .valid(CronExpression.isValidExpression(request.getCronExpression())));
    }

    @PostMapping("/jobs")
    public ResponseEntity<InstanceQuartzJobs> getQuartzJobs(@RequestBody QuartzJobsRequest request) {
        if (request.getSchedulerName() == null) {
            return ResponseEntity.badRequest().build();
        }
        InstanceQuartzJobs jobs = quartzService.getQuartzJobs(request.getSchedulerName());
        return jobs == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(jobs);
    }

    @PostMapping("/execute")
    public ResponseEntity<Void> executeQuartzJob(@RequestBody QuartzJobExecuteRequest request) {
        if (request.getSchedulerName() == null || request.getJobName() == null || request.getJobGroup() == null) {
            return ResponseEntity.badRequest().build();
        }
        boolean updated =
                quartzService.executeQuartzJob(request.getSchedulerName(), request.getJobName(), request.getJobGroup());
        return updated
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/validateTriggerParameters")
    public ResponseEntity<QuartzTriggerParametersValidationResponse> validateQuartzTriggerParameters(
            @RequestBody QuartzTriggerExecuteRequest request) {
        return ResponseEntity.ok(quartzService.validateQuartzTriggerParameters(
                request.getSchedulerName(),
                request.getTriggerName(),
                request.getTriggerGroup(),
                request.getParameters()));
    }

    @PostMapping("/executeTrigger")
    public ResponseEntity<Void> executeQuartzTrigger(@RequestBody QuartzTriggerExecuteRequest request) {
        try {
            boolean executed = quartzService.executeQuartzTrigger(
                    request.getSchedulerName(),
                    request.getTriggerName(),
                    request.getTriggerGroup(),
                    request.getParameters());
            return executed
                    ? ResponseEntity.noContent().build()
                    : ResponseEntity.notFound().build();
        } catch (QuartzTriggerParameterException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/pauseTrigger")
    public ResponseEntity<Void> pauseQuartzTrigger(@RequestBody QuartzTriggerPauseRequest request) {
        if (request.getSchedulerName() == null
                || request.getTriggerName() == null
                || request.getTriggerGroup() == null) {
            return ResponseEntity.badRequest().build();
        }
        boolean updated = quartzService.pauseQuartzTrigger(
                request.getSchedulerName(), request.getTriggerName(), request.getTriggerGroup());
        return updated
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/pauseJob")
    public ResponseEntity<Void> pauseQuartzJob(@RequestBody QuartzJobPauseRequest request) {
        if (request.getSchedulerName() == null || request.getJobName() == null || request.getJobGroup() == null) {
            return ResponseEntity.badRequest().build();
        }
        boolean updated =
                quartzService.pauseQuartzJob(request.getSchedulerName(), request.getJobName(), request.getJobGroup());
        return updated
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/resumeTrigger")
    public ResponseEntity<Void> resumeQuartzTrigger(@RequestBody QuartzTriggerResumeRequest request) {
        if (request.getSchedulerName() == null
                || request.getTriggerName() == null
                || request.getTriggerGroup() == null) {
            return ResponseEntity.badRequest().build();
        }
        boolean updated = quartzService.resumeQuartzTrigger(
                request.getSchedulerName(), request.getTriggerName(), request.getTriggerGroup());
        return updated
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/resumeJob")
    public ResponseEntity<Void> resumeQuartzJob(@RequestBody QuartzJobResumeRequest request) {
        if (request.getSchedulerName() == null || request.getJobName() == null || request.getJobGroup() == null) {
            return ResponseEntity.badRequest().build();
        }
        boolean updated =
                quartzService.resumeQuartzJob(request.getSchedulerName(), request.getJobName(), request.getJobGroup());
        return updated
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/modify/cron-expression")
    public ResponseEntity<Void> modifyQuartzTriggerCronExpression(
            @RequestBody QuartzTriggerCronExpressionModifyRequest request) {
        String cronExpression = request.getCronExpression();
        if (!CronExpression.isValidExpression(cronExpression)) {
            return ResponseEntity.badRequest().build();
        }
        try {
            boolean updated = quartzService.modifyQuartzTriggerCronExpression(
                    request.getSchedulerName(), request.getTriggerName(), request.getTriggerGroup(), cronExpression);
            return updated
                    ? ResponseEntity.noContent().build()
                    : ResponseEntity.notFound().build();
        } catch (QuartzTriggerModificationException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/modify/interval")
    public ResponseEntity<Void> modifyQuartzTriggerInterval(@RequestBody QuartzTriggerIntervalModifyRequest request) {
        try {
            boolean updated = quartzService.modifyQuartzTriggerInterval(
                    request.getSchedulerName(),
                    request.getTriggerName(),
                    request.getTriggerGroup(),
                    request.getIntervalMillis());
            return updated
                    ? ResponseEntity.noContent().build()
                    : ResponseEntity.notFound().build();
        } catch (QuartzTriggerModificationException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
