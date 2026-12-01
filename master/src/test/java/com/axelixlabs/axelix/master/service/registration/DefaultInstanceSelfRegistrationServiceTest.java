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
package com.axelixlabs.axelix.master.service.registration;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import com.axelixlabs.axelix.common.contract.heartbeatv2.HeartBeatMetadataV2;
import com.axelixlabs.axelix.common.contract.initialregistrationrequest.InitialSelfRegistrationRequest;
import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.HealthStatus;
import com.axelixlabs.axelix.common.contract.metadata.MemoryDetails;
import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskLaunchType;
import com.axelixlabs.axelix.common.contract.metadata.TransactionAggregatedProfile;
import com.axelixlabs.axelix.master.domain.MemoryUsage;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.ScheduledTaskExecutionResult;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.service.InstanceFactory;
import com.axelixlabs.axelix.master.service.convert.QuartzExecutionResultConverter;
import com.axelixlabs.axelix.master.service.convert.ScheduledTaskExecutionResultConverter;
import com.axelixlabs.axelix.master.service.ecosystem.DependencyAnalysisService;
import com.axelixlabs.axelix.master.service.quartz.QuartzExecutionHistoryService;
import com.axelixlabs.axelix.master.service.scheduled.ScheduledTaskExecutionHistoryService;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.TestMetadataFactory;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DefaultInstanceSelfRegistrationService}.
 *
 * @author Vyacheslav Yanin
 */
@ExtendWith(MockitoExtension.class)
class DefaultInstanceSelfRegistrationServiceTest {

    private static final String INSTANCE_ID = UUID.randomUUID().toString();
    private static final String INSTANCE_NAME = "petclinic";
    private static final String DEPLOYMENT_AT = "2025-02-03T13:29:29Z";
    private static final String ACTUATOR_URL = "http://localhost:8080/actuator";
    private static final String GROUP_ID = "org.springframework.samples";
    private static final String ARTIFACT_ID = "petclinic";
    private static final long HEAP = 2048L;
    private static final String SBOM = "{\"bomFormat\":\"CycloneDX\"}";

    private static final ScheduledTaskExecutionResult SCHEDULED_RESULT = new ScheduledTaskExecutionResult(
            "scheduled-result",
            GROUP_ID,
            ARTIFACT_ID,
            INSTANCE_ID,
            INSTANCE_NAME,
            "task",
            Instant.parse(DEPLOYMENT_AT),
            5L,
            true,
            ScheduledTaskLaunchType.SCHEDULED,
            null,
            null);

    private static final QuartzExecutionResult QUARTZ_RESULT = new QuartzExecutionResult(
            "quartz-result",
            GROUP_ID,
            ARTIFACT_ID,
            INSTANCE_ID,
            INSTANCE_NAME,
            "scheduler",
            "job",
            "job-group",
            "trigger",
            "trigger-group",
            Instant.parse(DEPLOYMENT_AT),
            5L,
            true,
            null,
            null);

    @Mock
    private InstanceFactory instanceFactory;

    @Mock
    private ScheduledTaskExecutionResultConverter scheduledTaskExecutionResultConverter;

    @Mock
    private QuartzExecutionResultConverter quartzExecutionResultConverter;

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private InstanceRegistry instanceRegistry;

    @Mock
    private DatabaseHistoricalApplicationSnapshotService databaseHistoricalApplicationSnapshotService;

    @Mock
    private ScheduledTaskExecutionHistoryService scheduledTaskExecutionHistoryService;

    @Mock
    private QuartzExecutionHistoryService quartzExecutionHistoryService;

    @Mock
    private DependencyAnalysisService dependencyAnalysisService;

    private DefaultInstanceSelfRegistrationService subject;

    @BeforeEach
    void setUp() {
        subject = new DefaultInstanceSelfRegistrationService(
                instanceFactory,
                scheduledTaskExecutionResultConverter,
                quartzExecutionResultConverter,
                transactionTemplate,
                instanceRegistry,
                databaseHistoricalApplicationSnapshotService,
                scheduledTaskExecutionHistoryService,
                quartzExecutionHistoryService,
                dependencyAnalysisService);
    }

    @Nested
    class Register {

        @Test
        void shouldCreateAndRegisterTheInstanceWithItsReportedState() {
            // given.
            BasicRegistrationMetadata metadata = TestMetadataFactory.create(GROUP_ID, ARTIFACT_ID);
            InitialSelfRegistrationRequest request = request(metadata);
            Instance instance = TestInstanceFactory.create(INSTANCE_ID);
            when(instanceFactory.createInstance(
                            eq(INSTANCE_ID),
                            eq(INSTANCE_NAME),
                            eq(DEPLOYMENT_AT),
                            any(Instant.class),
                            eq(ACTUATOR_URL),
                            same(metadata)))
                    .thenReturn(instance);
            when(scheduledTaskExecutionResultConverter.convert(request)).thenReturn(Set.of(SCHEDULED_RESULT));
            when(quartzExecutionResultConverter.convert(request)).thenReturn(Set.of(QUARTZ_RESULT));
            givenTransactionRunsSynchronously();

            // when.
            subject.register(request);

            // then.
            verify(transactionTemplate).executeWithoutResult(any());
            verify(instanceRegistry).register(instance);
            verify(databaseHistoricalApplicationSnapshotService).reloadCurrentState(metadata);
            verify(scheduledTaskExecutionHistoryService).append(Set.of(SCHEDULED_RESULT));
            verify(quartzExecutionHistoryService).append(Set.of(QUARTZ_RESULT));
            verifyNoInteractions(dependencyAnalysisService);
        }

        @Test
        void shouldStoreTheSbomReportedOnRegistration() {
            // given.
            BasicRegistrationMetadata metadata =
                    TestMetadataFactory.create(GROUP_ID, ARTIFACT_ID).sbom(SBOM);
            InitialSelfRegistrationRequest request = request(metadata);
            Instance instance = TestInstanceFactory.create(INSTANCE_ID);
            when(instanceFactory.createInstance(
                            eq(INSTANCE_ID),
                            eq(INSTANCE_NAME),
                            eq(DEPLOYMENT_AT),
                            any(Instant.class),
                            eq(ACTUATOR_URL),
                            same(metadata)))
                    .thenReturn(instance);
            givenTransactionRunsSynchronously();

            // when.
            subject.register(request);

            // then.
            verify(dependencyAnalysisService).store(instance, SBOM);
        }

        @Test
        void shouldNotTouchTheStateWhenTheInstanceCannotBeCreated() {
            // given.
            BasicRegistrationMetadata metadata = TestMetadataFactory.create(GROUP_ID, ARTIFACT_ID);
            InitialSelfRegistrationRequest request = request(metadata);
            when(instanceFactory.createInstance(
                            eq(INSTANCE_ID),
                            eq(INSTANCE_NAME),
                            eq(DEPLOYMENT_AT),
                            any(Instant.class),
                            eq(ACTUATOR_URL),
                            same(metadata)))
                    .thenThrow(IllegalArgumentException.class);

            // when / then.
            assertThatThrownBy(() -> subject.register(request)).isInstanceOf(IllegalArgumentException.class);
            verifyNoInteractions(
                    scheduledTaskExecutionResultConverter,
                    quartzExecutionResultConverter,
                    transactionTemplate,
                    instanceRegistry,
                    databaseHistoricalApplicationSnapshotService,
                    scheduledTaskExecutionHistoryService,
                    quartzExecutionHistoryService,
                    dependencyAnalysisService);
        }
    }

    @Nested
    class RegisterByHeartbeat {

        @ParameterizedTest
        @MethodSource("healthStatuses")
        void shouldRefreshTheInstanceWithTheHeartbeatStatus(
                HealthStatus healthStatus, Instance.InstanceStatus expected) {
            // given.
            Instance instance = TestInstanceFactory.create(INSTANCE_ID);
            HeartBeatMetadataV2 heartbeat = heartbeat(healthStatus);
            givenTransactionRunsSynchronously();

            // when.
            subject.acceptHeartbeat(instance, heartbeat);

            // then.
            verify(instanceRegistry).refreshFromHeartbeat(InstanceId.of(INSTANCE_ID), expected, new MemoryUsage(HEAP));
        }

        @Test
        void shouldReloadTransactionsAndAppendTheReportedExecutionHistories() {
            // given.
            Instance instance = TestInstanceFactory.create(INSTANCE_ID);
            List<TransactionAggregatedProfile> transactions = List.of(new TransactionAggregatedProfile());
            HeartBeatMetadataV2 heartbeat = heartbeat(HealthStatus.UP).transactions(transactions);
            when(scheduledTaskExecutionResultConverter.convert(instance, heartbeat))
                    .thenReturn(Set.of(SCHEDULED_RESULT));
            when(quartzExecutionResultConverter.convert(instance, heartbeat)).thenReturn(Set.of(QUARTZ_RESULT));
            givenTransactionRunsSynchronously();

            // when.
            subject.acceptHeartbeat(instance, heartbeat);

            // then.
            verify(transactionTemplate).executeWithoutResult(any());
            verify(databaseHistoricalApplicationSnapshotService)
                    .reloadTransactions(instance.applicationId(), transactions);
            verify(scheduledTaskExecutionHistoryService).append(Set.of(SCHEDULED_RESULT));
            verify(quartzExecutionHistoryService).append(Set.of(QUARTZ_RESULT));
        }

        static Stream<Arguments> healthStatuses() {
            return Stream.of(
                    Arguments.of(HealthStatus.UP, Instance.InstanceStatus.UP),
                    Arguments.of(HealthStatus.DOWN, Instance.InstanceStatus.DOWN),
                    Arguments.of(HealthStatus.UNKNOWN, Instance.InstanceStatus.UNKNOWN));
        }
    }

    private void givenTransactionRunsSynchronously() {
        doAnswer(invocation -> {
                    Consumer<TransactionStatus> action = invocation.getArgument(0);
                    action.accept(null);
                    return null;
                })
                .when(transactionTemplate)
                .executeWithoutResult(any());
    }

    private static InitialSelfRegistrationRequest request(BasicRegistrationMetadata metadata) {
        return new InitialSelfRegistrationRequest()
                .instanceId(INSTANCE_ID)
                .instanceName(INSTANCE_NAME)
                .instanceActuatorUrl(ACTUATOR_URL)
                .deploymentAt(DEPLOYMENT_AT)
                .basicRegistrationMetadata(metadata);
    }

    private static HeartBeatMetadataV2 heartbeat(HealthStatus healthStatus) {
        return new HeartBeatMetadataV2()
                .instanceId(INSTANCE_ID)
                .healthStatus(healthStatus)
                .memoryDetails(new MemoryDetails().heap(HEAP));
    }
}
