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
 */
@Configuration(proxyBeanMethods = false)
class QuartzTestConfig {
    @Bean
    fun loggingJobDetail(): JobDetail =
        JobBuilder
            .newJob(LoggingQuartzJob::class.java)
            .withIdentity("playground-job", "playground")
            .withDescription("Periodic job for Axelix Quartz metadata testing")
            .storeDurably()
            .build()

    @Bean
    fun failingJobDetail(): JobDetail =
        JobBuilder
            .newJob(FailingQuartzJob::class.java)
            .withIdentity("failing-job", "playground")
            .withDescription("Job that always fails")
            .storeDurably()
            .build()

    @Bean
    fun retryingJobDetail(): JobDetail =
        JobBuilder
            .newJob(RetryingQuartzJob::class.java)
            .withIdentity("retrying-job", "playground")
            .withDescription("Job that succeeds after two immediate retries")
            .storeDurably()
            .build()

    @Bean
    fun longRunningJobDetail(): JobDetail =
        JobBuilder
            .newJob(LongRunningQuartzJob::class.java)
            .withIdentity("long-running-job", "playground")
            .withDescription("Runs for 15 minutes every 5 minutes")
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
                    .withSchedule(CronScheduleBuilder.cronSchedule("0 * * * * ?"))
                    .build(),
                TriggerBuilder
                    .newTrigger()
                    .withIdentity("failing-trigger", "playground")
                    .forJob("failing-job", "playground")
                    .withSchedule(CronScheduleBuilder.cronSchedule("0/30 * * * * ?"))
                    .build(),
                TriggerBuilder
                    .newTrigger()
                    .withIdentity("retrying-trigger", "playground")
                    .forJob("retrying-job", "playground")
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
                    .withSchedule(
                        SimpleScheduleBuilder
                            .simpleSchedule()
                            .withIntervalInMinutes(5)
                            .repeatForever(),
                    ).build(),
            )
        }
}
