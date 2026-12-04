package com.sivalabs.ft.notifications.quartz

import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException

/**
 * Simulates a job that fails on every execution.
 *
 * @author Nikita Kirillov
 */
class FailingQuartzJob : LoggingQuartzJob() {
    override fun execute(context: JobExecutionContext) {
        super.execute(context)
        throw JobExecutionException("Intentional playground job failure")
    }
}
