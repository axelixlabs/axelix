package com.sivalabs.ft.notifications.quartz

import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException

/**
 * Simulates a job that succeeds after two immediate retries.
 *
 * @author Nikita Kirillov
 */
class RetryingQuartzJob : LoggingQuartzJob() {
    override fun execute(context: JobExecutionContext) {
        super.execute(context)
        if (context.refireCount < 2) {
            throw JobExecutionException("Intentional playground job retry", true)
        }
    }
}
