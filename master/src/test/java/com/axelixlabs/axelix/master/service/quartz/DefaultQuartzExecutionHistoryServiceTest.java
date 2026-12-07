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
package com.axelixlabs.axelix.master.service.quartz;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse.Execution;
import com.axelixlabs.axelix.master.api.external.response.quartz.QuartzJobExecutionHistoryResponse.Summary;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.QuartzExecutionHistoryFilter;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.QuartzJobIdentity;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.repository.QuartzExecutionResultRepository;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.database.DatabaseMatrixTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link DefaultQuartzExecutionHistoryService}.
 *
 * @author Nikita Kirillov
 */
@DatabaseMatrixTest
class DefaultQuartzExecutionHistoryServiceTest {

    private static final String INSTANCE_ID = "3c994958-924f-4a12-87d0-a8782e97af10";
    private static final String GROUP_ID = "org.springframework.samples";
    private static final String ARTIFACT_ID = "petclinic";
    private static final ApplicationId APPLICATION_ID = new ApplicationId(GROUP_ID, ARTIFACT_ID);
    private static final String SCHEDULER_NAME = "quartzScheduler";
    private static final String JOB_NAME = "sample";
    private static final String JOB_GROUP = "jobs";
    private static final Instant STARTED_AT = Instant.parse("2026-09-27T10:00:00Z");

    @Autowired
    private DefaultQuartzExecutionHistoryService subject;

    @Autowired
    private QuartzExecutionResultRepository repository;

    @Autowired
    private InstanceRegistry instanceRegistry;

    @BeforeEach
    void setUp() {
        instanceRegistry.register(TestInstanceFactory.create(INSTANCE_ID, GROUP_ID, ARTIFACT_ID));
    }

    @AfterEach
    void cleanUp() {
        instanceRegistry.deRegister(InstanceId.of(INSTANCE_ID));
        repository.deleteAll();
    }

    @Test
    void append_shouldStoreEachReportedExecutionOnce() {
        // given.
        subject.append(Set.of(execution("execution-1", 0, true), execution("execution-2", 1, false)));

        // when.
        subject.append(Set.of(execution("execution-2", 1, false), execution("execution-3", 2, true)));

        // then.
        assertThat(repository.findAll())
                .extracting(QuartzExecutionResult::id)
                .containsExactlyInAnyOrder("execution-1", "execution-2", "execution-3");
    }

    @Test
    void findSuccessRates_shouldSeparateJobsAndCombineApplicationInstances() {
        // given.
        repository.saveAll(List.of(
                statisticsExecution("success-1", true, JOB_GROUP, APPLICATION_ID, INSTANCE_ID),
                statisticsExecution("success-2", true, JOB_GROUP, APPLICATION_ID, "another-instance"),
                statisticsExecution("success-3", true, JOB_GROUP, APPLICATION_ID, "another-instance"),
                statisticsExecution("failure", false, JOB_GROUP, APPLICATION_ID, INSTANCE_ID),
                statisticsExecution("other-group", false, "other-group", APPLICATION_ID, INSTANCE_ID),
                statisticsExecution(
                        "other-artifact", false, JOB_GROUP, new ApplicationId(GROUP_ID, "other"), INSTANCE_ID),
                statisticsExecution(
                        "other-application-group",
                        false,
                        JOB_GROUP,
                        new ApplicationId("other", ARTIFACT_ID),
                        INSTANCE_ID),
                execution("other-scheduler", 0, false, JOB_NAME, "other-scheduler"),
                execution("unrequested-job", 0, true, "unrequested-job")));

        // when.
        Map<QuartzJobIdentity, Double> rates =
                subject.findSuccessRates(APPLICATION_ID, SCHEDULER_NAME, Set.of(JOB_NAME, "missing-job"));

        // then.
        assertThat(rates)
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        new QuartzJobIdentity(JOB_NAME, JOB_GROUP), 75.0,
                        new QuartzJobIdentity(JOB_NAME, "other-group"), 0.0));
    }

    @Test
    void findSuccessRates_shouldReturnEmptyWhenTheJobHasNoHistory() {
        // when.
        Map<QuartzJobIdentity, Double> rates =
                subject.findSuccessRates(APPLICATION_ID, SCHEDULER_NAME, Set.of("missing-job"));

        // then.
        assertThat(rates).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(QuartzJobExecutionType.class)
    void shouldStoreAndReturnExecutionsOfTheRequestedType(QuartzJobExecutionType type) {
        // given.
        Set<QuartzExecutionResult> executions = new HashSet<>();
        for (QuartzJobExecutionType executionType : QuartzJobExecutionType.values()) {
            executions.add(
                    execution("execution-" + executionType, 0, true, JOB_NAME, SCHEDULER_NAME, 100, executionType));
        }
        subject.append(executions);

        // when.
        QuartzJobExecutionHistoryResponse result = subject.findHistory(
                InstanceId.of(INSTANCE_ID),
                SCHEDULER_NAME,
                JOB_NAME,
                JOB_GROUP,
                new QuartzExecutionHistoryFilter(type, null, null, false),
                0,
                10);

        // then.
        assertThat(result.executions()).extracting(Execution::type).containsExactly(type);
        assertThat(result.totalExecutions()).isEqualTo(1);
        assertThat(result.summary().totalRuns()).isEqualTo(QuartzJobExecutionType.values().length);
    }

    @ParameterizedTest
    @MethodSource("historyDeletionScopes")
    void deleteHistory_shouldOnlyDeleteTheJobsHistoryAcrossApplicationInstances(
            String groupId,
            String artifactId,
            String schedulerName,
            String jobName,
            String jobGroup,
            String otherInstanceId,
            boolean shouldDelete) {

        // given.
        QuartzExecutionResult candidate = new QuartzExecutionResult(
                "candidate",
                groupId,
                artifactId,
                otherInstanceId,
                "other-instance",
                schedulerName,
                jobName,
                jobGroup,
                "cron",
                "triggers",
                STARTED_AT,
                100,
                true,
                null,
                null,
                QuartzJobExecutionType.SCHEDULED);
        repository.saveAll(List.of(execution("target", 0, true), candidate));

        // when.
        subject.deleteHistory(InstanceId.of(INSTANCE_ID), SCHEDULER_NAME, JOB_NAME, JOB_GROUP);

        // then.
        assertThat(repository.findAll())
                .containsExactlyInAnyOrderElementsOf(shouldDelete ? List.of() : List.of(candidate));
        assertThat(subject.findHistory(
                        InstanceId.of(INSTANCE_ID),
                        SCHEDULER_NAME,
                        JOB_NAME,
                        JOB_GROUP,
                        new QuartzExecutionHistoryFilter(null, null, null, false),
                        0,
                        10))
                .isEqualTo(new QuartzJobExecutionHistoryResponse(null, List.of(), List.of(), 0, 0, 10));
    }

    @Test
    void deleteHistory_shouldRejectAnUnknownInstance() {
        // given.
        QuartzExecutionResult execution = execution("execution-1", 0, true);
        repository.save(execution);

        // when / then.
        assertThatThrownBy(() ->
                        subject.deleteHistory(InstanceId.of("unknown-instance"), SCHEDULER_NAME, JOB_NAME, JOB_GROUP))
                .isInstanceOf(InstanceNotFoundException.class);
        assertThat(repository.findAll()).containsExactly(execution);
    }

    @Test
    void findHistory_shouldFilterByJobAndReturnTheRequestedPageWithSummary() {
        // given.
        repository.saveAll(List.of(
                execution("execution-1", 0, true),
                execution("execution-2", 1, false),
                execution("execution-3", 2, true),
                execution("other-job", 3, true, "other"),
                execution("other-scheduler", 4, true, JOB_NAME, "other-scheduler"),
                new QuartzExecutionResult(
                        "other-app",
                        "other.group",
                        ARTIFACT_ID,
                        "another-instance",
                        "another-instance",
                        SCHEDULER_NAME,
                        JOB_NAME,
                        JOB_GROUP,
                        "cron",
                        "triggers",
                        STARTED_AT.plusSeconds(5),
                        100,
                        true,
                        null,
                        null,
                        QuartzJobExecutionType.SCHEDULED)));

        // when.
        QuartzJobExecutionHistoryResponse response = subject.findHistory(
                InstanceId.of(INSTANCE_ID),
                SCHEDULER_NAME,
                JOB_NAME,
                JOB_GROUP,
                new QuartzExecutionHistoryFilter(null, null, null, false),
                0,
                2);

        // then.
        assertThat(response.summary())
                .isEqualTo(new Summary(STARTED_AT.plusSeconds(2), 3, 1, 200.0 / 3, 100, 100.0, 100, 100));
        assertThat(response.executions())
                .extracting(Execution::startedAt)
                .containsExactly(STARTED_AT.plusSeconds(2), STARTED_AT.plusSeconds(1));
        assertThat(response.failuresByErrorType())
                .containsExactly(new QuartzJobExecutionHistoryResponse.FailuresByErrorType(
                        "IllegalStateException", 1, "boom", STARTED_AT.plusSeconds(1)));
        assertThat(response.totalExecutions()).isEqualTo(3);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(2);
    }

    @ParameterizedTest
    @MethodSource("executionDurations")
    void findHistory_shouldReturnMedianDurationAcrossAllPages(List<Long> durations, double expectedMedian) {
        // given.
        List<QuartzExecutionResult> executions = new ArrayList<>();
        for (int i = 0; i < durations.size(); i++) {
            executions.add(execution(
                    "execution-" + i,
                    i,
                    true,
                    JOB_NAME,
                    SCHEDULER_NAME,
                    durations.get(i),
                    QuartzJobExecutionType.SCHEDULED));
        }
        repository.saveAll(executions);

        // when.
        QuartzJobExecutionHistoryResponse response = subject.findHistory(
                InstanceId.of(INSTANCE_ID),
                SCHEDULER_NAME,
                JOB_NAME,
                JOB_GROUP,
                new QuartzExecutionHistoryFilter(null, null, null, false),
                0,
                1);

        // then.
        assertThat(response.summary().medianDurationMillis()).isEqualTo(expectedMedian);
        assertThat(response.executions()).hasSize(1);
    }

    @Test
    void findHistory_shouldReturnAnEmptyResponseWhenThereAreNoExecutions() {
        // when.
        QuartzJobExecutionHistoryResponse response = subject.findHistory(
                InstanceId.of(INSTANCE_ID),
                SCHEDULER_NAME,
                JOB_NAME,
                JOB_GROUP,
                new QuartzExecutionHistoryFilter(null, null, null, false),
                0,
                10);

        // then.
        assertThat(response).isEqualTo(new QuartzJobExecutionHistoryResponse(null, List.of(), List.of(), 0, 0, 10));
    }

    @Test
    void findHistory_shouldReturnNoExecutionsWhenTheTypeDoesNotMatch() {
        // given.
        subject.append(Set.of(execution("scheduled-execution", 0, true)));

        // when.
        QuartzJobExecutionHistoryResponse response = subject.findHistory(
                InstanceId.of(INSTANCE_ID),
                SCHEDULER_NAME,
                JOB_NAME,
                JOB_GROUP,
                new QuartzExecutionHistoryFilter(QuartzJobExecutionType.MANUAL, null, null, false),
                0,
                10);

        // then.
        assertThat(response.executions()).isEmpty();
        assertThat(response.totalExecutions()).isZero();
        assertThat(response.summary().totalRuns()).isEqualTo(1);
    }

    @ParameterizedTest(name = "rejects page={0} and size={1}")
    @MethodSource("invalidPageRequests")
    void findHistory_shouldRejectInvalidPageRequests(int page, int size) {
        // when / then.
        assertThatThrownBy(() -> subject.findHistory(
                        InstanceId.of(INSTANCE_ID),
                        SCHEDULER_NAME,
                        JOB_NAME,
                        JOB_GROUP,
                        new QuartzExecutionHistoryFilter(null, null, null, false),
                        page,
                        size))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void findHistory_shouldRejectAnUnknownInstance() {
        // when / then.
        assertThatThrownBy(() -> subject.findHistory(
                        InstanceId.of("unknown-instance"),
                        SCHEDULER_NAME,
                        JOB_NAME,
                        JOB_GROUP,
                        new QuartzExecutionHistoryFilter(null, null, null, false),
                        0,
                        10))
                .isInstanceOf(InstanceNotFoundException.class);
    }

    static Stream<Arguments> historyDeletionScopes() {
        return Stream.of(
                Arguments.of(GROUP_ID, ARTIFACT_ID, SCHEDULER_NAME, JOB_NAME, JOB_GROUP, "other-instance", true),
                Arguments.of("other.group", ARTIFACT_ID, SCHEDULER_NAME, JOB_NAME, JOB_GROUP, INSTANCE_ID, false),
                Arguments.of(GROUP_ID, "other-app", SCHEDULER_NAME, JOB_NAME, JOB_GROUP, INSTANCE_ID, false),
                Arguments.of(GROUP_ID, ARTIFACT_ID, "other-scheduler", JOB_NAME, JOB_GROUP, INSTANCE_ID, false),
                Arguments.of(GROUP_ID, ARTIFACT_ID, SCHEDULER_NAME, "other-job", JOB_GROUP, INSTANCE_ID, false),
                Arguments.of(GROUP_ID, ARTIFACT_ID, SCHEDULER_NAME, JOB_NAME, "other-group", INSTANCE_ID, false),
                Arguments.of(GROUP_ID, ARTIFACT_ID, "QuartzScheduler", JOB_NAME, JOB_GROUP, INSTANCE_ID, false),
                Arguments.of(GROUP_ID, ARTIFACT_ID, SCHEDULER_NAME, "Sample", JOB_GROUP, INSTANCE_ID, false),
                Arguments.of(GROUP_ID, ARTIFACT_ID, SCHEDULER_NAME, JOB_NAME, "JOBS", INSTANCE_ID, false));
    }

    static Stream<Arguments> executionDurations() {
        return Stream.of(
                Arguments.of(List.of(30L, 10L, 20L), 20.0),
                Arguments.of(List.of(30L, 10L, 20L, 0L), 15.0),
                Arguments.of(List.of(11L, 10L), 10.5),
                Arguments.of(List.of(42L), 42.0),
                Arguments.of(List.of(0L), 0.0));
    }

    static Stream<Arguments> invalidPageRequests() {
        return Stream.of(Arguments.of(-1, 10), Arguments.of(0, 0));
    }

    private QuartzExecutionResult statisticsExecution(
            String id, boolean success, String jobGroup, ApplicationId applicationId, String instanceId) {
        return new QuartzExecutionResult(
                id,
                applicationId.groupId(),
                applicationId.artifactId(),
                instanceId,
                "instance",
                SCHEDULER_NAME,
                JOB_NAME,
                jobGroup,
                "cron",
                "triggers",
                STARTED_AT,
                100,
                success,
                null,
                null,
                QuartzJobExecutionType.SCHEDULED);
    }

    private QuartzExecutionResult execution(String id, int second, boolean success) {
        return execution(id, second, success, JOB_NAME, SCHEDULER_NAME);
    }

    private QuartzExecutionResult execution(String id, int second, boolean success, String jobName) {
        return execution(id, second, success, jobName, SCHEDULER_NAME);
    }

    private QuartzExecutionResult execution(
            String id, int second, boolean success, String jobName, String schedulerName) {
        return execution(id, second, success, jobName, schedulerName, 100, QuartzJobExecutionType.SCHEDULED);
    }

    private QuartzExecutionResult execution(
            String id,
            int second,
            boolean success,
            String jobName,
            String schedulerName,
            long durationMillis,
            QuartzJobExecutionType type) {
        return new QuartzExecutionResult(
                id,
                GROUP_ID,
                ARTIFACT_ID,
                INSTANCE_ID,
                "petclinic-1",
                schedulerName,
                jobName,
                JOB_GROUP,
                "cron",
                "triggers",
                STARTED_AT.plusSeconds(second),
                durationMillis,
                success,
                success ? null : "IllegalStateException",
                success ? null : "boom",
                type);
    }
}
