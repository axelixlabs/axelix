package com.axelixlabs.playground.greeting.quartz;

import java.util.concurrent.ThreadLocalRandom;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Simulates a successful job with a configurable execution duration.
 *
 * @author Nikita Kirillov
 */
public class LoggingQuartzJob implements Job {

    private static final Logger log = LoggerFactory.getLogger(LoggingQuartzJob.class);

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        long durationMillis = ThreadLocalRandom.current().nextLong(50, 201);
        long additionalDurationMillis = context.getMergedJobDataMap().getLongValue("sleepMillis");
        try {
            Thread.sleep(durationMillis);
            Thread.sleep(additionalDurationMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new JobExecutionException("Quartz playground job interrupted", e);
        }
        log.info(
                "Quartz playground job {} attempt {} simulated {} ms of work plus {} ms of additional sleep",
                context.getJobDetail().getKey(),
                context.getRefireCount(),
                durationMillis,
                additionalDurationMillis);
    }
}
