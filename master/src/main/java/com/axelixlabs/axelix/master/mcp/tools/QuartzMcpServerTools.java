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
package com.axelixlabs.axelix.master.mcp.tools;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.common.contract.quartz.QuartzCronExpressionValidationRequest;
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
import com.axelixlabs.axelix.common.domain.http.HttpPayload;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobsResponse;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoint;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoints;
import com.axelixlabs.axelix.master.domain.QuartzExecutionHistoryFilter;
import com.axelixlabs.axelix.master.domain.http.NoHttpPayload;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.mcp.McpEndpoints;
import com.axelixlabs.axelix.master.service.quartz.QuartzService;
import com.axelixlabs.axelix.master.service.serde.JacksonMessageSerializationStrategy;
import com.axelixlabs.axelix.master.service.transport.EndpointInvoker;

/**
 * MCP tools for managing Quartz jobs and triggers.
 *
 * @author Nikita Kirillov
 */
@Service
public class QuartzMcpServerTools {

    private final EndpointInvoker endpointInvoker;
    private final JacksonMessageSerializationStrategy serializationStrategy;
    private final QuartzService quartzService;

    public QuartzMcpServerTools(
            EndpointInvoker endpointInvoker,
            JacksonMessageSerializationStrategy serializationStrategy,
            QuartzService quartzService) {
        this.endpointInvoker = endpointInvoker;
        this.serializationStrategy = serializationStrategy;
        this.quartzService = quartzService;
    }

    @McpTool(
            name = McpEndpoints.QUARTZ_SCHEDULERS_TOOL_NAME,
            title = "Quartz Schedulers",
            description = """
                    List Quartz schedulers and their runtime metadata on one instance. Use getInstances first to find its ID.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Quartz Schedulers",
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public String getInstanceQuartzSchedulers(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId) {
        return new String(
                endpointInvoker.invoke(
                        InstanceId.of(instanceId), ActuatorEndpoints.GET_QUARTZ_SCHEDULERS, NoHttpPayload.INSTANCE),
                StandardCharsets.UTF_8);
    }

    @McpTool(
            name = McpEndpoints.QUARTZ_JOBS_TOOL_NAME,
            title = "Quartz Jobs",
            description = """
                    List jobs, their triggers and editable parameters, success rates and currently executing jobs in one scheduler.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Quartz Jobs",
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public QuartzJobsResponse getInstanceQuartzJobs(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName) {
        return quartzService.getQuartzJobs(
                InstanceId.of(instanceId), new QuartzJobsRequest().schedulerName(schedulerName));
    }

    @McpTool(
            name = McpEndpoints.QUARTZ_EXECUTION_HISTORY_TOOL_NAME,
            title = "Quartz Job Execution History",
            description = """
                    Read a job's execution history across all instances of its application.
                    Filters affect the table and totalExecutions; summary and
                    failuresByErrorType cover the full job history.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Quartz Job Execution History",
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public QuartzJobExecutionHistoryResponse getQuartzJobExecutionHistory(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact job name from getInstanceQuartzJobs") String jobName,
            @McpToolParam(description = "The exact job group") String jobGroup,
            @McpToolParam(required = false, description = "The execution type, or omit for all types.") @Nullable
                    QuartzJobExecutionType type,
            @McpToolParam(required = false, description = "Filter by trigger name; provide its group too.") @Nullable
                    String triggerName,
            @McpToolParam(required = false, description = "Filter by trigger group; provide its name too.") @Nullable
                    String triggerGroup,
            @McpToolParam(required = false, description = "Return only failed executions. Defaults to false.") @Nullable
                    Boolean failedOnly,
            @McpToolParam(required = false, description = "Zero-based page number. Defaults to 0.") @Nullable
                    Integer page,
            @McpToolParam(required = false, description = "Executions per page, at least 1. Defaults to 30.") @Nullable
                    Integer size) {
        return quartzService.getExecutionHistory(
                InstanceId.of(instanceId),
                schedulerName,
                jobName,
                jobGroup,
                new QuartzExecutionHistoryFilter(type, triggerName, triggerGroup, Boolean.TRUE.equals(failedOnly)),
                page == null ? 0 : page,
                size == null ? 30 : size);
    }

    @McpTool(
            name = McpEndpoints.DELETE_QUARTZ_EXECUTION_HISTORY_TOOL_NAME,
            title = "Delete Quartz Job Execution History",
            description = """
                    Delete a job's stored history across all application instances. Recent executions still reported by starters may reappear. Use only when the user requests deletion.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Delete Quartz Job Execution History",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = true,
                            openWorldHint = false))
    public void deleteQuartzJobExecutionHistory(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact job name from getInstanceQuartzJobs") String jobName,
            @McpToolParam(description = "The exact job group") String jobGroup) {
        quartzService.deleteExecutionHistory(InstanceId.of(instanceId), schedulerName, jobName, jobGroup);
    }

    @McpTool(
            name = McpEndpoints.EXECUTE_QUARTZ_JOB_TOOL_NAME,
            title = "Execute Quartz Job",
            description = """
                    Run a Quartz job immediately on the selected instance. Each call requests another execution; it does not change the stored schedule.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Execute Quartz Job",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = false,
                            openWorldHint = false))
    public void executeQuartzJob(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact job name from getInstanceQuartzJobs") String jobName,
            @McpToolParam(description = "The exact job group") String jobGroup) {
        invokeMutation(
                instanceId,
                ActuatorEndpoints.EXECUTE_QUARTZ_JOB,
                new QuartzJobExecuteRequest()
                        .schedulerName(schedulerName)
                        .jobName(jobName)
                        .jobGroup(jobGroup));
    }

    @McpTool(
            name = McpEndpoints.EXECUTE_QUARTZ_TRIGGER_TOOL_NAME,
            title = "Execute Quartz Trigger",
            description = """
                    Run the job associated with a trigger, using its stored parameters and optional one-time overrides.
                     The stored trigger and schedule are unchanged. Each call requests another execution.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Execute Quartz Trigger",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = false,
                            openWorldHint = false))
    public void executeQuartzTrigger(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact trigger name from getInstanceQuartzJobs") String triggerName,
            @McpToolParam(description = "The exact trigger group") String triggerGroup,
            @McpToolParam(
                            description =
                                    "One-time overrides of existing editable trigger parameters, as strings. Use an empty map for stored values.")
                    Map<String, String> parameters) {
        quartzService.executeQuartzTrigger(
                InstanceId.of(instanceId),
                new QuartzTriggerExecuteRequest()
                        .schedulerName(schedulerName)
                        .triggerName(triggerName)
                        .triggerGroup(triggerGroup)
                        .parameters(parameters));
    }

    @McpTool(
            name = McpEndpoints.PAUSE_QUARTZ_JOB_TOOL_NAME,
            title = "Pause Quartz Job",
            description = """
                    Pause all triggers belonging to this job. Executions already running are not interrupted.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Pause Quartz Job",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = true,
                            openWorldHint = false))
    public void pauseQuartzJob(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact job name from getInstanceQuartzJobs") String jobName,
            @McpToolParam(description = "The exact job group") String jobGroup) {
        invokeMutation(
                instanceId,
                ActuatorEndpoints.PAUSE_QUARTZ_JOB,
                new QuartzJobPauseRequest()
                        .schedulerName(schedulerName)
                        .jobName(jobName)
                        .jobGroup(jobGroup));
    }

    @McpTool(
            name = McpEndpoints.RESUME_QUARTZ_JOB_TOOL_NAME,
            title = "Resume Quartz Job",
            description = """
                    Resume the triggers belonging to this job. Quartz may apply their misfire policies.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Resume Quartz Job",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = true,
                            openWorldHint = false))
    public void resumeQuartzJob(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact job name from getInstanceQuartzJobs") String jobName,
            @McpToolParam(description = "The exact job group") String jobGroup) {
        invokeMutation(
                instanceId,
                ActuatorEndpoints.RESUME_QUARTZ_JOB,
                new QuartzJobResumeRequest()
                        .schedulerName(schedulerName)
                        .jobName(jobName)
                        .jobGroup(jobGroup));
    }

    @McpTool(
            name = McpEndpoints.PAUSE_QUARTZ_TRIGGER_TOOL_NAME,
            title = "Pause Quartz Trigger",
            description = """
                    Pause one trigger. Executions already running are not interrupted.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Pause Quartz Trigger",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = true,
                            openWorldHint = false))
    public void pauseQuartzTrigger(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact trigger name from getInstanceQuartzJobs") String triggerName,
            @McpToolParam(description = "The exact trigger group") String triggerGroup) {
        invokeMutation(
                instanceId,
                ActuatorEndpoints.PAUSE_QUARTZ_TRIGGER,
                new QuartzTriggerPauseRequest()
                        .schedulerName(schedulerName)
                        .triggerName(triggerName)
                        .triggerGroup(triggerGroup));
    }

    @McpTool(
            name = McpEndpoints.RESUME_QUARTZ_TRIGGER_TOOL_NAME,
            title = "Resume Quartz Trigger",
            description = """
                    Resume one trigger. Quartz may apply its misfire policy.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Resume Quartz Trigger",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = true,
                            openWorldHint = false))
    public void resumeQuartzTrigger(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact trigger name from getInstanceQuartzJobs") String triggerName,
            @McpToolParam(description = "The exact trigger group") String triggerGroup) {
        invokeMutation(
                instanceId,
                ActuatorEndpoints.RESUME_QUARTZ_TRIGGER,
                new QuartzTriggerResumeRequest()
                        .schedulerName(schedulerName)
                        .triggerName(triggerName)
                        .triggerGroup(triggerGroup));
    }

    @McpTool(
            name = McpEndpoints.MODIFY_QUARTZ_TRIGGER_CRON_EXPRESSION_TOOL_NAME,
            title = "Modify Quartz Trigger Cron Expression",
            description = """
                    Change the expression of a CronTrigger. The replacement starts at the instance's current time.
                     An individually paused trigger may resume; a trigger group pause remains effective.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Modify Quartz Trigger Cron Expression",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = false,
                            openWorldHint = false))
    public void modifyQuartzTriggerCronExpression(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact trigger name from getInstanceQuartzJobs") String triggerName,
            @McpToolParam(description = "The exact trigger group") String triggerGroup,
            @McpToolParam(description = "The new Quartz cron expression") String cronExpression) {
        quartzService.modifyQuartzTriggerCronExpression(
                InstanceId.of(instanceId),
                new QuartzTriggerCronExpressionModifyRequest()
                        .schedulerName(schedulerName)
                        .triggerName(triggerName)
                        .triggerGroup(triggerGroup)
                        .cronExpression(cronExpression));
    }

    @McpTool(
            name = McpEndpoints.MODIFY_QUARTZ_TRIGGER_INTERVAL_TOOL_NAME,
            title = "Modify Quartz Trigger Interval",
            description = """
                    Change the interval of a SimpleTrigger in milliseconds. The replacement starts
                     at the instance's current time and may execute immediately.
                     An individual pause may be lost; a trigger group pause remains effective.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Modify Quartz Trigger Interval",
                            readOnlyHint = false,
                            destructiveHint = true,
                            idempotentHint = false,
                            openWorldHint = false))
    public void modifyQuartzTriggerInterval(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact trigger name from getInstanceQuartzJobs") String triggerName,
            @McpToolParam(description = "The exact trigger group") String triggerGroup,
            @McpToolParam(description = "The new interval in milliseconds, greater than zero") long intervalMillis) {
        quartzService.modifyQuartzTriggerInterval(
                InstanceId.of(instanceId),
                new QuartzTriggerIntervalModifyRequest()
                        .schedulerName(schedulerName)
                        .triggerName(triggerName)
                        .triggerGroup(triggerGroup)
                        .intervalMillis(intervalMillis));
    }

    @McpTool(
            name = McpEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION_TOOL_NAME,
            title = "Validate Quartz Cron Expression",
            description = """
                    Check a cron expression using the Quartz version on the selected instance without changing a trigger.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Validate Quartz Cron Expression",
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public String validateQuartzCronExpression(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The Quartz cron expression to validate") String cronExpression) {
        HttpPayload payload = HttpPayload.json(serializationStrategy.serialize(
                new QuartzCronExpressionValidationRequest().cronExpression(cronExpression)));
        return new String(
                endpointInvoker.invoke(
                        InstanceId.of(instanceId), ActuatorEndpoints.VALIDATE_QUARTZ_CRON_EXPRESSION, payload),
                StandardCharsets.UTF_8);
    }

    @McpTool(
            name = McpEndpoints.VALIDATE_QUARTZ_TRIGGER_PARAMETERS_TOOL_NAME,
            title = "Validate Quartz Trigger Parameters",
            description = """
                    Validate the selected trigger and one-time parameter overrides without executing a job.
                     Checks existing keys and type conversion, not job-specific business rules.
                     Execution independently revalidates the request.
                    """,
            annotations =
                    @McpAnnotations(
                            title = "Validate Quartz Trigger Parameters",
                            readOnlyHint = true,
                            destructiveHint = false,
                            idempotentHint = true,
                            openWorldHint = false))
    public QuartzTriggerParametersValidationResponse validateQuartzTriggerParameters(
            @McpToolParam(description = "The instance ID from getInstances") String instanceId,
            @McpToolParam(description = "The exact scheduler name from getInstanceQuartzSchedulers")
                    String schedulerName,
            @McpToolParam(description = "The exact trigger name from getInstanceQuartzJobs") String triggerName,
            @McpToolParam(description = "The exact trigger group") String triggerGroup,
            @McpToolParam(
                            description =
                                    "One-time overrides of existing editable trigger parameters, as strings. Use an empty map for stored values.")
                    Map<String, String> parameters) {
        return quartzService.validateQuartzTriggerParameters(
                InstanceId.of(instanceId),
                new QuartzTriggerExecuteRequest()
                        .schedulerName(schedulerName)
                        .triggerName(triggerName)
                        .triggerGroup(triggerGroup)
                        .parameters(parameters));
    }

    private void invokeMutation(String instanceId, ActuatorEndpoint endpoint, Object request) {
        HttpPayload payload = HttpPayload.json(serializationStrategy.serialize(request));
        endpointInvoker.invokeNoValue(InstanceId.of(instanceId), endpoint, payload);
    }
}
