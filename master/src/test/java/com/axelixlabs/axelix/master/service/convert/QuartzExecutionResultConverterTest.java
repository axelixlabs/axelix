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
package com.axelixlabs.axelix.master.service.convert;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.common.contract.initialregistrationrequest.InitialSelfRegistrationRequest;
import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.Insights;
import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionHistory;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link QuartzExecutionResultConverter}.
 *
 * @author Nikita Kirillov
 */
class QuartzExecutionResultConverterTest {

    private static final String INSTANCE_ID = "3c994958-924f-4a12-87d0-a8782e97af10";
    private static final String STARTED_AT = "2026-09-27T10:00:00.123Z";

    private final QuartzExecutionResultConverter subject = new QuartzExecutionResultConverter();

    @Test
    void shouldConvertTheReportedQuartzExecution() {
        // given.
        InitialSelfRegistrationRequest request = request(execution("execution-1", STARTED_AT));

        // when.
        Set<QuartzExecutionResult> results = subject.convert(request);

        // then.
        assertThat(results).singleElement().satisfies(result -> {
            assertThat(result.groupId()).isEqualTo("org.springframework.samples");
            assertThat(result.artifactId()).isEqualTo("petclinic");
            assertThat(result.instanceId()).isEqualTo(INSTANCE_ID);
            assertThat(result.instanceName()).isEqualTo("petclinic-1");
            assertThat(result.schedulerName()).isEqualTo("quartzScheduler");
            assertThat(result.jobName()).isEqualTo("sample");
            assertThat(result.jobGroup()).isEqualTo("jobs");
            assertThat(result.triggerName()).isEqualTo("cron");
            assertThat(result.triggerGroup()).isEqualTo("triggers");
            assertThat(result.startedAt()).isEqualTo(Instant.parse(STARTED_AT));
            assertThat(result.durationMillis()).isEqualTo(1500L);
            assertThat(result.success()).isFalse();
            assertThat(result.errorType()).isEqualTo("IllegalStateException");
            assertThat(result.errorMessage()).isEqualTo("boom");
        });
    }

    @ParameterizedTest(name = "skips Quartz executions missing {0}")
    @MethodSource("executionsWithMissingRequiredFields")
    void shouldSkipExecutionsWithMissingRequiredFields(String missingField, QuartzJobExecutionHistory broken) {
        // given.
        InitialSelfRegistrationRequest request = request(execution("execution-1", STARTED_AT), broken);

        // when.
        Set<QuartzExecutionResult> results = subject.convert(request);

        // then.
        assertThat(results)
                .singleElement()
                .extracting(QuartzExecutionResult::jobName)
                .isEqualTo("sample");
    }

    static Stream<Arguments> executionsWithMissingRequiredFields() {
        return Stream.of(
                Arguments.of("executionId", execution("broken", STARTED_AT).executionId(null)),
                Arguments.of("schedulerName", execution("broken", STARTED_AT).schedulerName(null)),
                Arguments.of("jobName", execution("broken", STARTED_AT).jobName(null)),
                Arguments.of("jobGroup", execution("broken", STARTED_AT).jobGroup(null)),
                Arguments.of("triggerName", execution("broken", STARTED_AT).triggerName(null)),
                Arguments.of("triggerGroup", execution("broken", STARTED_AT).triggerGroup(null)),
                Arguments.of("startedAt", execution("broken", STARTED_AT).startedAt(null)),
                Arguments.of("durationMillis", execution("broken", STARTED_AT).durationMillis(null)),
                Arguments.of("success", execution("broken", STARTED_AT).success(null)));
    }

    @Test
    void shouldSkipExecutionsWithUnparseableStartedAt() {
        // given.
        InitialSelfRegistrationRequest request =
                request(execution("valid-execution", STARTED_AT), execution("invalid-execution", "not-a-timestamp"));

        // when.
        Set<QuartzExecutionResult> results = subject.convert(request);

        // then.
        assertThat(results)
                .singleElement()
                .extracting(QuartzExecutionResult::startedAt)
                .isEqualTo(Instant.parse(STARTED_AT));
    }

    @Test
    void shouldUseTheSameIdWhenAnExecutionIsReportedAgain() {
        // given.
        InitialSelfRegistrationRequest request = request(execution("execution-1", STARTED_AT));

        // when.
        Set<QuartzExecutionResult> first = subject.convert(request);
        Set<QuartzExecutionResult> second = subject.convert(request);

        // then.
        assertThat(second)
                .extracting(QuartzExecutionResult::id)
                .containsExactlyElementsOf(
                        first.stream().map(QuartzExecutionResult::id).toList());
    }

    private static InitialSelfRegistrationRequest request(QuartzJobExecutionHistory... executions) {
        return new InitialSelfRegistrationRequest()
                .instanceId(INSTANCE_ID)
                .instanceName("petclinic-1")
                .basicRegistrationMetadata(new BasicRegistrationMetadata()
                        .groupId("org.springframework.samples")
                        .artifactId("petclinic")
                        .insights(new Insights().quartzExecutionHistory(List.of(executions))));
    }

    private static QuartzJobExecutionHistory execution(String executionId, String startedAt) {
        return new QuartzJobExecutionHistory()
                .executionId(executionId)
                .schedulerName("quartzScheduler")
                .jobName("sample")
                .jobGroup("jobs")
                .triggerName("cron")
                .triggerGroup("triggers")
                .startedAt(startedAt)
                .durationMillis(1500L)
                .success(false)
                .errorType("IllegalStateException")
                .errorMessage("boom");
    }
}
