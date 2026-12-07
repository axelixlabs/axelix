/*
 * Copyright (C) 2025-2026 Axelix Labs
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package com.axelixlabs.axelix.sbs.spring.core.quartz;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.quartz.CalendarIntervalScheduleBuilder;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.DailyTimeIntervalScheduleBuilder;
import org.quartz.Job;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.quartz.JobKey;
import org.quartz.PersistJobDataAfterExecution;
import org.quartz.ScheduleBuilder;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.SimpleTrigger;
import org.quartz.TimeOfDay;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.quartz.impl.JobDetailImpl;
import org.quartz.impl.RemoteScheduler;
import org.quartz.impl.StdSchedulerFactory;
import org.quartz.impl.triggers.DailyTimeIntervalTriggerImpl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.util.TestSocketUtils;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionResult;
import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzJobs;
import com.axelixlabs.axelix.common.contract.quartz.InstanceQuartzSchedulers;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJob;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobCurrentExecution;
import com.axelixlabs.axelix.common.contract.quartz.QuartzJobExecutionType;
import com.axelixlabs.axelix.common.contract.quartz.QuartzMisfirePolicy;
import com.axelixlabs.axelix.common.contract.quartz.QuartzSchedulerMetadata;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerParameter;
import com.axelixlabs.axelix.common.contract.quartz.QuartzTriggerParametersValidationResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * Integration tests for {@link DefaultAxelixQuartzService}.
 *
 * @author Nikita Kirillov
 */
class DefaultAxelixQuartzServiceTest extends AbstractQuartzSharedContextTest {

    @Autowired
    private AxelixQuartzService quartzService;

    @Autowired
    private QuartzExecutionHistory executionHistory;

    @Autowired
    @Qualifier("executionScheduler")
    private Scheduler executionScheduler;

    private final String currentJobName = "current-execution-" + UUID.randomUUID();
    private final CompletableFuture<InstanceQuartzJobs> executionSnapshot = new CompletableFuture<>();

    @AfterEach
    void cleanUpCurrentJob() throws Exception {
        executionScheduler.deleteJobs(List.of(JobKey.jobKey(currentJobName, "current-executions")));
    }

    @Nested
    class ExecutionHistory {

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#executionScenarios")
        void shouldRecordCompletedQuartzJobExecution(
                Class<? extends Job> jobClass, boolean success, String errorType, String errorMessage)
                throws Exception {
            // given.
            String jobName = "execution-history-" + UUID.randomUUID();
            JobDetail job = JobBuilder.newJob(jobClass)
                    .withIdentity(jobName, "execution-history")
                    .build();
            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(jobName, "execution-history")
                    .startNow()
                    .forJob(job)
                    .build();
            executionScheduler.scheduleJob(job, trigger);

            try {
                // when.
                await().atMost(Duration.ofSeconds(5))
                        .untilAsserted(() -> assertThat(executionHistory.getExecutions())
                                .filteredOn(execution -> jobName.equals(execution.getJobName()))
                                .singleElement()
                                .satisfies(execution -> {
                                    assertThat(execution.getExecutionId()).isNotBlank();
                                    assertThat(execution.getSchedulerName())
                                            .isEqualTo(executionScheduler.getSchedulerName());
                                    assertThat(execution.getJobGroup()).isEqualTo("execution-history");
                                    assertThat(execution.getTriggerName()).isEqualTo(jobName);
                                    assertThat(execution.getTriggerGroup()).isEqualTo("execution-history");
                                    assertThat(Instant.parse(execution.getStartedAt()))
                                            .isBeforeOrEqualTo(Instant.now());
                                    assertThat(execution.getDurationMillis()).isNotNegative();
                                    assertThat(execution.getSuccess()).isEqualTo(success);
                                    assertThat(execution.getErrorType()).isEqualTo(errorType);
                                    assertThat(execution.getErrorMessage()).isEqualTo(errorMessage);
                                }));
            } finally {
                executionScheduler.deleteJob(job.getKey());
            }
        }
    }

    @Nested
    class GetQuartzSchedulers {

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void shouldSkipUnavailableSchedulers(boolean allUnavailable) throws Exception {
            // given.
            int port = TestSocketUtils.findAvailableTcpPort();
            Registry registry = LocateRegistry.createRegistry(port);
            try {
                Scheduler unavailable = new RemoteScheduler("missing", "127.0.0.1", port);
                List<Scheduler> schedulers =
                        allUnavailable ? List.of(unavailable) : List.of(unavailable, executionScheduler);
                AxelixQuartzService service = new DefaultAxelixQuartzService(schedulers, new AxelixQuartzAssembler());

                // when.
                InstanceQuartzSchedulers result = service.getQuartzSchedulers();

                // then.
                if (allUnavailable) {
                    assertThat(result.getSchedulers()).isEmpty();
                } else {
                    assertThat(result.getSchedulers())
                            .extracting(QuartzSchedulerMetadata::getSchedulerName)
                            .containsExactly("executionScheduler");
                }
            } finally {
                UnicastRemoteObject.unexportObject(registry, true);
            }
        }
    }

    @Nested
    class ExecutionTypes {

        @Test
        void shouldRecognizeManualExecution() throws Exception {
            // given.
            JobDetail job = snapshotJob(SnapshotJob.class, true);
            executionScheduler.addJob(job, false);

            // when.
            quartzService.executeQuartzJob("executionScheduler", currentJobName, "current-executions");
            InstanceQuartzJobs result = executionSnapshot.get(10, TimeUnit.SECONDS);

            // then.
            assertThat(result.getExecutions())
                    .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                    .singleElement()
                    .satisfies(execution -> {
                        assertThat(execution.getType()).isEqualTo(QuartzJobExecutionType.MANUAL);
                        assertThat(execution.getExecutionId()).endsWith(":0");
                    });
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                assertThat(executionHistory.getExecutions())
                        .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                        .extracting(execution -> execution.getType().getValue())
                        .containsExactlyInAnyOrder("MANUAL");
            });
        }

        @Test
        void shouldRecognizeRetryExecution() throws Exception {
            // given.
            JobDetail job = snapshotJob(RefiringSnapshotJob.class, true);
            executionScheduler.addJob(job, false);

            // when.
            quartzService.executeQuartzJob("executionScheduler", currentJobName, "current-executions");
            InstanceQuartzJobs result = executionSnapshot.get(10, TimeUnit.SECONDS);

            // then.
            assertThat(result.getExecutions())
                    .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                    .singleElement()
                    .satisfies(execution -> {
                        assertThat(execution.getType()).isEqualTo(QuartzJobExecutionType.RETRY);
                        assertThat(execution.getExecutionId()).endsWith(":2");
                    });
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                assertThat(executionHistory.getExecutions())
                        .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                        .extracting(execution -> execution.getType().getValue())
                        .containsExactlyInAnyOrder("MANUAL", "RETRY", "RETRY");
                assertThat(executionHistory.getExecutions())
                        .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                        .extracting(QuartzJobExecutionResult::getExecutionId)
                        .satisfiesExactlyInAnyOrder(
                                id -> assertThat(id).endsWith(":0"),
                                id -> assertThat(id).endsWith(":1"),
                                id -> assertThat(id).endsWith(":2"));
            });
        }

        @Test
        void shouldRecognizeScheduledExecution() throws Exception {
            // given.
            JobDetail job = snapshotJob(SnapshotJob.class, false);

            // when.
            executionScheduler.scheduleJob(
                    job,
                    TriggerBuilder.newTrigger()
                            .withIdentity(currentJobName, "current-executions")
                            .forJob(job)
                            .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                                    .withIntervalInHours(1)
                                    .repeatForever())
                            .build());
            InstanceQuartzJobs result = executionSnapshot.get(10, TimeUnit.SECONDS);

            // then.
            assertThat(result.getExecutions())
                    .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                    .extracting(QuartzJobCurrentExecution::getType)
                    .containsExactly(QuartzJobExecutionType.SCHEDULED);
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                assertThat(executionHistory.getExecutions())
                        .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                        .extracting(execution -> execution.getType().getValue())
                        .containsExactlyInAnyOrder("SCHEDULED");
            });
        }

        @Test
        void shouldReturnUnknownTypeForExternalExecution() throws Exception {
            // given.
            JobDetail job = snapshotJob(SnapshotJob.class, true);
            executionScheduler.addJob(job, false);

            // when.
            executionScheduler.triggerJob(job.getKey());
            InstanceQuartzJobs result = executionSnapshot.get(10, TimeUnit.SECONDS);

            // then.
            assertThat(result.getExecutions())
                    .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                    .extracting(QuartzJobCurrentExecution::getType)
                    .containsExactly(QuartzJobExecutionType.UNKNOWN);
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                assertThat(executionHistory.getExecutions())
                        .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                        .extracting(execution -> execution.getType().getValue())
                        .containsExactlyInAnyOrder("UNKNOWN");
            });
        }
    }

    @Nested
    class ValidateQuartzTriggerParameters {

        @ParameterizedTest
        @MethodSource(
                "com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#triggerParameterValidations")
        void shouldValidateParametersWithoutExecutingOrChangingTheTrigger(Map<String, String> parameters, boolean valid)
                throws Exception {
            // given.
            JobDetail job = JobBuilder.newJob(TestJob.class)
                    .withIdentity("validation", "service-test")
                    .build();
            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity("validation", "service-test")
                    .forJob(job)
                    .usingJobData("batchSize", 100)
                    .build();
            standbyScheduler.scheduleJob(job, trigger);
            standbyScheduler.pauseTrigger(trigger.getKey());
            try {
                // when.
                QuartzTriggerParametersValidationResponse result = quartzService.validateQuartzTriggerParameters(
                        "standbyScheduler", "validation", "service-test", parameters);

                // then.
                assertThat(result.getValid()).isEqualTo(valid);
                if (!valid) {
                    assertThat(result.getMessage()).isNotBlank();
                }
                assertThat(standbyScheduler.getTriggersOfJob(job.getKey()))
                        .extracting(Trigger::getKey)
                        .containsExactly(trigger.getKey());
                assertThat(standbyScheduler.getTrigger(trigger.getKey()).getJobDataMap())
                        .isEqualTo(trigger.getJobDataMap());
                assertThat(standbyScheduler.getTriggerState(trigger.getKey())).isEqualTo(Trigger.TriggerState.PAUSED);
            } finally {
                standbyScheduler.deleteJob(job.getKey());
            }
        }

        @ParameterizedTest
        @MethodSource(
                "com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#missingTriggersForModification")
        void shouldFailValidationWhenSchedulerOrTriggerIsMissing(String schedulerName, String name, String group) {
            // when.
            QuartzTriggerParametersValidationResponse result =
                    quartzService.validateQuartzTriggerParameters(schedulerName, name, group, Map.of());

            // then.
            assertThat(result.getValid()).isFalse();
            assertThat(result.getMessage()).isNotBlank();
        }

        @Test
        void shouldReportSchedulerAccessErrors() throws Exception {
            // given.
            Scheduler closed = new StdSchedulerFactory().getScheduler();
            String schedulerName = closed.getSchedulerName();
            closed.shutdown();
            AxelixQuartzService service = new DefaultAxelixQuartzService(List.of(closed), new AxelixQuartzAssembler());

            // when / then.
            assertThatThrownBy(
                            () -> service.validateQuartzTriggerParameters(schedulerName, "trigger", "group", Map.of()))
                    .isInstanceOf(QuartzAccessException.class);
        }
    }

    @Nested
    class ExecuteQuartzTrigger {

        @Test
        void shouldExecuteWithOverridesWithoutChangingTheStoredTrigger() throws Exception {
            // given.
            CompletableFuture<JobDataMap> snapshot = new CompletableFuture<>();
            JobDetail job = JobBuilder.newJob(ParameterSnapshotJob.class)
                    .withIdentity(currentJobName, "current-executions")
                    .usingJobData("job-only", "preserved")
                    .usingJobData("batchSize", 999)
                    .storeDurably()
                    .build();
            job.getJobDataMap().put("snapshot", snapshot);
            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(currentJobName, "current-executions")
                    .forJob(job)
                    .usingJobData("batchSize", 100)
                    .usingJobData("region", "EU")
                    .startAt(Date.from(Instant.now().plusSeconds(3600)))
                    .build();
            executionScheduler.scheduleJob(job, trigger);
            executionScheduler.pauseTrigger(trigger.getKey());

            // when.
            boolean executed = quartzService.executeQuartzTrigger(
                    "executionScheduler", currentJobName, "current-executions", Map.of("batchSize", "20"));
            JobDataMap actual = snapshot.get(10, TimeUnit.SECONDS);

            // then.
            assertThat(executed).isTrue();
            assertThat(actual)
                    .containsEntry("batchSize", 20)
                    .containsEntry("region", "EU")
                    .containsEntry("job-only", "preserved")
                    .containsEntry(AxelixQuartzUtils.MANUAL_EXECUTION_MARKER, "true");
            Trigger stored = executionScheduler.getTrigger(trigger.getKey());
            assertThat(stored.getJobDataMap()).isEqualTo(trigger.getJobDataMap());
            assertThat(stored.getStartTime()).isEqualTo(trigger.getStartTime());
            assertThat(executionScheduler.getTriggerState(trigger.getKey())).isEqualTo(Trigger.TriggerState.PAUSED);
            assertThat(executionScheduler.getJobDetail(job.getKey()).getJobDataMap())
                    .containsEntry("batchSize", 999);
        }

        @ParameterizedTest
        @MethodSource(
                "com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#missingTriggersForModification")
        void shouldReturnFalseWhenSchedulerOrTriggerIsMissing(String schedulerName, String name, String group) {
            // when.
            boolean executed = quartzService.executeQuartzTrigger(schedulerName, name, group, Map.of());

            // then.
            assertThat(executed).isFalse();
        }

        @Test
        void shouldRejectUnknownParameters() {
            // when / then.
            assertThatThrownBy(() -> quartzService.executeQuartzTrigger(
                            "standbyScheduler", "cron-for-modification", "triggers", Map.of("unknown", "value")))
                    .isInstanceOf(QuartzTriggerParameterException.class);
        }
    }

    @Nested
    class GetQuartzJobs {

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#triggerParameters")
        void shouldReturnTriggerParameters(
                @Nullable Object value, @Nullable String className, @Nullable String expectedValue, boolean editable)
                throws Exception {
            // given.
            JobDetail job = JobBuilder.newJob(TestJob.class)
                    .withIdentity("parameters", "service-test")
                    .usingJobData("job-only", "not a trigger parameter")
                    .build();
            JobDataMap parameters = new JobDataMap();
            parameters.put("parameter", value);
            parameters.put("axelix.quartz.manualExecution", "true");
            standbyScheduler.scheduleJob(
                    job,
                    TriggerBuilder.newTrigger()
                            .withIdentity("parameters", "service-test")
                            .forJob(job)
                            .usingJobData(parameters)
                            .build());
            try {
                // when.
                InstanceQuartzJobs result = quartzService.getQuartzJobs("standbyScheduler");

                // then.
                assertThat(result.getJobs())
                        .filteredOn(metadata -> metadata.getName().equals("parameters"))
                        .singleElement()
                        .satisfies(metadata -> assertThat(metadata.getTriggers())
                                .singleElement()
                                .satisfies(trigger -> assertThat(trigger.getParameters())
                                        .containsExactly(new QuartzTriggerParameter()
                                                .name("parameter")
                                                .className(className)
                                                .value(expectedValue)
                                                .editable(editable))));
            } finally {
                standbyScheduler.deleteJob(job.getKey());
            }
        }

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#jobBehaviorFlags")
        void shouldReturnJobsWithCurrentExecutions(boolean durable, boolean persistJobData) throws Exception {
            // given.
            JobDetail job = snapshotJob(persistJobData ? PersistentSnapshotJob.class : SnapshotJob.class, durable);
            executionScheduler.scheduleJob(
                    job,
                    TriggerBuilder.newTrigger()
                            .withIdentity(currentJobName, "current-executions")
                            .startAt(java.util.Date.from(Instant.now().plusSeconds(3600)))
                            .forJob(job)
                            .build());
            assertThat(quartzService.executeQuartzJob("executionScheduler", currentJobName, "current-executions"))
                    .isTrue();

            // when.
            InstanceQuartzJobs result = executionSnapshot.get(10, TimeUnit.SECONDS);

            // then.
            assertThat(result.getJobs())
                    .filteredOn(metadata -> currentJobName.equals(metadata.getName()))
                    .singleElement()
                    .satisfies(metadata -> {
                        assertThat(metadata.getGroup()).isEqualTo("current-executions");
                        assertThat(metadata.getDurable()).isEqualTo(durable);
                        assertThat(metadata.getPersistJobDataAfterExecution()).isEqualTo(persistJobData);
                        assertThat(metadata.getTriggers())
                                .allSatisfy(trigger ->
                                        assertThat(trigger.getParameters()).isEmpty());
                    });
            assertThat(result.getExecutions())
                    .filteredOn(execution -> currentJobName.equals(execution.getJobName()))
                    .singleElement()
                    .satisfies(execution -> {
                        assertThat(execution.getExecutionId()).isNotBlank();
                        assertThat(execution.getJobGroup()).isEqualTo("current-executions");
                        assertThat(execution.getTriggerName()).isNotBlank();
                        assertThat(execution.getTriggerGroup()).isEqualTo(Scheduler.DEFAULT_GROUP);
                        assertThat(Instant.parse(execution.getStartedAt())).isBeforeOrEqualTo(Instant.now());
                    });
        }

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#misfirePolicies")
        void shouldReturnMisfirePolicy(ScheduleBuilder<? extends Trigger> schedule, QuartzMisfirePolicy expected)
                throws Exception {
            // given.
            JobDetail job = JobBuilder.newJob(TestJob.class)
                    .withIdentity("policy", "service-test")
                    .build();
            standbyScheduler.scheduleJob(
                    job,
                    TriggerBuilder.newTrigger()
                            .withIdentity("policy", "service-test")
                            .forJob(job)
                            .withSchedule(schedule)
                            .build());
            try {
                // when.
                InstanceQuartzJobs result = quartzService.getQuartzJobs("standbyScheduler");

                // then.
                assertThat(result.getJobs())
                        .filteredOn(value -> value.getName().equals("policy")
                                && value.getGroup().equals("service-test"))
                        .singleElement()
                        .satisfies(value -> assertThat(value.getTriggers())
                                .singleElement()
                                .satisfies(trigger ->
                                        assertThat(trigger.getMisfirePolicy()).isEqualTo(expected)));
            } finally {
                standbyScheduler.deleteJob(job.getKey());
            }
        }

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#dailyEndTimes")
        void shouldReturnEffectiveDailyEndTime(@Nullable TimeOfDay endTime, String expected) throws Exception {
            // given.
            JobDetail job = JobBuilder.newJob(TestJob.class)
                    .withIdentity("daily-end", "service-test")
                    .build();
            DailyTimeIntervalTriggerImpl trigger = new DailyTimeIntervalTriggerImpl();
            trigger.setName("daily-end");
            trigger.setJobKey(job.getKey());
            if (endTime != null) {
                trigger.setEndTimeOfDay(endTime);
            }
            standbyScheduler.scheduleJob(job, trigger);
            try {
                // when.
                InstanceQuartzJobs result = quartzService.getQuartzJobs("standbyScheduler");

                // then.
                assertThat(result.getJobs())
                        .filteredOn(value -> value.getName().equals("daily-end")
                                && value.getGroup().equals("service-test"))
                        .singleElement()
                        .satisfies(value -> assertThat(value.getTriggers())
                                .singleElement()
                                .satisfies(item ->
                                        assertThat(item.getEndTimeOfDay()).isEqualTo(expected)));
            } finally {
                standbyScheduler.deleteJob(job.getKey());
            }
        }

        @Test
        void shouldRespectCustomConcurrencyFlagWithoutAnnotation() throws Exception {
            // given.
            JobDetailImpl job = new CustomJobDetail();
            job.setName("custom");
            job.setGroup("service-test");
            job.setJobClass(TestJob.class);
            job.setDurability(true);
            standbyScheduler.addJob(job, false);
            try {
                // when.
                InstanceQuartzJobs result = quartzService.getQuartzJobs("standbyScheduler");

                // then.
                assertThat(result.getJobs())
                        .filteredOn(value -> value.getName().equals("custom")
                                && value.getGroup().equals("service-test"))
                        .singleElement()
                        .satisfies(value -> assertThat(value.getConcurrentExecutionDisallowed())
                                .isTrue());
            } finally {
                standbyScheduler.deleteJob(job.getKey());
            }
        }

        @Test
        void shouldFindJobsWhenAnotherSchedulerIsUnavailable() throws Exception {
            // given.
            int port = TestSocketUtils.findAvailableTcpPort();
            Registry registry = LocateRegistry.createRegistry(port);
            try {
                Scheduler unavailable = new RemoteScheduler("missing", "127.0.0.1", port);
                AxelixQuartzService service = new DefaultAxelixQuartzService(
                        List.of(unavailable, standbyScheduler), new AxelixQuartzAssembler());

                // when.
                InstanceQuartzJobs result = service.getQuartzJobs("standbyScheduler");

                // then.
                assertThat(result.getJobs()).extracting(QuartzJob::getName).containsExactlyInAnyOrder("job", "orphan");
            } finally {
                UnicastRemoteObject.unexportObject(registry, true);
            }
        }
    }

    @Nested
    class ModifyQuartzTriggerCronExpression {

        private CronTrigger cronTriggerForModification;

        @BeforeEach
        void saveTrigger() throws SchedulerException {
            cronTriggerForModification = (CronTrigger)
                    standbyScheduler.getTrigger(TriggerKey.triggerKey("cron-for-modification", "triggers"));
        }

        @AfterEach
        void restoreTrigger() throws Exception {
            standbyScheduler.rescheduleJob(cronTriggerForModification.getKey(), cronTriggerForModification);
        }

        @ParameterizedTest
        @ValueSource(longs = {-3600, 3600})
        void shouldModifySchedule(long startOffsetSeconds) throws Exception {
            // given.
            standbyScheduler.rescheduleJob(
                    cronTriggerForModification.getKey(),
                    cronTriggerForModification
                            .getTriggerBuilder()
                            .startAt(Date.from(Instant.now().plusSeconds(startOffsetSeconds)))
                            .build());
            Date beforeUpdate = Date.from(Instant.now().truncatedTo(ChronoUnit.SECONDS));

            // when.
            boolean updated = quartzService.modifyQuartzTriggerCronExpression(
                    "standbyScheduler", cronTriggerForModification.getKey().getName(), "triggers", "0/10 * * * * ?");
            Date afterUpdate = new Date();

            // then.
            assertThat(updated).isTrue();
            CronTrigger trigger = (CronTrigger) standbyScheduler.getTrigger(cronTriggerForModification.getKey());
            assertThat(trigger.getCronExpression()).isEqualTo("0/10 * * * * ?");
            assertThat(trigger.getStartTime()).isAfterOrEqualTo(beforeUpdate).isBeforeOrEqualTo(afterUpdate);
        }

        @ParameterizedTest
        @MethodSource(
                "com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#missingTriggersForModification")
        void shouldReturnFalseWhenSchedulerOrTriggerIsMissing(String schedulerName, String name, String group) {
            // when.
            boolean updated =
                    quartzService.modifyQuartzTriggerCronExpression(schedulerName, name, group, "0/10 * * * * ?");
            // then.
            assertThat(updated).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"simple", "calendar", "daily"})
        void shouldRejectUnsupportedTrigger(String name) {
            // when / then.
            assertThatThrownBy(() -> quartzService.modifyQuartzTriggerCronExpression(
                            "standbyScheduler", name, "triggers", "0/10 * * * * ?"))
                    .isInstanceOf(QuartzTriggerModificationException.class);
        }

        @Test
        void shouldRejectInvalidCronExpression() {
            // when / then.
            assertThatThrownBy(() -> quartzService.modifyQuartzTriggerCronExpression(
                            "standbyScheduler",
                            cronTriggerForModification.getKey().getName(),
                            "triggers",
                            "not a cron"))
                    .isInstanceOf(QuartzTriggerModificationException.class);
        }
    }

    @Nested
    class ModifyQuartzTriggerInterval {

        private SimpleTrigger simpleTriggerForModification;

        @BeforeEach
        void saveTrigger() throws SchedulerException {
            simpleTriggerForModification = (SimpleTrigger)
                    standbyScheduler.getTrigger(TriggerKey.triggerKey("simple-for-modification", "triggers"));
        }

        @AfterEach
        void restoreTrigger() throws Exception {
            standbyScheduler.rescheduleJob(simpleTriggerForModification.getKey(), simpleTriggerForModification);
        }

        @ParameterizedTest
        @ValueSource(longs = {-3600, 3600})
        void shouldModifySchedule(long startOffsetSeconds) throws Exception {
            // given.
            standbyScheduler.rescheduleJob(
                    simpleTriggerForModification.getKey(),
                    simpleTriggerForModification
                            .getTriggerBuilder()
                            .startAt(Date.from(Instant.now().plusSeconds(startOffsetSeconds)))
                            .build());
            Date beforeUpdate = new Date();

            // when.
            boolean updated = quartzService.modifyQuartzTriggerInterval(
                    "standbyScheduler", simpleTriggerForModification.getKey().getName(), "triggers", 160000);
            Date afterUpdate = new Date();

            // then.
            assertThat(updated).isTrue();
            SimpleTrigger trigger = (SimpleTrigger) standbyScheduler.getTrigger(simpleTriggerForModification.getKey());
            assertThat(trigger.getRepeatInterval()).isEqualTo(160000);
            assertThat(trigger.getStartTime()).isAfterOrEqualTo(beforeUpdate).isBeforeOrEqualTo(afterUpdate);
            assertThat(trigger.getNextFireTime()).isEqualTo(trigger.getStartTime());
        }

        @ParameterizedTest
        @MethodSource(
                "com.axelixlabs.axelix.sbs.spring.core.quartz.DefaultAxelixQuartzServiceTest#missingTriggersForModification")
        void shouldReturnFalseWhenSchedulerOrTriggerIsMissing(String schedulerName, String name, String group) {
            // when.
            boolean updated = quartzService.modifyQuartzTriggerInterval(schedulerName, name, group, 60000);
            // then.
            assertThat(updated).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"cron", "simple", "calendar", "daily"})
        void shouldRejectUnsupportedTrigger(String name) {
            // when / then.
            assertThatThrownBy(() ->
                            quartzService.modifyQuartzTriggerInterval("standbyScheduler", name, "triggers", 60000))
                    .isInstanceOf(QuartzTriggerModificationException.class);
        }
    }

    static Stream<Arguments> triggerParameterValidations() {
        return Stream.of(
                Arguments.of(Map.of(), true),
                Arguments.of(Map.of("batchSize", "20"), true),
                Arguments.of(Map.of("batchSize", "invalid"), false),
                Arguments.of(Map.of("unknown", "20"), false));
    }

    static Stream<Arguments> triggerParameters() {
        return Stream.of(
                Arguments.of("EU", "java.lang.String", "EU", true),
                Arguments.of(true, "java.lang.Boolean", "true", true),
                Arguments.of((byte) 7, "java.lang.Byte", "7", true),
                Arguments.of((short) 42, "java.lang.Short", "42", true),
                Arguments.of(100, "java.lang.Integer", "100", true),
                Arguments.of(Long.MAX_VALUE, "java.lang.Long", "9223372036854775807", true),
                Arguments.of(1.5F, "java.lang.Float", "1.5", true),
                Arguments.of(2.5D, "java.lang.Double", "2.5", true),
                Arguments.of(new UnsupportedParameter(), UnsupportedParameter.class.getName(), null, false),
                Arguments.of(null, null, null, false));
    }

    static class UnsupportedParameter {
        @Override
        public String toString() {
            throw new AssertionError("Unsupported parameter must not be converted to text");
        }
    }

    static Stream<Arguments> missingTriggersForModification() {
        return Stream.of(
                Arguments.of("missing", "cron-for-modification", "triggers"),
                Arguments.of("standbyScheduler", "missing", "triggers"),
                Arguments.of("standbyScheduler", "cron-for-modification", "missing"));
    }

    private JobDetail snapshotJob(Class<? extends Job> jobClass, boolean durable) {
        JobDetail job = JobBuilder.newJob(jobClass)
                .withIdentity(currentJobName, "current-executions")
                .storeDurably(durable)
                .build();
        job.getJobDataMap().put("snapshot", (Runnable)
                () -> executionSnapshot.complete(quartzService.getQuartzJobs("executionScheduler")));
        return job;
    }

    static Stream<Arguments> misfirePolicies() {
        return Stream.of(
                Arguments.of(SimpleScheduleBuilder.simpleSchedule(), QuartzMisfirePolicy.SMART_POLICY),
                Arguments.of(
                        SimpleScheduleBuilder.simpleSchedule().withMisfireHandlingInstructionIgnoreMisfires(),
                        QuartzMisfirePolicy.IGNORE_MISFIRES),
                Arguments.of(
                        SimpleScheduleBuilder.simpleSchedule().withMisfireHandlingInstructionFireNow(),
                        QuartzMisfirePolicy.FIRE_NOW),
                Arguments.of(
                        SimpleScheduleBuilder.simpleSchedule().withMisfireHandlingInstructionNowWithExistingCount(),
                        QuartzMisfirePolicy.RESCHEDULE_NOW_WITH_EXISTING_REPEAT_COUNT),
                Arguments.of(
                        SimpleScheduleBuilder.simpleSchedule().withMisfireHandlingInstructionNowWithRemainingCount(),
                        QuartzMisfirePolicy.RESCHEDULE_NOW_WITH_REMAINING_REPEAT_COUNT),
                Arguments.of(
                        SimpleScheduleBuilder.simpleSchedule().withMisfireHandlingInstructionNextWithExistingCount(),
                        QuartzMisfirePolicy.RESCHEDULE_NEXT_WITH_EXISTING_COUNT),
                Arguments.of(
                        SimpleScheduleBuilder.simpleSchedule().withMisfireHandlingInstructionNextWithRemainingCount(),
                        QuartzMisfirePolicy.RESCHEDULE_NEXT_WITH_REMAINING_COUNT),
                Arguments.of(
                        CronScheduleBuilder.cronSchedule("0 0 12 * * ?").withMisfireHandlingInstructionFireAndProceed(),
                        QuartzMisfirePolicy.FIRE_ONCE_NOW),
                Arguments.of(
                        CronScheduleBuilder.cronSchedule("0 0 12 * * ?").withMisfireHandlingInstructionDoNothing(),
                        QuartzMisfirePolicy.DO_NOTHING),
                Arguments.of(
                        CalendarIntervalScheduleBuilder.calendarIntervalSchedule()
                                .withMisfireHandlingInstructionFireAndProceed(),
                        QuartzMisfirePolicy.FIRE_ONCE_NOW),
                Arguments.of(
                        CalendarIntervalScheduleBuilder.calendarIntervalSchedule()
                                .withMisfireHandlingInstructionDoNothing(),
                        QuartzMisfirePolicy.DO_NOTHING),
                Arguments.of(
                        DailyTimeIntervalScheduleBuilder.dailyTimeIntervalSchedule()
                                .withMisfireHandlingInstructionFireAndProceed(),
                        QuartzMisfirePolicy.FIRE_ONCE_NOW),
                Arguments.of(
                        DailyTimeIntervalScheduleBuilder.dailyTimeIntervalSchedule()
                                .withMisfireHandlingInstructionDoNothing(),
                        QuartzMisfirePolicy.DO_NOTHING));
    }

    static Stream<Arguments> executionScenarios() {
        return Stream.of(
                Arguments.of(TestJob.class, true, null, null),
                Arguments.of(FailingJob.class, false, JobExecutionException.class.getName(), "job failed"));
    }

    public static class FailingJob implements Job {
        @Override
        public void execute(JobExecutionContext context) throws JobExecutionException {
            throw new JobExecutionException("job failed");
        }
    }

    static Stream<Arguments> jobBehaviorFlags() {
        return Stream.of(
                Arguments.of(false, false),
                Arguments.of(false, true),
                Arguments.of(true, false),
                Arguments.of(true, true));
    }

    static Stream<Arguments> dailyEndTimes() {
        return Stream.of(
                Arguments.of(null, "23:59:59"),
                Arguments.of(new TimeOfDay(18, 30, 0), "18:30"),
                Arguments.of(new TimeOfDay(23, 59, 59), "23:59:59"));
    }

    public static class ParameterSnapshotJob implements Job {
        @Override
        @SuppressWarnings("unchecked")
        public void execute(JobExecutionContext context) {
            JobDataMap data = context.getMergedJobDataMap();
            CompletableFuture<JobDataMap> snapshot = (CompletableFuture<JobDataMap>) data.get("snapshot");
            snapshot.complete(new JobDataMap(data));
        }
    }

    public static class SnapshotJob implements Job {
        @Override
        public void execute(JobExecutionContext context) throws JobExecutionException {
            Runnable capture = (Runnable) context.getMergedJobDataMap().get("snapshot");
            capture.run();
        }
    }

    public static class RefiringSnapshotJob extends SnapshotJob {
        @Override
        public void execute(JobExecutionContext context) throws JobExecutionException {
            if (context.getRefireCount() < 2) {
                throw new JobExecutionException("Retry the job", true);
            }
            super.execute(context);
        }
    }

    @PersistJobDataAfterExecution
    public static class PersistentSnapshotJob extends SnapshotJob {}

    public static class CustomJobDetail extends JobDetailImpl {
        public boolean isConcurrentExectionDisallowed() {
            return true;
        }

        public boolean isConcurrentExecutionDisallowed() {
            return true;
        }
    }
}
