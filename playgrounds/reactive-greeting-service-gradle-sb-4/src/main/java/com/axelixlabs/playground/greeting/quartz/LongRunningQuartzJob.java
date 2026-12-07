package com.axelixlabs.playground.greeting.quartz;

import java.util.concurrent.TimeUnit;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

public class LongRunningQuartzJob implements Job {

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        try {
            TimeUnit.MINUTES.sleep(15);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new JobExecutionException(ex);
        }
    }
}
