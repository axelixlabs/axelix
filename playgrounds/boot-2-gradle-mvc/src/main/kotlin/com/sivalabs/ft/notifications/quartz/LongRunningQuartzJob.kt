package com.sivalabs.ft.notifications.quartz

import org.quartz.Job
import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException
import java.util.concurrent.TimeUnit

class LongRunningQuartzJob : Job {
    override fun execute(context: JobExecutionContext) {
        try {
            Thread.sleep(context.mergedJobDataMap.getLongValue("sleepMillis"))
            TimeUnit.MINUTES.sleep(5)
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            throw JobExecutionException(ex)
        }
    }
}
