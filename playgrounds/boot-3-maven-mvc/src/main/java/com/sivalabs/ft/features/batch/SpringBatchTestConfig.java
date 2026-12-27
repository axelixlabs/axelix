package com.sivalabs.ft.features.batch;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Spring Batch jobs for checking active executions and execution history in Axelix.
 */
@Configuration(proxyBeanMethods = false)
public class SpringBatchTestConfig {

    private static final Logger log = LoggerFactory.getLogger(SpringBatchTestConfig.class);

    @Bean
    public Job quickBatchJob(JobRepository repository, PlatformTransactionManager transactionManager) {
        return job("quickBatchJob", 100, repository, transactionManager);
    }

    @Bean
    public Job longRunningBatchJob(JobRepository repository, PlatformTransactionManager transactionManager) {
        return job("longRunningBatchJob", TimeUnit.MINUTES.toMillis(5), repository, transactionManager);
    }

    @Bean
    public BatchJobSchedule springBatchDemoLauncher(
            JobLauncher jobLauncher,
            @Qualifier("quickBatchJob") Job quickBatchJob,
            @Qualifier("longRunningBatchJob") Job longRunningBatchJob) {
        return new BatchJobSchedule(jobLauncher, quickBatchJob, longRunningBatchJob);
    }

    private static Job job(
            String name, long durationMillis, JobRepository repository, PlatformTransactionManager transactionManager) {
        var step = new StepBuilder(name + "Step", repository)
                .tasklet(
                        (contribution, context) -> {
                            TimeUnit.MILLISECONDS.sleep(durationMillis);
                            return RepeatStatus.FINISHED;
                        },
                        transactionManager)
                .build();
        return new JobBuilder(name, repository).start(step).build();
    }

    static class BatchJobSchedule {

        private final JobLauncher jobLauncher;
        private final Job quickBatchJob;
        private final Job longRunningBatchJob;

        BatchJobSchedule(JobLauncher jobLauncher, Job quickBatchJob, Job longRunningBatchJob) {
            this.jobLauncher = jobLauncher;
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
                jobLauncher.run(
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
