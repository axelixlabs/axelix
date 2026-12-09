package com.axelixlabs.playground.greeting.quartz;

import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

/**
 * Simulates a job that fails on every execution.
 *
 * @author Nikita Kirillov
 */
public class FailingQuartzJob extends LoggingQuartzJob {

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        super.execute(context);
        throw new JobExecutionException("Intentional playground job failure");
    }
}
