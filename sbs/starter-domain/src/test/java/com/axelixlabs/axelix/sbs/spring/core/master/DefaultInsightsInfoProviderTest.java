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
package com.axelixlabs.axelix.sbs.spring.core.master;

import java.io.File;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.common.contract.gclog.GcLogStatus;
import com.axelixlabs.axelix.common.contract.metadata.InsightFeature;
import com.axelixlabs.axelix.common.contract.metadata.Insights;
import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionResult;
import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskExecution;
import com.axelixlabs.axelix.common.contract.metadata.TransactionAggregatedProfile;
import com.axelixlabs.axelix.common.domain.insights.FeatureId;
import com.axelixlabs.axelix.common.domain.insights.TypeExternalCall;
import com.axelixlabs.axelix.sbs.spring.core.gclog.GcLogException;
import com.axelixlabs.axelix.sbs.spring.core.gclog.GcLogService;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.DefaultInsightsInfoProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.JpaEntitiesProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.NoOpJpaEntitiesProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.VmOptionsAccessor;
import com.axelixlabs.axelix.sbs.spring.core.persistence.MethodClassKey;
import com.axelixlabs.axelix.sbs.spring.core.persistence.SimpleExternalCallRecord;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.DefaultTransactionStatsCollector;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.TransactionAttributesRegistry;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.TransactionDefinitionAttributes;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.TransactionExecutionProfile;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.TransactionStatsCollector;
import com.axelixlabs.axelix.sbs.spring.core.quartz.QuartzExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.ScheduledTaskExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.testutils.NoOpLogger;

import static com.axelixlabs.axelix.common.domain.insights.FeatureId.AOT_CACHE;
import static com.axelixlabs.axelix.common.domain.insights.FeatureId.APP_CDS;
import static com.axelixlabs.axelix.common.domain.insights.FeatureId.COMPACT_OBJECT_HEADERS;
import static com.axelixlabs.axelix.common.domain.insights.FeatureId.GC_LOGGING_ENABLED;
import static com.axelixlabs.axelix.common.domain.insights.FeatureId.GC_LOG_FILE_SPECIFIED;
import static com.axelixlabs.axelix.common.domain.insights.FeatureId.OSIV;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test for {@link DefaultInsightsInfoProvider}.
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
class DefaultInsightsInfoProviderTest {

    @ParameterizedTest
    @MethodSource("unavailableRepositories")
    void omitsRepositoriesWhenInspectionIsUnavailable(JpaRepositoryProfileProvider provider) {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                provider,
                null,
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertThat(insights.getPersistenceInsights().getJpaRepositories()).isNull();
        assertThat(insights.getPersistenceInsights().getTransactions()).isEmpty();
    }

    static JpaRepositoryProfileProvider[] unavailableRepositories() {
        return new JpaRepositoryProfileProvider[] {
            null,
            new JpaRepositoryProfileProvider(
                    () -> {
                        throw new IllegalStateException();
                    },
                    new NoOpLogger())
        };
    }

    @Test
    void reportsScheduledTaskExecutions_whenHistoryIsNotEmpty() {
        // given.
        ScheduledTaskExecution first = scheduledTaskExecution("com.example.First#run()");
        ScheduledTaskExecution second = scheduledTaskExecution("com.example.Second#run()");
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                historyWith(first, second),
                null,
                null);

        // when.
        List<ScheduledTaskExecution> executions = subject.getScheduledTaskExecutions();

        // then.
        assertThat(executions).containsExactlyInAnyOrder(first, second);
    }

    @Test
    void reportsQuartzExecutionHistory_whenHistoryIsNotEmpty() {
        // given.
        QuartzJobExecutionResult execution = quartzExecutionHistory("scheduler", "execution-1");
        DefaultInsightsInfoProvider subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                null,
                quartzHistoryWith("scheduler", execution),
                null);

        // when.
        List<QuartzJobExecutionResult> executions = subject.getQuartzExecutionHistory();

        // then.
        assertThat(executions).containsExactly(execution);
    }

    @Test
    void reportsQuartzExecutionHistoryInInsights_whenHistoryIsNotEmpty() {
        // given.
        QuartzJobExecutionResult execution = quartzExecutionHistory("scheduler", "execution-1");
        DefaultInsightsInfoProvider subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                null,
                quartzHistoryWith("scheduler", execution),
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertThat(insights.getQuartzExecutionHistory()).containsExactly(execution);
    }

    @Test
    void reportsScheduledTaskExecutionsInInsights_whenHistoryIsNotEmpty() {
        // given.
        ScheduledTaskExecution execution = scheduledTaskExecution("com.example.First#run()");
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                historyWith(execution),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertThat(insights.getScheduledTaskExecutions()).containsExactly(execution);
    }

    @Test
    void reportsNoScheduledTaskExecutions_whenHistoryIsEmpty() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        List<ScheduledTaskExecution> executions = subject.getScheduledTaskExecutions();

        // then.
        assertThat(executions).isEmpty();
    }

    @Test
    void reportsNoQuartzExecutionHistory_whenHistoryIsAbsent() {
        // given.
        DefaultInsightsInfoProvider subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                null,
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertThat(subject.getQuartzExecutionHistory()).isEmpty();
        assertThat(insights.getQuartzExecutionHistory()).isEmpty();
    }

    @Test
    void returnsDisabledInsights_whenOptionsAreEmptyAndOsivDisabled() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getProjectLeyden(), APP_CDS, false);
        assertFeatureEnabled(insights.getHotSpot().getProjectLeyden(), AOT_CACHE, false);
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOGGING_ENABLED, false);
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOG_FILE_SPECIFIED, false);
        assertFeatureEnabled(insights.getHotSpot().getProjectLilliputh(), COMPACT_OBJECT_HEADERS, false);
        assertFeatureEnabled(insights.getSpringFramework(), OSIV, false);
    }

    @Test
    void returnsProjectLeydenInsightsEnabled_whenCorrespondingOptionsPresent() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                vmOptions("-XX:SharedArchiveFile=/path/to/archive.jsa", "-XX:AOTCache=/path/to/cache"),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getProjectLeyden(), APP_CDS, true);
        assertFeatureEnabled(insights.getHotSpot().getProjectLeyden(), AOT_CACHE, true);
    }

    @Test
    void returnsAppCdsEnabled_whenSharedArchiveFilePresent() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                vmOptions("-Xmx256m", "-XX:SharedArchiveFile=/path/to/archive.jsa"),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getProjectLeyden(), APP_CDS, true);
    }

    @Test
    void returnsGcLoggingEnabled_whenGcLogServiceReportsEnabled() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogEnabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOGGING_ENABLED, true);
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOG_FILE_SPECIFIED, false);
    }

    @Test
    void returnsGcLoggingDisabled_whenGcLogServiceReportsDisabled() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOGGING_ENABLED, false);
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOG_FILE_SPECIFIED, false);
    }

    @Test
    void returnsGcLoggingDisabled_whenGcLogServiceIsUnavailable() {
        // given: no GcLogService bean, e.g. because the HotSpot DiagnosticCommandMBean is unavailable.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                null,
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOGGING_ENABLED, false);
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOG_FILE_SPECIFIED, false);
    }

    @Test
    void returnsGcLoggingDisabled_whenGcLogServiceThrows() {
        // given: GcLogService is present but fails, e.g. a transient JMX invocation error.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                throwingGcLogService(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOGGING_ENABLED, false);
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOG_FILE_SPECIFIED, false);
    }

    @Test
    void returnsCompactObjectHeadersEnabled_whenOptionPresent() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                vmOptions("-XX:+UseCompactObjectHeaders"),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getProjectLilliputh(), COMPACT_OBJECT_HEADERS, true);
    }

    @Test
    void returnsGcLogFileSpecified_whenGcLogServiceReportsFileSpecified() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogFileSpecified(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getHotSpot().getGc(), GC_LOG_FILE_SPECIFIED, true);
    }

    @Test
    void returnsOsivEnabled_whenOpenSessionInViewEnabled() {
        // given.
        var subject = new DefaultInsightsInfoProvider(
                osivEnabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                emptyTransactionStatsCollector(),
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertFeatureEnabled(insights.getSpringFramework(), OSIV, true);
    }

    @Test
    void surfacesExternalCallsInPersistenceInsights() throws Exception {
        // given.
        DefaultTransactionStatsCollector collector = new DefaultTransactionStatsCollector();
        MethodClassKey key = new MethodClassKey(SampleService.class.getMethod("charge"), SampleService.class);
        TransactionExecutionProfile profile = new TransactionExecutionProfile(Instant.now());
        profile.recordExternalCall(
                new SimpleExternalCallRecord(TypeExternalCall.HTTP_CLIENT, "GET https://payments/charge", 15L));
        profile.complete();
        collector.recordTransaction(key, profile);

        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                collector,
                emptyTransactionAttributesRegistry(),
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        List<TransactionAggregatedProfile> transactions =
                insights.getPersistenceInsights().getTransactions();
        assertThat(transactions).hasSize(1);
        assertThat(transactions.get(0).getExternalCalls()).singleElement().satisfies(call -> {
            assertThat(call.getType())
                    .isEqualTo(com.axelixlabs.axelix.common.contract.metadata.TypeExternalCall.HTTP_CLIENT);
            assertThat(call.getTarget()).isEqualTo("GET https://payments/charge");
            assertThat(call.getStats().getMinMs()).isEqualTo(15L);
            assertThat(call.getStats().getMaxMs()).isEqualTo(15L);
            assertThat(call.getStats().getAverageMs()).isEqualTo(15L);
        });
    }

    @Test
    void surfacesTransactionDefinitionAttributesInPersistenceInsights() throws Exception {
        // given.
        DefaultTransactionStatsCollector collector = new DefaultTransactionStatsCollector();
        TransactionAttributesRegistry registry = new TransactionAttributesRegistry();
        MethodClassKey key = new MethodClassKey(SampleService.class.getMethod("charge"), SampleService.class);
        registry.register(key, new TransactionDefinitionAttributes("REQUIRES_NEW", "SERIALIZABLE", true));
        TransactionExecutionProfile profile = new TransactionExecutionProfile(Instant.now());
        profile.complete();
        collector.recordTransaction(key, profile);

        var subject = new DefaultInsightsInfoProvider(
                osivDisabled(),
                gcLogDisabled(),
                emptyVmOptions(),
                collector,
                registry,
                noOpJpaEntitiesProfileProvider(),
                null,
                emptyScheduledTaskExecutionHistory(),
                null,
                null);

        // when.
        Insights insights = subject.getInsight();

        // then.
        assertThat(insights.getPersistenceInsights().getTransactions())
                .singleElement()
                .satisfies(transaction -> {
                    assertThat(transaction.getPropagation()).isEqualTo("REQUIRES_NEW");
                    assertThat(transaction.getIsolation()).isEqualTo("SERIALIZABLE");
                    assertThat(transaction.getReadOnly()).isTrue();
                });
    }

    private static void assertFeatureEnabled(List<InsightFeature> features, FeatureId featureId, boolean enabled) {
        InsightFeature feature = findByFeatureId(features, featureId);

        assertThat(feature).isNotNull();
        assertThat(feature.getEnabled()).isEqualTo(enabled);
    }

    private static InsightFeature findByFeatureId(List<InsightFeature> features, FeatureId featureId) {
        return features.stream()
                .filter(f -> featureId.getId().equals(f.getFeatureId()))
                .findFirst()
                .orElse(null);
    }

    private static TransactionStatsCollector emptyTransactionStatsCollector() {
        return new DefaultTransactionStatsCollector();
    }

    private static TransactionAttributesRegistry emptyTransactionAttributesRegistry() {
        return new TransactionAttributesRegistry();
    }

    private static JpaEntitiesProfileProvider noOpJpaEntitiesProfileProvider() {
        return new NoOpJpaEntitiesProfileProvider();
    }

    private static ScheduledTaskExecutionHistory emptyScheduledTaskExecutionHistory() {
        return new ScheduledTaskExecutionHistory();
    }

    private static ScheduledTaskExecutionHistory historyWith(ScheduledTaskExecution... executions) {
        ScheduledTaskExecutionHistory history = emptyScheduledTaskExecutionHistory();
        for (ScheduledTaskExecution execution : executions) {
            history.record(execution);
        }
        return history;
    }

    private static QuartzExecutionHistory quartzHistoryWith(
            String schedulerName, QuartzJobExecutionResult... executions) {
        QuartzExecutionHistory history = new QuartzExecutionHistory();
        for (QuartzJobExecutionResult execution : executions) {
            history.record(schedulerName, execution);
        }
        return history;
    }

    private static QuartzJobExecutionResult quartzExecutionHistory(String schedulerName, String executionId) {
        return new QuartzJobExecutionResult()
                .executionId(executionId)
                .schedulerName(schedulerName)
                .jobName("job")
                .jobGroup("jobs")
                .triggerName("trigger")
                .triggerGroup("triggers")
                .startedAt("2026-01-01T00:00:00Z")
                .durationMillis(100L)
                .success(true);
    }

    private static ScheduledTaskExecution scheduledTaskExecution(String taskId) {
        return new ScheduledTaskExecution()
                .taskId(taskId)
                .startedAt("2026-01-01T00:00:00Z")
                .durationMillis(100L)
                .success(true)
                .errorType(null)
                .errorMessage(null);
    }

    private static VmOptionsAccessor emptyVmOptions() {
        return new VmOptionsAccessor(List.of());
    }

    private static VmOptionsAccessor vmOptions(String... options) {
        return new VmOptionsAccessor(List.of(options));
    }

    private static GcLogService gcLogDisabled() {
        return new TestGcLogService(
                new GcLogStatus().enabled(false).level(null).availableLevels(List.of("debug", "info")), false);
    }

    private static GcLogService gcLogEnabled() {
        return new TestGcLogService(
                new GcLogStatus().enabled(true).level("debug").availableLevels(List.of("debug", "info")), false);
    }

    private static GcLogService gcLogFileSpecified() {
        return new TestGcLogService(
                new GcLogStatus().enabled(false).level(null).availableLevels(List.of("debug", "info")), true);
    }

    private static GcLogService throwingGcLogService() {
        return new ThrowingGcLogService();
    }

    private static OpenSessionInViewStateProvider osivDisabled() {
        return () -> false;
    }

    private static OpenSessionInViewStateProvider osivEnabled() {
        return () -> true;
    }

    private static final class SampleService {
        public void charge() {}
    }

    private static final class TestGcLogService implements GcLogService {

        private final GcLogStatus status;
        private final boolean logFileSpecified;

        private TestGcLogService(GcLogStatus status, boolean logFileSpecified) {
            this.status = status;
            this.logFileSpecified = logFileSpecified;
        }

        @Override
        public GcLogStatus getStatus() {
            return status;
        }

        @Override
        public File getGcLogFile() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isGcLogFileSpecified() {
            return logFileSpecified;
        }

        @Override
        public void enable(String level) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void disable() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class ThrowingGcLogService implements GcLogService {

        @Override
        public GcLogStatus getStatus() {
            throw new GcLogException("simulated failure");
        }

        @Override
        public File getGcLogFile() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isGcLogFileSpecified() {
            throw new GcLogException("simulated failure");
        }

        @Override
        public void enable(String level) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void disable() {
            throw new UnsupportedOperationException();
        }
    }
}
