package com.axelixlabs.playground.greeting.quartz;

import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PaymentQuartzBatchJob implements Job {

    private static final Logger log = LoggerFactory.getLogger(PaymentQuartzBatchJob.class);

    // Quartz creates a new job instance for each firing.
    private static final AtomicLong invocations = new AtomicLong();

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        String date = context.getMergedJobDataMap().getString("date");
        processPendingPayments(date == null || date.isBlank() ? null : LocalDate.parse(date));
    }

    private void processPendingPayments(LocalDate date) throws JobExecutionException {
        long invocation = invocations.incrementAndGet();
        boolean timesOut = invocation % 30 == 0;
        log.info("Simulating pending payment batch {} (date={})", invocation, date);
        try {
            Thread.sleep(timesOut ? 10_000 : ThreadLocalRandom.current().nextLong(2_000, 3_001));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new JobExecutionException(ex);
        }
        if (timesOut) {
            throw new JobExecutionException(new TimeoutException("Pending payment batch timed out after 10 seconds"));
        }
    }
}
