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
package com.axelixlabs.axelix.sbs.spring.autoconfiguration;

import java.lang.management.ManagementFactory;

import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.autoconfigure.actuate.endpoint.HealthEndpointAutoConfiguration;
import org.springframework.boot.health.contributor.Status;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import com.axelixlabs.axelix.common.contract.metadata.HealthStatus;
import com.axelixlabs.axelix.common.domain.version.AxelixVersionDiscoverer;
import com.axelixlabs.axelix.common.domain.version.CachingAxelixVersionDiscoverer;
import com.axelixlabs.axelix.common.domain.version.PropertiesAxelixVersionDiscoverer;
import com.axelixlabs.axelix.sbs.spring.autoconfiguration.annotations.AxelixAutoConfiguration;
import com.axelixlabs.axelix.sbs.spring.core.batch.SpringBatchExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.gclog.GcLogService;
import com.axelixlabs.axelix.sbs.spring.core.log.SLF4JLogger;
import com.axelixlabs.axelix.sbs.spring.core.master.AxelixInfoProperties;
import com.axelixlabs.axelix.sbs.spring.core.master.AxelixMetadataEndpoint;
import com.axelixlabs.axelix.sbs.spring.core.master.AxelixPingEndpoint;
import com.axelixlabs.axelix.sbs.spring.core.master.BasicRegistrationMetadataAssembler;
import com.axelixlabs.axelix.sbs.spring.core.master.DefaultBasicRegistrationMetadataAssembler;
import com.axelixlabs.axelix.sbs.spring.core.master.DefaultInstanceFeaturesDetector;
import com.axelixlabs.axelix.sbs.spring.core.master.DefaultOpenSessionInViewStateProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.HealthDetectionFunction;
import com.axelixlabs.axelix.sbs.spring.core.master.InstanceFeaturesDetector;
import com.axelixlabs.axelix.sbs.spring.core.master.LibraryInformationProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.MasterPingAssembler;
import com.axelixlabs.axelix.sbs.spring.core.master.OpenSessionInViewStateProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.DefaultInsightsInfoProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.InsightsInfoProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.JpaEntitiesProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.NoOpJpaEntitiesProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.master.insights.VmOptionsAccessor;
import com.axelixlabs.axelix.sbs.spring.core.persistence.repositories.JpaRepositoryProfileProvider;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.NoOpTransactionStatsCollector;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.TransactionAttributesRegistry;
import com.axelixlabs.axelix.sbs.spring.core.persistence.transaction.TransactionStatsCollector;
import com.axelixlabs.axelix.sbs.spring.core.quartz.QuartzExecutionHistory;
import com.axelixlabs.axelix.sbs.spring.core.sbom.ClasspathDependencySbom;
import com.axelixlabs.axelix.sbs.spring.core.scheduled.ScheduledTaskExecutionHistory;

/**
 * Auto-configuration of the endpoints that Axelix Master communicates with, i.e. {@link AxelixMetadataEndpoint}
 * and {@link AxelixPingEndpoint}, as well as the beans they depend on.
 *
 * @since 18.09.2025
 * @author Nikita Kirillov
 * @author Ilya Naumov
 * @author Vyacheslav Yanin
 */
@AxelixAutoConfiguration(
        after = {
            GarbageCollectionAutoConfiguration.class,
            HealthEndpointAutoConfiguration.class,
            AxelixInfoPropertiesAutoConfiguration.class,
            LibraryInformationProviderAutoConfiguration.class,
            TransactionMonitoringAutoConfiguration.class,
        })
public class AxelixMasterProtocolAutoConfiguration {

    @Bean
    public AxelixVersionDiscoverer axelixVersionDiscoverer() {
        return new CachingAxelixVersionDiscoverer(new PropertiesAxelixVersionDiscoverer("META-INF/axelix.properties"));
    }

    @Bean
    public OpenSessionInViewStateProvider openSessionInViewStateProvider(
            ConfigurableApplicationContext applicationContext) {
        return new DefaultOpenSessionInViewStateProvider(applicationContext.getBeanFactory());
    }

    @Bean
    public VmOptionsAccessor vmOptionsAccessor() {
        return new VmOptionsAccessor(ManagementFactory.getRuntimeMXBean().getInputArguments());
    }

    @Bean
    public InsightsInfoProvider insightsInfoProvider(
            OpenSessionInViewStateProvider openSessionInViewStateProvider,
            ObjectProvider<GcLogService> gcLogServiceProvider,
            VmOptionsAccessor vmOptionsAccessor,
            ObjectProvider<TransactionStatsCollector> transactionStatsCollectorProvider,
            ObjectProvider<TransactionAttributesRegistry> transactionAttributesRegistryProvider,
            ObjectProvider<JpaEntitiesProfileProvider> entitiesMapProvider,
            ObjectProvider<JpaRepositoryProfileProvider> repositoriesProvider,
            ObjectProvider<ScheduledTaskExecutionHistory> scheduledTaskExecutionHistoryProvider,
            ObjectProvider<QuartzExecutionHistory> quartzExecutionHistoryProvider,
            ObjectProvider<SpringBatchExecutionHistory> springBatchExecutionHistoryProvider) {

        return new DefaultInsightsInfoProvider(
                openSessionInViewStateProvider,
                gcLogServiceProvider.getIfAvailable(),
                vmOptionsAccessor,
                transactionStatsCollectorProvider.getIfAvailable(NoOpTransactionStatsCollector::new),
                transactionAttributesRegistryProvider.getIfAvailable(TransactionAttributesRegistry::new),
                entitiesMapProvider.getIfAvailable(NoOpJpaEntitiesProfileProvider::new),
                repositoriesProvider.getIfAvailable(),
                scheduledTaskExecutionHistoryProvider.getIfAvailable(),
                quartzExecutionHistoryProvider.getIfAvailable(),
                springBatchExecutionHistoryProvider.getIfAvailable());
    }

    @Bean
    public HealthDetectionFunction healthDetectionFunction(ObjectProvider<HealthEndpoint> healthEndpoint) {
        return () -> getCurrentHealth(healthEndpoint.getIfAvailable());
    }

    @Bean
    public InstanceFeaturesDetector instanceFeaturesDetector(
            ConfigurableApplicationContext applicationContext,
            ObjectProvider<JpaEntitiesProfileProvider> entitiesMapProvider) {
        return new DefaultInstanceFeaturesDetector(
                applicationContext.getBeanFactory(),
                entitiesMapProvider.getIfAvailable(NoOpJpaEntitiesProfileProvider::new));
    }

    @Bean
    public BasicRegistrationMetadataAssembler serviceMetadataAssembler(
            HealthDetectionFunction healthDetectionFunction,
            AxelixVersionDiscoverer axelixVersionDiscoverer,
            LibraryInformationProvider libraryInformationProvider,
            InsightsInfoProvider insightsInfoProvider,
            AxelixInfoProperties axelixInfoProperties,
            InstanceFeaturesDetector instanceFeaturesDetector) {

        return new DefaultBasicRegistrationMetadataAssembler(
                healthDetectionFunction,
                axelixVersionDiscoverer,
                libraryInformationProvider,
                insightsInfoProvider,
                axelixInfoProperties,
                instanceFeaturesDetector,
                new ClasspathDependencySbom(),
                new SLF4JLogger(LoggerFactory.getLogger(DefaultBasicRegistrationMetadataAssembler.class)));
    }

    @Bean
    public MasterPingAssembler masterPingAssembler(
            HealthDetectionFunction healthDetectionFunction, InsightsInfoProvider insightsInfoProvider) {
        return new MasterPingAssembler(healthDetectionFunction, insightsInfoProvider);
    }

    @Bean
    public AxelixMetadataEndpoint axelixMetadataEndpoint(
            BasicRegistrationMetadataAssembler basicRegistrationMetadataAssembler) {
        return new AxelixMetadataEndpoint(basicRegistrationMetadataAssembler);
    }

    @Bean
    public AxelixPingEndpoint axelixPingEndpoint(MasterPingAssembler masterPingAssembler) {
        return new AxelixPingEndpoint(masterPingAssembler);
    }

    private HealthStatus getCurrentHealth(@Nullable HealthEndpoint healthEndpoint) {
        if (healthEndpoint == null) {
            return HealthStatus.UP;
        }

        Status status = healthEndpoint.health().getStatus();

        if (status == Status.UP) {
            return HealthStatus.UP;
        }

        if (status == Status.DOWN) {
            return HealthStatus.DOWN;
        }

        // defaulting to unknown in case of UNKNOWN, OUT_OF_SERVICE and custom statuses
        return HealthStatus.UNKNOWN;
    }
}
