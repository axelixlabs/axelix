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
package com.axelixlabs.axelix.master.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.utils.database.DatabaseMatrixTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for Quartz execution history retention across supported databases.
 *
 * @author Nikita Kirillov
 */
@DatabaseMatrixTest
class QuartzExecutionResultRepositoryTest {

    @Autowired
    private QuartzExecutionResultRepository subject;

    @BeforeEach
    @AfterEach
    void cleanup() {
        subject.deleteAll();
    }

    @Test
    void deleteStartedBefore_shouldDeleteOlderExecutionsOnly() {
        // given.
        Instant threshold = Instant.parse("2026-09-27T10:00:00Z");
        QuartzExecutionResult expired = execution("scheduler", "job", "group", threshold.minusMillis(1));
        QuartzExecutionResult kept = execution("scheduler", "job", "group", threshold);
        subject.saveAll(List.of(expired, kept));

        // when.
        int deleted = subject.deleteStartedBefore(threshold);

        // then.
        assertThat(deleted).isEqualTo(1);
        assertThat(subject.findAll()).containsExactly(kept);
    }

    @Test
    void deleteAllButLatest_shouldKeepLatestExecutionsPerJobAndScheduler() {
        // given.
        Instant startedAt = Instant.parse("2026-09-27T10:00:00Z");
        QuartzExecutionResult oldest = execution("scheduler", "job", "group", startedAt);
        QuartzExecutionResult middle = execution("scheduler", "job", "group", startedAt.plusSeconds(1));
        QuartzExecutionResult latest = execution("scheduler", "job", "group", startedAt.plusSeconds(2));
        QuartzExecutionResult otherJob = execution("scheduler", "other-job", "group", startedAt);
        QuartzExecutionResult otherScheduler = execution("other-scheduler", "job", "group", startedAt);
        QuartzExecutionResult otherApplication = execution("scheduler", "job", "group", startedAt, "other-app");
        subject.saveAll(List.of(oldest, middle, latest, otherJob, otherScheduler, otherApplication));

        // when.
        int deleted = subject.deleteAllButLatest(2);

        // then.
        assertThat(deleted).isEqualTo(1);
        assertThat(subject.findAll())
                .containsExactlyInAnyOrder(middle, latest, otherJob, otherScheduler, otherApplication);
    }

    @Test
    void quartzIdentity_shouldBeCaseSensitiveWhenQueryingAndPruningHistory() {
        // given.
        Instant startedAt = Instant.parse("2026-09-27T10:00:00Z");
        QuartzExecutionResult reportLatest = execution("scheduler", "Report", "daily", startedAt.plusSeconds(1));
        QuartzExecutionResult lowerCaseReportLatest =
                execution("scheduler", "report", "daily", startedAt.plusSeconds(1));
        QuartzExecutionResult groupLatest = execution("scheduler", "GroupJob", "daily", startedAt.plusSeconds(1));
        QuartzExecutionResult upperCaseGroupLatest =
                execution("scheduler", "GroupJob", "DAILY", startedAt.plusSeconds(1));
        QuartzExecutionResult schedulerLatest =
                execution("scheduler", "SchedulerJob", "daily", startedAt.plusSeconds(1));
        QuartzExecutionResult upperCaseSchedulerLatest =
                execution("Scheduler", "SchedulerJob", "daily", startedAt.plusSeconds(1));
        subject.saveAll(List.of(
                execution("scheduler", "Report", "daily", startedAt),
                reportLatest,
                execution("scheduler", "report", "daily", startedAt),
                lowerCaseReportLatest,
                execution("scheduler", "GroupJob", "daily", startedAt),
                groupLatest,
                execution("scheduler", "GroupJob", "DAILY", startedAt),
                upperCaseGroupLatest,
                execution("scheduler", "SchedulerJob", "daily", startedAt),
                schedulerLatest,
                execution("Scheduler", "SchedulerJob", "daily", startedAt),
                upperCaseSchedulerLatest));

        // when.
        int deleted = subject.deleteAllButLatest(1);
        List<QuartzExecutionResult> reportHistory =
                subject.findHistory("com.axelixlabs", "sample-app", "scheduler", "Report", "daily");

        // then.
        assertThat(deleted).isEqualTo(6);
        assertThat(reportHistory).containsExactly(reportLatest);
        assertThat(subject.findAll())
                .containsExactlyInAnyOrder(
                        reportLatest,
                        lowerCaseReportLatest,
                        groupLatest,
                        upperCaseGroupLatest,
                        schedulerLatest,
                        upperCaseSchedulerLatest);
    }

    private static QuartzExecutionResult execution(String scheduler, String job, String jobGroup, Instant startedAt) {
        return execution(scheduler, job, jobGroup, startedAt, "sample-app");
    }

    private static QuartzExecutionResult execution(
            String scheduler, String job, String jobGroup, Instant startedAt, String artifactId) {
        return new QuartzExecutionResult(
                UUID.randomUUID().toString(),
                "com.axelixlabs",
                artifactId,
                "instance-1",
                "instance-1-name",
                scheduler,
                job,
                jobGroup,
                "trigger",
                "trigger-group",
                startedAt,
                100L,
                true,
                null,
                null,
                QuartzJobExecutionType.SCHEDULED);
    }
}
