package com.sivalabs.ft.notifications.quartz

import org.quartz.Job
import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException
import org.slf4j.LoggerFactory
import java.util.concurrent.ThreadLocalRandom

/**
 * Simulates a successful job with a random execution duration.
 *
 * @author Nikita Kirillov
 */
open class LoggingQuartzJob : Job {
    override fun execute(context: JobExecutionContext) {
        val durationMillis = ThreadLocalRandom.current().nextLong(50, 201)
        try {
            Thread.sleep(durationMillis)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw JobExecutionException("Quartz playground job interrupted", e)
        }
        log.info(
            "Quartz playground job {} attempt {} simulated {} ms of work",
            context.jobDetail.key,
            context.refireCount,
            durationMillis,
        )
    }

    companion object {
        private val log = LoggerFactory.getLogger(LoggingQuartzJob::class.java)
    }
}
