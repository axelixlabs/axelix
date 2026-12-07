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

import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobExecutionContext;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.SimpleTrigger;
import org.quartz.Trigger;
import org.quartz.TriggerKey;
import org.quartz.impl.matchers.GroupMatcher;
import org.quartz.spi.MutableTrigger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzJobs;
import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzSchedulers;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJob;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobCurrentExecution;
import com.axelixlabs.axelix.common.contract.quartz.QuartzSchedulerMetadata;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTrigger;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerParametersValidationResponse;

/**
 * Default implementation of {@link AxelixQuartzService}.
 *
 * @author Nikita Kirillov
 */
public class DefaultAxelixQuartzService implements AxelixQuartzService {

    private static final Logger logger = LoggerFactory.getLogger(DefaultAxelixQuartzService.class);

    private final List<Scheduler> schedulers;
    private final AxelixQuartzAssembler quartzAssembler;

    public DefaultAxelixQuartzService(List<Scheduler> schedulers, AxelixQuartzAssembler quartzAssembler) {
        this.schedulers = schedulers;
        this.quartzAssembler = quartzAssembler;
    }

    @Override
    public InstanceQuartzSchedulers getQuartzSchedulers() {
        List<QuartzSchedulerMetadata> schedulerMetadata = new ArrayList<>();
        for (Scheduler scheduler : schedulers) {
            try {
                schedulerMetadata.add(quartzAssembler.assembleSchedulerMetadata(scheduler.getMetaData()));
            } catch (SchedulerException e) {
                logger.warn("Could not retrieve Quartz scheduler metadata", e);
            }
        }
        return new InstanceQuartzSchedulers().schedulers(schedulerMetadata);
    }

    @Override
    public @Nullable InstanceQuartzJobs getQuartzJobs(String schedulerName) {
        Scheduler scheduler = findScheduler(schedulerName);
        return scheduler == null ? null : getSchedulerJobs(scheduler);
    }

    @Override
    public boolean executeQuartzJob(String schedulerName, String jobName, String jobGroup) {
        Scheduler scheduler = findScheduler(schedulerName);
        if (scheduler == null) {
            return false;
        }
        try {
            JobKey jobKey = JobKey.jobKey(jobName, jobGroup);
            if (!scheduler.checkExists(jobKey)) {
                return false;
            }
            scheduler.triggerJob(jobKey, quartzAssembler.assembleManualExecutionData());
            return true;
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not request Quartz job execution", e);
        }
    }

    @Override
    public QuartzTriggerParametersValidationResponse validateQuartzTriggerParameters(
            String schedulerName, String triggerName, String triggerGroup, Map<String, String> parameters) {
        Scheduler scheduler = findScheduler(schedulerName);
        if (scheduler == null) {
            return new QuartzTriggerParametersValidationResponse().valid(false).message("Quartz scheduler not found");
        }
        try {
            Trigger trigger = scheduler.getTrigger(TriggerKey.triggerKey(triggerName, triggerGroup));
            if (trigger == null) {
                return new QuartzTriggerParametersValidationResponse()
                        .valid(false)
                        .message("Quartz trigger not found");
            }
            AxelixQuartzUtils.convertTriggerParameters(trigger.getJobDataMap(), parameters);
            return new QuartzTriggerParametersValidationResponse().valid(true);
        } catch (QuartzTriggerParameterException e) {
            return new QuartzTriggerParametersValidationResponse().valid(false).message(e.getMessage());
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not validate Quartz trigger parameters", e);
        }
    }

    @Override
    public boolean executeQuartzTrigger(
            String schedulerName, String triggerName, String triggerGroup, Map<String, String> parameters) {
        Scheduler scheduler = findScheduler(schedulerName);
        if (scheduler == null) {
            return false;
        }
        try {
            Trigger trigger = scheduler.getTrigger(TriggerKey.triggerKey(triggerName, triggerGroup));
            if (trigger == null) {
                return false;
            }
            JobDataMap data =
                    new JobDataMap(AxelixQuartzUtils.convertTriggerParameters(trigger.getJobDataMap(), parameters));
            data.putAll(quartzAssembler.assembleManualExecutionData());
            scheduler.triggerJob(trigger.getJobKey(), data);
            return true;
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not request Quartz trigger execution", e);
        }
    }

    @Override
    public boolean pauseQuartzTrigger(String schedulerName, String triggerName, String triggerGroup) {
        return setQuartzTriggerPaused(schedulerName, triggerName, triggerGroup, true);
    }

    @Override
    public boolean pauseQuartzJob(String schedulerName, String jobName, String jobGroup) {
        return setQuartzJobPaused(schedulerName, jobName, jobGroup, true);
    }

    @Override
    public boolean resumeQuartzTrigger(String schedulerName, String triggerName, String triggerGroup) {
        return setQuartzTriggerPaused(schedulerName, triggerName, triggerGroup, false);
    }

    @Override
    public boolean resumeQuartzJob(String schedulerName, String jobName, String jobGroup) {
        return setQuartzJobPaused(schedulerName, jobName, jobGroup, false);
    }

    @Override
    public boolean modifyQuartzTriggerCronExpression(
            String schedulerName, String triggerName, String triggerGroup, String cronExpression) {
        Scheduler scheduler = findScheduler(schedulerName);
        if (scheduler == null) {
            return false;
        }
        try {
            Trigger trigger = scheduler.getTrigger(TriggerKey.triggerKey(triggerName, triggerGroup));
            if (trigger == null) {
                return false;
            }
            if (!(trigger instanceof CronTrigger)) {
                throw new QuartzTriggerModificationException("Only CronTriggers support cron expression updates");
            }
            CronTrigger cron = (CronTrigger) trigger;
            CronTrigger updated = cron.getTriggerBuilder()
                    .startNow()
                    .withSchedule(CronScheduleBuilder.cronScheduleNonvalidatedExpression(cronExpression)
                            .inTimeZone(cron.getTimeZone()))
                    .build();
            ((MutableTrigger) updated).setMisfireInstruction(cron.getMisfireInstruction());
            return scheduler.rescheduleJob(trigger.getKey(), updated) != null;
        } catch (ParseException | IllegalArgumentException e) {
            throw new QuartzTriggerModificationException("Invalid Quartz cron expression", e);
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not update Quartz trigger cron expression", e);
        }
    }

    @Override
    public boolean modifyQuartzTriggerInterval(
            String schedulerName, String triggerName, String triggerGroup, long intervalMillis) {
        Scheduler scheduler = findScheduler(schedulerName);
        if (scheduler == null) {
            return false;
        }
        try {
            Trigger trigger = scheduler.getTrigger(TriggerKey.triggerKey(triggerName, triggerGroup));
            if (trigger == null) {
                return false;
            }
            if (!(trigger instanceof SimpleTrigger)
                    || ((SimpleTrigger) trigger).getRepeatCount() != SimpleTrigger.REPEAT_INDEFINITELY) {
                throw new QuartzTriggerModificationException(
                        "Only infinitely repeating SimpleTriggers support interval updates");
            }
            SimpleTrigger simple = (SimpleTrigger) trigger;
            SimpleTrigger updated = simple.getTriggerBuilder()
                    .startNow()
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withIntervalInMilliseconds(intervalMillis)
                            .withRepeatCount(simple.getRepeatCount()))
                    .build();
            ((MutableTrigger) updated).setMisfireInstruction(simple.getMisfireInstruction());
            return scheduler.rescheduleJob(trigger.getKey(), updated) != null;
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not update Quartz trigger interval", e);
        }
    }

    private @Nullable Scheduler findScheduler(String schedulerName) {
        for (Scheduler scheduler : schedulers) {
            if (schedulerName.equals(getSchedulerName(scheduler))) {
                return scheduler;
            }
        }
        return null;
    }

    private boolean setQuartzJobPaused(String schedulerName, String jobName, String jobGroup, boolean paused) {
        Scheduler scheduler = findScheduler(schedulerName);
        if (scheduler == null) {
            return false;
        }
        try {
            JobKey jobKey = JobKey.jobKey(jobName, jobGroup);
            if (!scheduler.checkExists(jobKey)) {
                return false;
            }
            if (paused) {
                scheduler.pauseJob(jobKey);
            } else {
                scheduler.resumeJob(jobKey);
            }
            return true;
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not update Quartz job pause state", e);
        }
    }

    private boolean setQuartzTriggerPaused(
            String schedulerName, String triggerName, String triggerGroup, boolean paused) {
        Scheduler scheduler = findScheduler(schedulerName);
        if (scheduler == null) {
            return false;
        }
        try {
            TriggerKey triggerKey = TriggerKey.triggerKey(triggerName, triggerGroup);
            if (!scheduler.checkExists(triggerKey)) {
                return false;
            }
            if (paused) {
                scheduler.pauseTrigger(triggerKey);
            } else {
                scheduler.resumeTrigger(triggerKey);
            }
            return true;
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not update Quartz trigger pause state", e);
        }
    }

    private InstanceQuartzJobs getSchedulerJobs(Scheduler scheduler) {
        try {
            List<QuartzJob> jobs = new ArrayList<>();
            for (JobKey key : scheduler.getJobKeys(GroupMatcher.anyJobGroup())) {
                JobDetail job = scheduler.getJobDetail(key);
                if (job != null) {
                    jobs.add(quartzAssembler.assembleJob(job, getQuartzTriggers(scheduler, job)));
                }
            }
            List<QuartzJobCurrentExecution> executions = new ArrayList<>();
            for (JobExecutionContext execution : scheduler.getCurrentlyExecutingJobs()) {
                executions.add(quartzAssembler.assembleExecution(execution));
            }
            return new InstanceQuartzJobs().jobs(jobs).executions(executions);
        } catch (SchedulerException e) {
            throw new QuartzAccessException("Could not retrieve Quartz jobs", e);
        }
    }

    private @Nullable String getSchedulerName(Scheduler scheduler) {
        try {
            return scheduler.getSchedulerName();
        } catch (SchedulerException e) {
            logger.warn("Could not retrieve Quartz scheduler name", e);
            return null;
        }
    }

    private List<QuartzTrigger> getQuartzTriggers(Scheduler scheduler, JobDetail job) throws SchedulerException {
        List<QuartzTrigger> triggers = new ArrayList<>();
        for (Trigger trigger : scheduler.getTriggersOfJob(job.getKey())) {
            Trigger.TriggerState state = scheduler.getTriggerState(trigger.getKey());
            if (state != Trigger.TriggerState.NONE) {
                triggers.add(quartzAssembler.assembleTrigger(trigger, state));
            }
        }
        return triggers;
    }
}
