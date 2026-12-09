package com.sivalabs.ft.notifications.quartz

import org.quartz.CronScheduleBuilder
import org.quartz.JobBuilder
import org.quartz.JobDetail
import org.quartz.SimpleScheduleBuilder
import org.quartz.TriggerBuilder
import org.springframework.boot.autoconfigure.quartz.SchedulerFactoryBeanCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Quartz jobs for checking schedules and execution history in Axelix.
 *
 * @author Nikita Kirillov
 */
@Configuration(proxyBeanMethods = false)
class QuartzTestConfig {
    @Bean
    fun loggingJobDetail(): JobDetail =
        JobBuilder
            .newJob(LoggingQuartzJob::class.java)
            .withIdentity("playground-job", "playground")
            .usingJobData("sleepMillis", 100L)
            .withDescription("Periodic job for Axelix Quartz metadata testing")
            .storeDurably()
            .build()

    @Bean
    fun failingJobDetail(): JobDetail =
        JobBuilder
            .newJob(FailingQuartzJob::class.java)
            .withIdentity("failing-job", "playground")
            .usingJobData("sleepMillis", 150L)
            .withDescription("Job that always fails")
            .storeDurably()
            .build()

    @Bean
    fun retryingJobDetail(): JobDetail =
        JobBuilder
            .newJob(RetryingQuartzJob::class.java)
            .withIdentity("retrying-job", "playground")
            .usingJobData("sleepMillis", 200L)
            .withDescription("Job that succeeds after two immediate retries")
            .storeDurably()
            .build()

    @Bean
    fun longRunningJobDetail(): JobDetail =
        JobBuilder
            .newJob(LongRunningQuartzJob::class.java)
            .withIdentity("long-running-job", "playground")
            .usingJobData("sleepMillis", 100L)
            .withDescription("Long-running job with a configurable execution duration")
            .storeDurably()
            .build()

    @Bean
    fun quartzTriggers(): SchedulerFactoryBeanCustomizer =
        SchedulerFactoryBeanCustomizer { factory ->
            factory.setTriggers(
                TriggerBuilder
                    .newTrigger()
                    .withIdentity("playground-interval-trigger", "playground")
                    .forJob("playground-job", "playground")
                    .usingJobData("sleepMillis", 100L)
                    .withSchedule(
                        SimpleScheduleBuilder
                            .simpleSchedule()
                            .withIntervalInSeconds(30)
                            .repeatForever(),
                    ).build(),
                TriggerBuilder
                    .newTrigger()
                    .withIdentity("playground-cron-trigger", "playground")
                    .forJob("playground-job", "playground")
                    .usingJobData("sleepMillis", 500L)
                    .withSchedule(CronScheduleBuilder.cronSchedule("0 * * * * ?"))
                    .build(),
                TriggerBuilder
                    .newTrigger()
                    .withIdentity("failing-trigger", "playground")
                    .forJob("failing-job", "playground")
                    .usingJobData("sleepMillis", 150L)
                    .withSchedule(CronScheduleBuilder.cronSchedule("0/30 * * * * ?"))
                    .build(),
                TriggerBuilder
                    .newTrigger()
                    .withIdentity("retrying-trigger", "playground")
                    .forJob("retrying-job", "playground")
                    .usingJobData("sleepMillis", 200L)
                    .withSchedule(
                        SimpleScheduleBuilder
                            .simpleSchedule()
                            .withIntervalInSeconds(45)
                            .repeatForever(),
                    ).build(),
                TriggerBuilder
                    .newTrigger()
                    .withIdentity("long-running-trigger", "playground")
                    .forJob("long-running-job", "playground")
                    .usingJobData("sleepMillis", 100L)
                    .withSchedule(
                        SimpleScheduleBuilder
                            .simpleSchedule()
                            .withIntervalInMinutes(5)
                            .repeatForever(),
                    ).build(),
            )
        }
}
