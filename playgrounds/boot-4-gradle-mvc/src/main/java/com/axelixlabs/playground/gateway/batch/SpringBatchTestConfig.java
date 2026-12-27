package com.axelixlabs.playground.gateway.batch;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.batch.infrastructure.support.transaction.ResourcelessTransactionManager;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Spring Batch jobs for checking active executions and execution history in Axelix.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SpringBatchTestConfig {

    private static final Logger log = LoggerFactory.getLogger(SpringBatchTestConfig.class);

    @Bean
    public Job quickBatchJob(JobRepository repository) {
        return job("quickBatchJob", 100, repository);
    }

    @Bean
    public Job longRunningBatchJob(JobRepository repository) {
        return job("longRunningBatchJob", TimeUnit.MINUTES.toMillis(5), repository);
    }

    @Bean
    public BatchJobSchedule springBatchDemoLauncher(
            JobOperator jobOperator,
            @Qualifier("quickBatchJob") Job quickBatchJob,
            @Qualifier("longRunningBatchJob") Job longRunningBatchJob) {
        return new BatchJobSchedule(jobOperator, quickBatchJob, longRunningBatchJob);
    }

    private static Job job(String name, long durationMillis, JobRepository repository) {
        var step = new StepBuilder(name + "Step", repository)
                .tasklet(
                        (contribution, context) -> {
                            TimeUnit.MILLISECONDS.sleep(durationMillis);
                            return RepeatStatus.FINISHED;
                        },
                        new ResourcelessTransactionManager())
                .build();
        return new JobBuilder(name, repository).start(step).build();
    }

    static class BatchJobSchedule {

        private final JobOperator jobOperator;
        private final Job quickBatchJob;
        private final Job longRunningBatchJob;

        BatchJobSchedule(JobOperator jobOperator, Job quickBatchJob, Job longRunningBatchJob) {
            this.jobOperator = jobOperator;
            this.quickBatchJob = quickBatchJob;
            this.longRunningBatchJob = longRunningBatchJob;
        }

        @Scheduled(fixedDelay = 30_000)
        public void runJobs() {
            launch(quickBatchJob);
            if (!Thread.currentThread().isInterrupted()) {
                launch(longRunningBatchJob);
            }
        }

        private void launch(Job job) {
            try {
                jobOperator.start(
                        job,
                        new JobParametersBuilder()
                                .addString("runId", UUID.randomUUID().toString())
                                .toJobParameters());
            } catch (Exception exception) {
                log.warn("Could not launch playground batch job {}", job.getName(), exception);
            }
        }
    }
}
