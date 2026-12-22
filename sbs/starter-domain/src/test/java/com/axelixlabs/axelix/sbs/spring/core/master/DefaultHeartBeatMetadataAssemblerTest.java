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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.SpringBootVersion;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.SpringVersion;
import org.springframework.core.io.Resource;
import org.springframework.test.context.TestPropertySource;

import com.axelixlabs.axelix.common.contract.heartbeatv2.HeartBeatMetadataV2;
import com.axelixlabs.axelix.common.contract.initialregistrationrequest.InitialSelfRegistrationRequest;
import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.HealthStatus;
import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionResult;
import com.axelixlabs.axelix.common.domain.version.AxelixVersionDiscoverer;
import com.axelixlabs.axelix.sbs.spring.core.config.HeartBeatConfigurationProperties;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.DefaultInsightsInfoProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.InsightsInfoProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.NoOpJpaEntitiesProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.VmOptionsAccessor;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.DefaultTransactionStatsCollector;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.TransactionAttributesRegistry;
import com.axelixlabs.axelix.sbs.spring.core.quartz.QuartzExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.sbom.ClasspathDependencySbom;
import com.axelixlabs.axelix.sbs.spring.core.testutils.NoOpLogger;
import com.axelixlabs.axelix.sbs.spring.core.utils.TestInsightsInfoProvider;

import static com.axelixlabs.axelix.sbs.spring.core.master.AxelixInfoPropertiesLoader.AXELIX_INFO_LOCATION;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for {@link DefaultHeartBeatMetadataAssembler}.
 *
 * @since 06.02.2026
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 * @author Ilya Naumov
 * @author Vyacheslav Yanin
 */
@SpringBootTest(classes = DefaultHeartBeatMetadataAssemblerTest.TestApplication.class)
@TestPropertySource(
        properties = {
            "axelix.sbs.discovery.instance-name=testApp",
            "axelix.sbs.discovery.master-url=http://localhost:8080/",
            "axelix.sbs.discovery.instance-actuator-url=http://localhost:8089/actuator"
        })
class DefaultHeartBeatMetadataAssemblerTest {

    /**
     * The test-classpath stand-in for the SBOM the Axelix build plugins package into the archive.
     */
    private static final String DEPENDENCIES_RESOURCE = "axelix/sbom-test/dependencies.cdx.json";

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({CurrentConfig.class})
    static class TestApplication {}

    @Autowired
    private HeartBeatMetadataAssembler subject;

    @Autowired
    private BasicRegistrationMetadataAssembler service;

    @Autowired
    private HealthDetectionFunction healthDetectionFunction;

    @Autowired
    private InsightsInfoProvider insightsInfoProvider;

    @Autowired
    private HeartBeatConfigurationProperties properties;

    @Autowired
    private AxelixVersionDiscoverer axelixVersionDiscoverer;

    @Autowired
    private LibraryInformationProvider libraryInformationProvider;

    @Autowired
    private AxelixInfoProperties axelixInfoProperties;

    @TestConfiguration
    static class CurrentConfig {

        @Bean
        @ConfigurationProperties(prefix = HeartBeatConfigurationProperties.CONFIG_PROPS_PREFIX)
        public HeartBeatConfigurationProperties heartBeatConfigurationProperties() {
            return new HeartBeatConfigurationProperties();
        }

        @Bean
        public HeartBeatMetadataAssembler heartBeatMetadataAssembler(
                BasicRegistrationMetadataAssembler basicRegistrationMetadataAssembler,
                HealthDetectionFunction healthDetectionFunction,
                InsightsInfoProvider insightsInfoProvider,
                HeartBeatConfigurationProperties heartBeatConfigurationProperties) {
            return new DefaultHeartBeatMetadataAssembler(
                    basicRegistrationMetadataAssembler,
                    healthDetectionFunction,
                    insightsInfoProvider,
                    heartBeatConfigurationProperties);
        }

        @Bean
        HealthDetectionFunction healthDetectionFunction() {
            return () -> HealthStatus.UP;
        }

        @Bean
        AxelixVersionDiscoverer axelixVersionDiscoverer() {
            return () -> "1.1.3";
        }

        @Bean
        public LibraryInformationProvider libraryInformationProvider() {
            return new TestLibraryInformationProvider();
        }

        @Bean
        InsightsInfoProvider insightsInfoProvider() {
            return new TestInsightsInfoProvider();
        }

        @Bean
        public AxelixInfoProperties axelixInfoProperties(@Value(AXELIX_INFO_LOCATION) Resource axelixInfoResource)
                throws IOException {

            try (InputStream inputStream = axelixInfoResource.getInputStream()) {
                return AxelixInfoPropertiesLoader.load(inputStream);
            }
        }

        @Bean
        public DefaultBasicRegistrationMetadataAssembler serviceMetadataAssembler(
                HealthDetectionFunction healthDetectionFunction,
                AxelixVersionDiscoverer axelixVersionDiscoverer,
                LibraryInformationProvider libraryInformationProvider,
                InsightsInfoProvider insightsInfoProvider,
                AxelixInfoProperties axelixInfoProperties) {
            return new DefaultBasicRegistrationMetadataAssembler(
                    healthDetectionFunction,
                    axelixVersionDiscoverer,
                    libraryInformationProvider,
                    insightsInfoProvider,
                    axelixInfoProperties,
                    () -> Set.of(),
                    new ClasspathDependencySbom(DEPENDENCIES_RESOURCE),
                    new NoOpLogger());
        }
    }

    @Test
    void shouldAssembleInitialRegistrationRequestGivenService() {
        // when.
        InitialSelfRegistrationRequest metadata = subject.assembleRegistrationRequest();
        BasicRegistrationMetadata basicMetadata = metadata.getBasicRegistrationMetadata();

        // then.
        assertThat(metadata.getInstanceId()).isNotBlank();
        assertThat(metadata.getInstanceName()).startsWith("testApp-").hasSize("testApp-".length() + 8);
        assertThat(metadata.getInstanceActuatorUrl()).isEqualTo("http://localhost:8089/actuator");
        assertThat(metadata.getDeploymentAt()).isNotBlank();
        assertThat(Instant.parse(metadata.getDeploymentAt()).isBefore(Instant.now()))
                .isTrue();
        assertThat(basicMetadata.getVersion()).isEqualTo("1.1.3");
        assertThat(basicMetadata.getServiceVersion()).isEqualTo("1.0.0-SNAPSHOT");
        assertThat(basicMetadata.getCommitShortSha()).isEqualTo("a8b0929");
        assertThat(basicMetadata.getHealthStatus()).isEqualTo(HealthStatus.UP);
        assertThat(basicMetadata.getGcInUse()).isNotNull();
        assertThat(basicMetadata.getSoftwareVersions().getSpringBoot()).isEqualTo(SpringBootVersion.getVersion());
        assertThat(basicMetadata.getSoftwareVersions().getSpringFramework()).isEqualTo(SpringVersion.getVersion());
        assertThat(basicMetadata.getSbom())
                .contains("\"bomFormat\": \"CycloneDX\"")
                .contains("\"specVersion\": \"1.6\"");
    }

    @Test
    void shouldRegisterWithoutSbomWhenTheApplicationCarriesNone() {
        // given. the application was built without an Axelix build plugin.
        DefaultHeartBeatMetadataAssembler assembler = new DefaultHeartBeatMetadataAssembler(
                metadataAssemblerWith(new ClasspathDependencySbom("axelix/sbom-test/no-such-file.cdx.json")),
                healthDetectionFunction,
                insightsInfoProvider,
                properties);

        // when.
        InitialSelfRegistrationRequest metadata = assembler.assembleRegistrationRequest();

        // then.
        assertThat(metadata.getBasicRegistrationMetadata().getSbom()).isNull();
    }

    @Test
    void shouldRegisterWithoutSbomWhenItCannotBeRead() {
        // given.
        ClasspathDependencySbom unreadableSbom = new ClasspathDependencySbom() {
            @Override
            public Optional<byte[]> read() {
                throw new UncheckedIOException(new IOException("corrupted archive"));
            }
        };

        // when.
        DefaultHeartBeatMetadataAssembler assembler = new DefaultHeartBeatMetadataAssembler(
                metadataAssemblerWith(unreadableSbom), healthDetectionFunction, insightsInfoProvider, properties);

        // then.
        assertThat(assembler
                        .assembleRegistrationRequest()
                        .getBasicRegistrationMetadata()
                        .getSbom())
                .isNull();
    }

    @Test
    void scansRepositoriesOnlyForRegistration() {
        // given.
        AtomicInteger scans = new AtomicInteger();
        JpaRepositoryProfileProvider repositories = new JpaRepositoryProfileProvider(
                () -> {
                    scans.incrementAndGet();
                    return List.of();
                },
                new NoOpLogger());
        InsightsInfoProvider insights = new DefaultInsightsInfoProvider(
                () -> false,
                null,
                new VmOptionsAccessor(List.of()),
                new DefaultTransactionStatsCollector(),
                new TransactionAttributesRegistry(),
                new NoOpJpaEntitiesProfileProvider(),
                repositories,
                null,
                null,
                null);
        BasicRegistrationMetadataAssembler metadata = metadataAssemblerWith(new ClasspathDependencySbom(), insights);
        DefaultHeartBeatMetadataAssembler assembler =
                new DefaultHeartBeatMetadataAssembler(metadata, healthDetectionFunction, insights, properties);

        // when.
        InitialSelfRegistrationRequest registration = assembler.assembleRegistrationRequest();
        assembler.assembleHeartBeatV2();
        new MasterPingAssembler(healthDetectionFunction, insights).assemble();

        // then.
        assertThat(registration
                        .getBasicRegistrationMetadata()
                        .getInsights()
                        .getPersistenceInsights()
                        .getJpaRepositories()
                        .getRepositories())
                .isEmpty();
        assertThat(scans.get()).isEqualTo(1);
    }

    @Test
    void shouldAssembleHeartBeatV2OfGivenService() {
        // when.
        HeartBeatMetadataV2 heartBeat = subject.assembleHeartBeatV2();

        // then.
        assertThat(heartBeat.getInstanceId())
                .isEqualTo(subject.assembleRegistrationRequest().getInstanceId());
        assertThat(heartBeat.getHealthStatus()).isEqualTo(HealthStatus.UP);
        assertThat(heartBeat.getMemoryDetails().getHeap()).isPositive();
        assertThat(heartBeat.getTransactions()).isEmpty();
        assertThat(heartBeat.getScheduledTaskExecutions()).isEmpty();
    }

    @Test // GH-1292
    void shouldReturnStableInstanceNameOnRepeatedCalls() {
        // when.
        InitialSelfRegistrationRequest firstMetadata = subject.assembleRegistrationRequest();
        InitialSelfRegistrationRequest secondMetadata = subject.assembleRegistrationRequest();

        // then.
        assertThat(firstMetadata.getInstanceName()).isEqualTo(secondMetadata.getInstanceName());
    }

    @Test // GH-1292
    void shouldReturnDifferentInstanceNameForDifferentInstances() {
        // given.
        DefaultHeartBeatMetadataAssembler assembler1 = new DefaultHeartBeatMetadataAssembler(
                service, healthDetectionFunction, insightsInfoProvider, properties);
        DefaultHeartBeatMetadataAssembler assembler2 = new DefaultHeartBeatMetadataAssembler(
                service, healthDetectionFunction, insightsInfoProvider, properties);

        // when.
        InitialSelfRegistrationRequest metadata1 = assembler1.assembleRegistrationRequest();
        InitialSelfRegistrationRequest metadata2 = assembler2.assembleRegistrationRequest();

        // then.
        assertThat(metadata1.getInstanceName()).startsWith("testApp-");
        assertThat(metadata2.getInstanceName()).startsWith("testApp-");
        assertThat(metadata1.getInstanceName()).isNotEqualTo(metadata2.getInstanceName());
    }

    @Test // the heartbeat metadata assembling must not fail when the scheduled task execution history is absent.
    void shouldReportNoScheduledTaskExecutions_whenHistoryIsAbsent() {
        // given.
        DefaultHeartBeatMetadataAssembler assembler = new DefaultHeartBeatMetadataAssembler(
                service, healthDetectionFunction, insightsInfoProviderWithoutHistory(), properties);

        // when.
        HeartBeatMetadataV2 heartBeat = assembler.assembleHeartBeatV2();

        // then.
        assertThat(heartBeat.getScheduledTaskExecutions()).isEmpty();
    }

    @Test
    void shouldReportQuartzExecutionHistory() {
        // given.
        QuartzJobExecutionResult execution = new QuartzJobExecutionResult()
                .executionId("execution-1")
                .schedulerName("quartzScheduler")
                .jobName("job")
                .jobGroup("jobs")
                .triggerName("trigger")
                .triggerGroup("triggers")
                .startedAt("2026-01-01T00:00:00Z")
                .durationMillis(100L)
                .success(true);
        QuartzExecutionHistory history = new QuartzExecutionHistory();
        history.record("quartzScheduler", execution);
        DefaultHeartBeatMetadataAssembler assembler = new DefaultHeartBeatMetadataAssembler(
                service, healthDetectionFunction, insightsInfoProviderWithQuartzHistory(history), properties);

        // when.
        HeartBeatMetadataV2 heartBeat = assembler.assembleHeartBeatV2();

        // then.
        assertThat(heartBeat.getQuartzExecutionHistory()).containsExactly(execution);
    }

    @Test
    void shouldReportNoQuartzExecutionHistory_whenHistoryIsAbsent() {
        // given.
        DefaultHeartBeatMetadataAssembler assembler = new DefaultHeartBeatMetadataAssembler(
                service, healthDetectionFunction, insightsInfoProviderWithoutHistory(), properties);

        // when.
        HeartBeatMetadataV2 heartBeat = assembler.assembleHeartBeatV2();

        // then.
        assertThat(heartBeat.getQuartzExecutionHistory()).isEmpty();
    }

    private static DefaultInsightsInfoProvider insightsInfoProviderWithoutHistory() {
        return new DefaultInsightsInfoProvider(
                () -> false,
                null,
                new VmOptionsAccessor(List.of()),
                new DefaultTransactionStatsCollector(),
                new TransactionAttributesRegistry(),
                new NoOpJpaEntitiesProfileProvider(),
                null,
                null,
                null,
                null);
    }

    private static DefaultInsightsInfoProvider insightsInfoProviderWithQuartzHistory(QuartzExecutionHistory history) {
        return new DefaultInsightsInfoProvider(
                () -> false,
                null,
                new VmOptionsAccessor(List.of()),
                new DefaultTransactionStatsCollector(),
                new TransactionAttributesRegistry(),
                new NoOpJpaEntitiesProfileProvider(),
                null,
                null,
                history,
                null);
    }

    private DefaultBasicRegistrationMetadataAssembler metadataAssemblerWith(ClasspathDependencySbom sbom) {
        return metadataAssemblerWith(sbom, insightsInfoProvider);
    }

    private DefaultBasicRegistrationMetadataAssembler metadataAssemblerWith(
            ClasspathDependencySbom sbom, InsightsInfoProvider insights) {
        return new DefaultBasicRegistrationMetadataAssembler(
                healthDetectionFunction,
                axelixVersionDiscoverer,
                libraryInformationProvider,
                insights,
                axelixInfoProperties,
                () -> Set.of(),
                sbom,
                new NoOpLogger());
    }
}
