package com.sivalabs.ft.notifications.quartz

import org.quartz.Job
import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException
import java.util.concurrent.TimeUnit

class LongRunningQuartzJob : Job {
    override fun execute(context: JobExecutionContext) {
        try {
            TimeUnit.MINUTES.sleep(15)
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            throw JobExecutionException(ex)
        }
    }
}
