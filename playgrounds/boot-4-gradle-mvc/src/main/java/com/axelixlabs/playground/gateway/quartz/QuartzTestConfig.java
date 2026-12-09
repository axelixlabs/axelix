package com.axelixlabs.playground.gateway.quartz;

import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.quartz.SchedulerFactoryBean;

/**
 * Quartz jobs for checking schedules and execution history in Axelix.
 *
 * @author Nikita Kirillov
 */
@Configuration(proxyBeanMethods = false)
public class QuartzTestConfig {

    @Bean
    public JobDetail loggingJobDetail() {
        return JobBuilder.newJob(LoggingQuartzJob.class)
                .withIdentity("playground-job", "playground")
                .usingJobData("sleepMillis", 100L)
                .withDescription("Periodic job for Axelix Quartz metadata testing")
                .storeDurably()
                .build();
    }

    @Bean
    public JobDetail failingJobDetail() {
        return JobBuilder.newJob(FailingQuartzJob.class)
                .withIdentity("failing-job", "playground")
                .usingJobData("sleepMillis", 150L)
                .withDescription("Job that always fails")
                .storeDurably()
                .build();
    }

    @Bean
    public JobDetail retryingJobDetail() {
        return JobBuilder.newJob(RetryingQuartzJob.class)
                .withIdentity("retrying-job", "playground")
                .usingJobData("sleepMillis", 200L)
                .withDescription("Job that succeeds after two immediate retries")
                .storeDurably()
                .build();
    }

    @Bean
    public JobDetail longRunningJobDetail() {
        return JobBuilder.newJob(LongRunningQuartzJob.class)
                .withIdentity("long-running-job", "playground")
                .usingJobData("sleepMillis", 100L)
                .withDescription("Long-running job with a configurable execution duration")
                .storeDurably()
                .build();
    }

    @Bean
    @Primary
    public SchedulerFactoryBean regularScheduler(JobDetail loggingJobDetail, JobDetail failingJobDetail) {
        return scheduler(
                "api-gateway-regular",
                new JobDetail[] {loggingJobDetail, failingJobDetail},
                TriggerBuilder.newTrigger()
                        .withIdentity("playground-interval-trigger", "playground")
                        .forJob("playground-job", "playground")
                        .usingJobData("sleepMillis", 100L)
                        .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                                .withIntervalInSeconds(30)
                                .repeatForever())
                        .build(),
                TriggerBuilder.newTrigger()
                        .withIdentity("playground-cron-trigger", "playground")
                        .forJob("playground-job", "playground")
                        .usingJobData("sleepMillis", 500L)
                        .withSchedule(CronScheduleBuilder.cronSchedule("0 * * * * ?"))
                        .build(),
                TriggerBuilder.newTrigger()
                        .withIdentity("failing-trigger", "playground")
                        .forJob("failing-job", "playground")
                        .usingJobData("sleepMillis", 150L)
                        .withSchedule(CronScheduleBuilder.cronSchedule("0/30 * * * * ?"))
                        .build());
    }

    @Bean
    public SchedulerFactoryBean retryScheduler(JobDetail retryingJobDetail, JobDetail longRunningJobDetail) {
        return scheduler(
                "api-gateway-retry",
                new JobDetail[] {retryingJobDetail, longRunningJobDetail},
                TriggerBuilder.newTrigger()
                        .withIdentity("retrying-trigger", "playground")
                        .forJob("retrying-job", "playground")
                        .usingJobData("sleepMillis", 200L)
                        .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                                .withIntervalInSeconds(45)
                                .repeatForever())
                        .build(),
                TriggerBuilder.newTrigger()
                        .withIdentity("long-running-trigger", "playground")
                        .forJob("long-running-job", "playground")
                        .usingJobData("sleepMillis", 100L)
                        .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                                .withIntervalInMinutes(5)
                                .repeatForever())
                        .build());
    }

    private SchedulerFactoryBean scheduler(String name, JobDetail[] jobs, Trigger... triggers) {
        SchedulerFactoryBean factory = new SchedulerFactoryBean();
        factory.setSchedulerName(name);
        factory.setJobDetails(jobs);
        factory.setTriggers(triggers);
        return factory;
    }
}
