package com.sivalabs.ft.notifications.quartz

import org.quartz.Job
import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException
import org.slf4j.LoggerFactory
import java.util.concurrent.ThreadLocalRandom

/**
 * Simulates a successful job with a configurable execution duration.
 *
 * @author Nikita Kirillov
 */
open class LoggingQuartzJob : Job {
    override fun execute(context: JobExecutionContext) {
        val durationMillis = ThreadLocalRandom.current().nextLong(50, 201)
        val additionalDurationMillis = context.mergedJobDataMap.getLongValue("sleepMillis")
        try {
            Thread.sleep(durationMillis)
            Thread.sleep(additionalDurationMillis)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw JobExecutionException("Quartz playground job interrupted", e)
        }
        log.info(
            "Quartz playground job {} attempt {} simulated {} ms of work plus {} ms of additional sleep",
            context.jobDetail.key,
            context.refireCount,
            durationMillis,
            additionalDurationMillis,
        )
    }

    companion object {
        private val log = LoggerFactory.getLogger(LoggingQuartzJob::class.java)
    }
}
