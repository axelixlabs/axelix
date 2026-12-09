package com.axelixlabs.playground.greeting.quartz;

import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.TriggerBuilder;
import org.springframework.boot.quartz.autoconfigure.SchedulerFactoryBeanCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
    public JobDetail paymentJobDetail() {
        return JobBuilder.newJob(PaymentQuartzBatchJob.class)
                .withIdentity("processPendingPayments", "playground")
                .usingJobData("date", "")
                .withDescription("Simulates processing pending payments for an optional date (YYYY-MM-DD)")
                .storeDurably()
                .build();
    }

    @Bean
    public SchedulerFactoryBeanCustomizer quartzTriggers() {
        return factory -> factory.setTriggers(
                TriggerBuilder.newTrigger()
                        .withIdentity("pending-payments-trigger", "playground")
                        .forJob("processPendingPayments", "playground")
                        .usingJobData("date", "")
                        .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                                .withIntervalInSeconds(1)
                                .repeatForever())
                        .build(),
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
                        .build(),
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
}
