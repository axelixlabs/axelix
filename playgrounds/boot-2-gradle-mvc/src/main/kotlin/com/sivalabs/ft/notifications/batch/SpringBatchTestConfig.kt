package com.sivalabs.ft.notifications.batch

import org.slf4j.LoggerFactory
import org.springframework.batch.core.Job
import org.springframework.batch.core.JobParametersBuilder
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing
import org.springframework.batch.core.job.builder.JobBuilder
import org.springframework.batch.core.launch.JobLauncher
import org.springframework.batch.core.repository.JobRepository
import org.springframework.batch.core.step.builder.StepBuilder
import org.springframework.batch.repeat.RepeatStatus
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.transaction.PlatformTransactionManager
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Spring Batch jobs for checking active executions and execution history in Axelix.
 */
@Configuration(proxyBeanMethods = false)
@EnableBatchProcessing
class SpringBatchTestConfig {
    @Bean
    fun quickBatchJob(
        repository: JobRepository,
        transactionManager: PlatformTransactionManager,
    ): Job = job("quickBatchJob", 100, repository, transactionManager)

    @Bean
    fun longRunningBatchJob(
        repository: JobRepository,
        transactionManager: PlatformTransactionManager,
    ): Job = job("longRunningBatchJob", TimeUnit.MINUTES.toMillis(5), repository, transactionManager)

    @Bean
    fun springBatchDemoLauncher(
        jobLauncher: JobLauncher,
        @Qualifier("quickBatchJob") quickBatchJob: Job,
        @Qualifier("longRunningBatchJob") longRunningBatchJob: Job,
    ): BatchJobSchedule = BatchJobSchedule(jobLauncher, quickBatchJob, longRunningBatchJob)

    private fun job(
        name: String,
        durationMillis: Long,
        repository: JobRepository,
        transactionManager: PlatformTransactionManager,
    ): Job {
        val step =
            StepBuilder(name + "Step")
                .repository(repository)
                .transactionManager(transactionManager)
                .tasklet { _, _ ->
                    TimeUnit.MILLISECONDS.sleep(durationMillis)
                    RepeatStatus.FINISHED
                }.build()
        return JobBuilder(name).repository(repository).start(step).build()
    }

    class BatchJobSchedule(
        private val jobLauncher: JobLauncher,
        private val quickBatchJob: Job,
        private val longRunningBatchJob: Job,
    ) {
        private val log = LoggerFactory.getLogger(javaClass)

        @Scheduled(fixedDelay = 30_000)
        fun runJobs() {
            launch(quickBatchJob)
            if (!Thread.currentThread().isInterrupted) {
                launch(longRunningBatchJob)
            }
        }

        private fun launch(job: Job) {
            try {
                val parameters = JobParametersBuilder().addString("runId", UUID.randomUUID().toString()).toJobParameters()
                jobLauncher.run(job, parameters)
            } catch (exception: Exception) {
                log.warn("Could not launch playground batch job {}", job.name, exception)
            }
        }
    }
}
