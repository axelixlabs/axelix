package com.axelixlabs.playground.greeting.quartz;

import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

/**
 * Simulates a job that succeeds after two immediate retries.
 *
 * @author Nikita Kirillov
 */
public class RetryingQuartzJob extends LoggingQuartzJob {

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        super.execute(context);
        if (context.getRefireCount() < 2) {
            throw new JobExecutionException("Intentional playground job retry", true);
        }
    }
}
