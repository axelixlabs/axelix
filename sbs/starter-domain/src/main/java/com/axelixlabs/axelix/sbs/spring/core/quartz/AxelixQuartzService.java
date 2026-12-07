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

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzJobs;
import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzSchedulers;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerParametersValidationResponse;

/**
 * Provides Quartz schedulers and jobs.
 *
 * @author Nikita Kirillov
 */
public interface AxelixQuartzService {

    /**
     * @return metadata of available schedulers; schedulers whose metadata cannot be retrieved are skipped.
     */
    InstanceQuartzSchedulers getQuartzSchedulers();

    /**
     * @param schedulerName the scheduler name.
     * @return the scheduler metadata, or {@code null} if no available scheduler has the given name.
     * @throws QuartzAccessException if the metadata cannot be retrieved.
     */
    @Nullable
    InstanceQuartzJobs getQuartzJobs(String schedulerName);

    /**
     * Requests an immediate job execution without changing its stored data or schedule.
     *
     * @param schedulerName the scheduler name.
     * @param jobName the job name.
     * @param jobGroup the job group.
     * @return {@code true} if execution was requested, or {@code false} if the scheduler or job was not found.
     * @throws QuartzAccessException if the execution cannot be requested.
     */
    boolean executeQuartzJob(String schedulerName, String jobName, String jobGroup);

    /**
     * Validates trigger parameter overrides without requesting execution or changing stored data.
     *
     * @param schedulerName the scheduler name.
     * @param triggerName the trigger name.
     * @param triggerGroup the trigger group.
     * @param parameters overrides for existing scalar trigger parameters.
     * @return the validation result, including a failure when the scheduler or trigger is missing.
     * @throws QuartzAccessException if the trigger cannot be read.
     */
    QuartzTriggerParametersValidationResponse validateQuartzTriggerParameters(
            String schedulerName, String triggerName, String triggerGroup, Map<String, String> parameters);

    /**
     * Requests an immediate job execution with a trigger's parameters and one-time overrides.
     * Stored parameters and schedules are unchanged.
     *
     * @param schedulerName the scheduler name.
     * @param triggerName the trigger name.
     * @param triggerGroup the trigger group.
     * @param parameters overrides for existing scalar trigger parameters.
     * @return whether execution was requested; false if the scheduler or trigger was not found.
     * @throws QuartzTriggerParameterException if an override is unsupported or invalid.
     * @throws QuartzAccessException if the execution cannot be requested.
     */
    boolean executeQuartzTrigger(
            String schedulerName, String triggerName, String triggerGroup, Map<String, String> parameters);

    /**
     * Pauses a trigger without deleting it or interrupting a running job.
     *
     * @param schedulerName the scheduler name.
     * @param triggerName the trigger name.
     * @param triggerGroup the trigger group.
     * @return {@code true} if found and paused, or {@code false} if the scheduler or trigger was not found.
     * @throws QuartzAccessException if the trigger cannot be paused.
     */
    boolean pauseQuartzTrigger(String schedulerName, String triggerName, String triggerGroup);

    /**
     * Pauses all triggers associated with a job.
     *
     * @param schedulerName the scheduler name.
     * @param jobName the job name.
     * @param jobGroup the job group.
     * @return {@code true} if the job was found and paused; {@code false} if the scheduler or job was not found.
     * @throws QuartzAccessException if the job cannot be paused.
     */
    boolean pauseQuartzJob(String schedulerName, String jobName, String jobGroup);

    /**
     * Resumes a paused trigger.
     *
     * @param schedulerName the scheduler name.
     * @param triggerName the trigger name.
     * @param triggerGroup the trigger group.
     * @return {@code true} if found and resumed, or {@code false} if the scheduler or trigger was not found.
     * @throws QuartzAccessException if the trigger cannot be resumed.
     */
    boolean resumeQuartzTrigger(String schedulerName, String triggerName, String triggerGroup);

    /**
     * Resumes all triggers associated with a job.
     *
     * @param schedulerName the scheduler name.
     * @param jobName the job name.
     * @param jobGroup the job group.
     * @return {@code true} if the job was found and resumed; {@code false} if the scheduler or job was not found.
     * @throws QuartzAccessException if the job cannot be resumed.
     */
    boolean resumeQuartzJob(String schedulerName, String jobName, String jobGroup);

    /**
     * Updates the cron expression of an existing cron trigger.
     *
     * @param schedulerName the scheduler name.
     * @param triggerName the trigger name.
     * @param triggerGroup the trigger group.
     * @param cronExpression the replacement cron expression.
     * @return {@code true} if the trigger was updated, or {@code false} if it was not found.
     * @throws QuartzTriggerModificationException if the trigger type or cron expression is not supported.
     * @throws QuartzAccessException if the schedule cannot be updated.
     */
    boolean modifyQuartzTriggerCronExpression(
            String schedulerName, String triggerName, String triggerGroup, String cronExpression);

    /**
     * Updates the interval of an infinitely repeating simple trigger.
     *
     * @param schedulerName the scheduler name.
     * @param triggerName the trigger name.
     * @param triggerGroup the trigger group.
     * @param intervalMillis the positive replacement interval in milliseconds, validated by the caller.
     * @return {@code true} if the trigger was updated, or {@code false} if it was not found.
     * @throws QuartzTriggerModificationException if the trigger is not an infinitely repeating simple trigger.
     * @throws QuartzAccessException if the schedule cannot be updated.
     */
    boolean modifyQuartzTriggerInterval(
            String schedulerName, String triggerName, String triggerGroup, long intervalMillis);
}
