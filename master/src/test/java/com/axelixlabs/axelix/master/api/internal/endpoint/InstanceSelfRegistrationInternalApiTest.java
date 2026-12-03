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
package com.axelixlabs.axelix.master.api.internal.endpoint;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.axelixlabs.axelix.common.auth.core.TechUser;
import com.axelixlabs.axelix.common.auth.service.JwtSigningStrategyFactory;
import com.axelixlabs.axelix.common.auth.service.tech.TechUserJwtSerializer;
import com.axelixlabs.axelix.common.contract.metadata.InstanceFeature;
import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;
import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskLaunchType;
import com.axelixlabs.axelix.common.contract.metadata.TransactionOrigin;
import com.axelixlabs.axelix.common.domain.insights.GarbageCollector;
import com.axelixlabs.axelix.master.autoconfiguration.auth.properties.JwtProperties;
import com.axelixlabs.axelix.master.domain.ApplicationDependencies;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot.SnapshotId;
import com.axelixlabs.axelix.master.domain.JavaVersion;
import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;
import com.axelixlabs.axelix.master.domain.ScheduledTaskExecutionResult;
import com.axelixlabs.axelix.master.domain.instance.DetectedFeatures;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.domain.instance.InstanceSbom;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.CapturingIamWebInterceptor;
import com.axelixlabs.axelix.master.utils.CycloneDxDocuments;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Integration tests for {@link InstanceSelfRegistrationInternalApi}
 *
 * @author Sergey Cherkasov
 * @author Nikita Kirillov
 * @author Vyacheslav Yanin
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(CapturingIamWebInterceptor.class)
public class InstanceSelfRegistrationInternalApiTest {

    private static final String TEST_INSTANCE_ID = "3c994958-924f-4a12-87d0-a8782e97af10";

    // language=json
    private static final String JSON_REQUEST = """
        {
           "basicRegistrationMetadata" : {
             "version" : "1.4.0-SNAPSHOT",
             "serviceVersion" : "3.5.0-SNAPSHOT",
             "groupId" : "org.springframework.samples",
             "artifactId" : "petclinic",
             "commitShortSha" : "a8b0929",
             "jdkVendor" : "BellSoft",
             "gcInUse" : "G1",
             "softwareVersions" : {
               "springBoot" : "3.5.0",
               "java" : "25",
               "springFramework" : "6.1.2",
               "kotlin" : null
             },
             "healthStatus" : "UP",
             "memoryDetails" : {
               "heap" : 12000
             },
             "insights" : {
               "hotSpot" : {
                 "projectLeyden" : [
                   {
                     "featureId" : "AotCache",
                     "enabled" : false
                   },
                   {
                     "featureId" : "AppCDS",
                     "enabled" : true
                   }
                 ],
                 "gc" : [
                   {
                     "featureId" : "GCLoggingEnabled",
                     "enabled" : false
                   },
                   {
                     "featureId" : "GCLogFileSpecified",
                     "enabled" : false
                   }
                 ],
                 "projectLilliputh" : [
                   {
                     "featureId" : "CompactObjectHeaders",
                     "enabled" : false
                   }
                 ]
               },
               "springFramework" : [
                 {
                   "featureId" : "OSIV",
                   "enabled" : true
                 }
               ],
               "persistenceInsights" : {
                 "transactions" : [
                   {
                     "transactionOrigin" : "APPLICATION_DECLARATIVE",
                     "transactionalKey" : {
                       "className" : "com.example.OwnerService",
                       "methodName" : "saveOwner"
                     },
                     "transactionOverallStats" : {
                       "minMs" : 1,
                       "maxMs" : 10,
                       "averageMs" : 5
                     },
                     "lazyLoadingTargets" : [ ],
                     "inMemoryPagination" : {
                       "com.example.Pet" : 2
                     }
                   }
                 ]
               },
               "scheduledTaskExecutions" : [
                 {
                   "taskId" : "com.example.OwnerJob#run()",
                   "startedAt" : "2026-09-27T10:00:00.123Z",
                   "durationMillis" : 1500,
                   "success" : false,
                   "launchType" : "SCHEDULED",
                   "errorType" : "NullPointerException",
                   "errorMessage" : "boom"
                 }
               ],
               "quartzExecutionHistory" : [
                 {
                   "type" : "MANUAL",
               "executionId" : "quartz-registration-execution",
                   "schedulerName" : "quartzScheduler",
                   "jobName" : "sample",
                   "jobGroup" : "jobs",
                   "triggerName" : "cron",
                   "triggerGroup" : "triggers",
                   "startedAt" : "2026-09-27T10:00:00.123Z",
                   "durationMillis" : 1500,
                   "success" : false,
                   "errorType" : "IllegalStateException",
                   "errorMessage" : "quartz boom"
                 }
               ]
             }
           },
           "instanceId" : "%s",
           "instanceName" : "petclinic",
           "instanceActuatorUrl" : "http://localhost:8080/actuator",
           "deploymentAt" : "2025-02-03T13:29:29Z"
     }
    """.formatted(TEST_INSTANCE_ID);

    // language=json
    private static final String JSON_HEARTBEAT_V2 = """
        {
           "instanceId" : "%s",
           "healthStatus" : "DOWN",
           "memoryDetails" : {
             "heap" : 34000
           },
           "scheduledTaskExecutions" : [
             {
               "taskId" : "com.example.OwnerJob#run()",
               "startedAt" : "2026-09-27T10:00:00.123Z",
               "durationMillis" : 1500,
               "success" : false,
               "launchType" : "SCHEDULED",
               "errorType" : "NullPointerException",
               "errorMessage" : "boom"
             },
             {
               "taskId" : "com.example.OwnerJob#run()",
               "startedAt" : "2026-09-27T10:01:00.456Z",
               "durationMillis" : 700,
               "success" : true,
               "launchType" : "MANUAL"
             }
           ],
           "quartzExecutionHistory" : [
             {
               "type" : "MANUAL",
               "executionId" : "quartz-registration-execution",
               "schedulerName" : "quartzScheduler",
               "jobName" : "sample",
               "jobGroup" : "jobs",
               "triggerName" : "cron",
               "triggerGroup" : "triggers",
               "startedAt" : "2026-09-27T10:00:00.123Z",
               "durationMillis" : 1500,
               "success" : false,
               "errorType" : "IllegalStateException",
               "errorMessage" : "quartz boom"
             },
             {
               "type" : "MANUAL",
               "executionId" : "quartz-heartbeat-execution",
               "schedulerName" : "quartzScheduler",
               "jobName" : "sample",
               "jobGroup" : "jobs",
               "triggerName" : "cron",
               "triggerGroup" : "triggers",
               "startedAt" : "2026-09-27T10:02:00.789Z",
               "durationMillis" : 700,
               "success" : true
             }
           ],
           "transactions" : [
             {
               "transactionOrigin" : "APPLICATION_DECLARATIVE",
               "transactionalKey" : {
                 "className" : "com.example.VetService",
                 "methodName" : "findVets"
               },
               "transactionOverallStats" : {
                 "minMs" : 2,
                 "maxMs" : 40,
                 "averageMs" : 12
               },
               "lazyLoadingTargets" : [ ],
               "inMemoryPagination" : { },
               "externalCalls" : [ ]
             }
           ]
     }
    """.formatted(TEST_INSTANCE_ID);

    @LocalServerPort
    private int port;

    @Autowired
    private RestTestClientBuilder restTemplate;

    @Autowired
    private InstanceRegistry instanceRegistry;

    @Autowired
    private CapturingIamWebInterceptor capturingIamWebInterceptor;

    @Autowired
    private JdbcAggregateTemplate jdbcAggregateTemplate;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        jdbcAggregateTemplate.deleteAll(Instance.class);
        jdbcAggregateTemplate.deleteAll(HistoricalApplicationSnapshot.class);
        jdbcAggregateTemplate.deleteAll(ScheduledTaskExecutionResult.class);
        jdbcAggregateTemplate.deleteAll(QuartzExecutionResult.class);
        jdbcAggregateTemplate.deleteAll(ApplicationDependencies.class);
        capturingIamWebInterceptor.reset();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registrationTokens")
    void shouldRegisterServiceInstance(String format, String starterVersion, String token) {
        // given.
        String request = JSON_REQUEST.replace("1.4.0-SNAPSHOT", starterVersion);

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withoutToken()
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> headers.setBearerAuth(token))
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isNotNull().isEqualTo(HttpStatus.NO_CONTENT);

        // and then.
        Optional<Instance> registeredInstance = instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID));
        assertThat(registeredInstance).get().satisfies(instance -> {
            assertThat(instance.id().instanceId()).isEqualTo(TEST_INSTANCE_ID);
            assertThat(instance.applicationId())
                    .isEqualTo(ApplicationId.of("org.springframework.samples", "petclinic"));
            assertThat(instance.name()).isEqualTo("petclinic");
            assertThat(instance.serviceVersion()).isEqualTo("3.5.0-SNAPSHOT");
            assertThat(instance.starterVersion()).isEqualTo(starterVersion);
            assertThat(instance.javaVersion()).isEqualTo(new JavaVersion(25, 0, 0, 0));
            assertThat(instance.springBootVersion()).isEqualTo("3.5.0");
            assertThat(instance.springFrameworkVersion()).isEqualTo("6.1.2");
            assertThat(instance.kotlinVersion()).isNull();
            assertThat(instance.jdkVendor()).isEqualTo("BellSoft");
            assertThat(instance.commitShaShort()).isEqualTo("a8b0929");
            assertThat(instance.deployedAt()).isEqualTo(Instant.parse("2025-02-03T13:29:29Z"));
            assertThat(instance.latestHeartBeat()).isNotNull();
            assertThat(instance.status()).isEqualTo(Instance.InstanceStatus.UP);
            assertThat(instance.memoryUsage().heap()).isEqualTo(12000.0);
            assertThat(instance.actuatorUrl()).isEqualTo("http://localhost:8080/actuator");
            // the request does not carry the detected features, as the starters older than 1.3 do
            assertThat(instance.detectedFeatures()).isNull();
        });

        var snapshotId = new SnapshotId("org.springframework.samples", "petclinic", LocalDate.now(ZoneOffset.UTC));
        var snapshot = jdbcAggregateTemplate.findById(snapshotId, HistoricalApplicationSnapshot.class);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.insights().hotSpot().projectLeyden().appCdsEnabled())
                .isTrue();
        assertThat(snapshot.insights().hotSpot().projectLeyden().aotCacheEnabled())
                .isFalse();
        assertThat(snapshot.insights().hotSpot().gc().gcLoggingEnabled()).isFalse();
        assertThat(snapshot.insights().hotSpot().gc().gcInUse()).isEqualTo(GarbageCollector.G1);
        assertThat(snapshot.insights().hotSpot().projectLilliput().compactObjectHeadersEnabled())
                .isFalse();
        assertThat(snapshot.insights().springFramework().osivEnabled()).isTrue();
        assertThat(snapshot.insights().persistenceInsights().getTransactions())
                .hasSize(1)
                .first()
                .satisfies(profile -> {
                    assertThat(profile.getTransactionOrigin()).isEqualTo(TransactionOrigin.APPLICATION_DECLARATIVE);
                    assertThat(profile.getTransactionalKey().getClassName()).isEqualTo("com.example.OwnerService");
                    assertThat(profile.getTransactionalKey().getMethodName()).isEqualTo("saveOwner");
                    assertThat(profile.getTransactionOverallStats().getMinMs()).isEqualTo(1);
                    assertThat(profile.getTransactionOverallStats().getMaxMs()).isEqualTo(10);
                    assertThat(profile.getTransactionOverallStats().getAverageMs())
                            .isEqualTo(5);
                    assertThat(profile.getInMemoryPagination()).containsEntry("com.example.Pet", 2);
                });

        // and then.
        assertThat(jdbcAggregateTemplate.findAll(ScheduledTaskExecutionResult.class))
                .singleElement()
                .satisfies(execution -> {
                    assertThat(execution.groupId()).isEqualTo("org.springframework.samples");
                    assertThat(execution.artifactId()).isEqualTo("petclinic");
                    assertThat(execution.instanceId()).isEqualTo(TEST_INSTANCE_ID);
                    assertThat(execution.taskId()).isEqualTo("com.example.OwnerJob#run()");
                    assertThat(execution.startedAt()).isEqualTo(Instant.parse("2026-09-27T10:00:00.123Z"));
                    assertThat(execution.durationMillis()).isEqualTo(1500L);
                    assertThat(execution.success()).isFalse();
                    assertThat(execution.launchType()).isEqualTo(ScheduledTaskLaunchType.SCHEDULED);
                    assertThat(execution.errorType()).isEqualTo("NullPointerException");
                    assertThat(execution.errorMessage()).isEqualTo("boom");
                });

        // and then.
        assertThat(jdbcAggregateTemplate.findAll(QuartzExecutionResult.class))
                .singleElement()
                .satisfies(execution -> {
                    assertThat(execution.groupId()).isEqualTo("org.springframework.samples");
                    assertThat(execution.artifactId()).isEqualTo("petclinic");
                    assertThat(execution.instanceId()).isEqualTo(TEST_INSTANCE_ID);
                    assertThat(execution.schedulerName()).isEqualTo("quartzScheduler");
                    assertThat(execution.jobName()).isEqualTo("sample");
                    assertThat(execution.jobGroup()).isEqualTo("jobs");
                    assertThat(execution.startedAt()).isEqualTo(Instant.parse("2026-09-27T10:00:00.123Z"));
                    assertThat(execution.success()).isFalse();
                    assertThat(execution.errorType()).isEqualTo("IllegalStateException");
                    assertThat(execution.errorMessage()).isEqualTo("quartz boom");
                    assertThat(execution.type()).isEqualTo(QuartzJobExecutionType.MANUAL);
                });

        assertThat(capturingIamWebInterceptor.accessDeniedEndpoint()).isNull();
        assertThat(capturingIamWebInterceptor.authenticationFailureEndpoint()).isNull();
        assertThat(capturingIamWebInterceptor.successfulEndpoint()).isNull();
    }

    @Test
    void shouldRegisterServiceInstanceWithEmptyGroupId() {
        // given. a Gradle service that does not declare a 'group' self-registers with an empty groupId.
        String requestWithEmptyGroupId =
                JSON_REQUEST.replace("\"groupId\" : \"org.springframework.samples\"", "\"groupId\" : \"\"");

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithEmptyGroupId)
                .exchange()
                .returnResult(Void.class);

        // then. the instance is accepted and identified by its artifactId alone.
        assertThat(response.getStatus()).isNotNull().isEqualTo(HttpStatus.NO_CONTENT);

        Optional<Instance> registeredInstance = instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID));
        assertThat(registeredInstance)
                .get()
                .extracting(Instance::applicationId)
                .isEqualTo(ApplicationId.of("", "petclinic"));

        // and then. the historical snapshot is persisted under the empty-group application id.
        var snapshot = jdbcAggregateTemplate.findById(
                new SnapshotId("", "petclinic", LocalDate.now(ZoneOffset.UTC)), HistoricalApplicationSnapshot.class);
        assertThat(snapshot).isNotNull();
    }

    @Test
    void shouldRejectRegistrationWhenStarterVersionIsOutsideTheCompatibilityWindow() {
        // given.
        String requestWithIncompatibleStarter =
                JSON_REQUEST.replace("\"version\" : \"1.4.0-SNAPSHOT\"", "\"version\" : \"1.99.0\"");

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithIncompatibleStarter)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CONFLICT);

        // and then.
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID))).isEmpty();
    }

    @Test
    void shouldStoreTheFeaturesDetectedByTheInstance() {
        // given.
        String requestWithDetectedFeatures = JSON_REQUEST.replace(
                "\"insights\" : {",
                "\"detectedFeatures\" : [ \"caches\", \"entities-map\", \"quartz\" ],\n\"insights\" : {");

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithDetectedFeatures)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID)))
                .get()
                .extracting(Instance::detectedFeatures)
                .isEqualTo(new DetectedFeatures(
                        EnumSet.of(InstanceFeature.CACHES, InstanceFeature.ENTITIES_MAP, InstanceFeature.QUARTZ)));
    }

    @Test
    void shouldStoreTheDependencySbomReportedOnRegistration() {
        // given.
        String sbom = CycloneDxDocuments.of(
                "org.springframework.samples:petclinic:3.5.0-SNAPSHOT", "org.slf4j:slf4j-api:2.0.9");

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithSbom(sbom))
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(jdbcAggregateTemplate.findAll(ApplicationDependencies.class))
                .singleElement()
                .extracting(ApplicationDependencies::sbom)
                .isEqualTo(sbom);
        assertThat(jdbcAggregateTemplate.findAll(InstanceSbom.class))
                .singleElement()
                .extracting(InstanceSbom::sbom)
                .isEqualTo(sbom);
    }

    @Test
    void shouldSkipSbomAndStillRegisterWhenSbomIsMalformed() {
        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithSbom("{ \"bomFormat\": \"CycloneDX\""))
                .exchange()
                .returnResult(Void.class);

        // then. the SBOM is optional, so a broken one never costs the instance its registration.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID))).isPresent();
        assertThat(jdbcAggregateTemplate.findAll(ApplicationDependencies.class)).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("registrationTokens")
    void shouldRefreshExistingInstanceOnRegistration(String format, String starterVersion, String token) {
        // given. Older starters use repeated registration as their heartbeat.
        String request = JSON_REQUEST.replace("1.4.0-SNAPSHOT", starterVersion);

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withoutToken()
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> headers.setBearerAuth(token))
                .body(request)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID))).get().satisfies(instance -> {
            assertThat(instance.starterVersion()).isEqualTo(starterVersion);
            assertThat(instance.memoryUsage().heap()).isEqualTo(12000.0);
            assertThat(instance.latestHeartBeat()).isNotNull();
        });
    }

    private static Stream<Arguments> registrationTokens(
            @Autowired JwtProperties properties, @Autowired TechUserJwtSerializer serializer) {
        Instant now = Instant.now();
        // Match the subject and role claims emitted by starters before 1.3.
        String legacyToken = JwtSigningStrategyFactory.createSigningStrategy(properties.algorithm())
                .signToken(
                        Jwts.builder()
                                .subject("AXELIX.STARTER")
                                .issuedAt(Date.from(now))
                                .expiration(Date.from(now.plusSeconds(300)))
                                .claim("uid", "AXELIX.STARTER")
                                .claim(
                                        "roles",
                                        List.of(Map.of(
                                                "name", "MANAGED_SERVICE",
                                                "authorities", List.of("INTERNAL.HEARTBEAT"),
                                                "components", List.of()))),
                        properties.signingKey())
                .compact();
        return Stream.of(
                Arguments.of("1.1 legacy token", "1.1.0", legacyToken),
                Arguments.of("1.2 legacy token", "1.2.0", legacyToken),
                Arguments.of(
                        "1.3 technical-user token", "1.3.0-SNAPSHOT", serializer.serialize(TechUser.MANAGED_SERVICE)));
    }

    @Test
    void shouldRefreshInstanceOnHeartbeatV2() {
        // given.
        restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON_REQUEST)
                .exchange()
                .returnResult(Void.class);

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/heartbeat/v2")
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON_HEARTBEAT_V2)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);

        // and then.
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID))).get().satisfies(instance -> {
            assertThat(instance.status()).isEqualTo(Instance.InstanceStatus.DOWN);
            assertThat(instance.memoryUsage().heap()).isEqualTo(34000.0);
            assertThat(instance.latestHeartBeat()).isNotNull();
            assertThat(instance.name()).isEqualTo("petclinic");
        });

        // and then.
        var snapshotId = new SnapshotId("org.springframework.samples", "petclinic", LocalDate.now(ZoneOffset.UTC));
        var snapshot = jdbcAggregateTemplate.findById(snapshotId, HistoricalApplicationSnapshot.class);

        assertThat(snapshot.insights().hotSpot().projectLeyden().appCdsEnabled())
                .isTrue();
        assertThat(snapshot.insights().persistenceInsights().getTransactions())
                .singleElement()
                .satisfies(profile -> {
                    assertThat(profile.getTransactionalKey().getClassName()).isEqualTo("com.example.VetService");
                    assertThat(profile.getTransactionalKey().getMethodName()).isEqualTo("findVets");
                    assertThat(profile.getTransactionOverallStats().getMinMs()).isEqualTo(2);
                    assertThat(profile.getTransactionOverallStats().getMaxMs()).isEqualTo(40);
                    assertThat(profile.getTransactionOverallStats().getAverageMs())
                            .isEqualTo(12);
                });

        // and then: the execution reported on the registration again is stored once
        assertThat(jdbcAggregateTemplate.findAll(ScheduledTaskExecutionResult.class))
                .extracting(ScheduledTaskExecutionResult::startedAt, ScheduledTaskExecutionResult::launchType)
                .containsExactlyInAnyOrder(
                        tuple(Instant.parse("2026-09-27T10:00:00.123Z"), ScheduledTaskLaunchType.SCHEDULED),
                        tuple(Instant.parse("2026-09-27T10:01:00.456Z"), ScheduledTaskLaunchType.MANUAL));

        assertThat(jdbcAggregateTemplate.findAll(QuartzExecutionResult.class))
                .extracting(QuartzExecutionResult::startedAt, QuartzExecutionResult::type)
                .containsExactlyInAnyOrder(
                        tuple(Instant.parse("2026-09-27T10:00:00.123Z"), QuartzJobExecutionType.MANUAL),
                        tuple(Instant.parse("2026-09-27T10:02:00.789Z"), QuartzJobExecutionType.MANUAL));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("heartbeatsWithMissingRequiredFields")
    void shouldReturnBadRequestOnHeartbeatWithMissingRequiredField(String missingField, String heartbeat) {
        // given.
        restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON_REQUEST)
                .exchange()
                .returnResult(Void.class);
        Instant registeredHeartBeat = instanceRegistry
                .get(InstanceId.of(TEST_INSTANCE_ID))
                .orElseThrow()
                .latestHeartBeat();

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/heartbeat/v2")
                .contentType(MediaType.APPLICATION_JSON)
                .body(heartbeat)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);

        // and then.
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID))).get().satisfies(instance -> {
            assertThat(instance.status()).isEqualTo(Instance.InstanceStatus.UP);
            assertThat(instance.latestHeartBeat()).isEqualTo(registeredHeartBeat);
        });
    }

    static Stream<Arguments> heartbeatsWithMissingRequiredFields() {
        return Stream.of(
                Arguments.of(
                        "instanceId",
                        JSON_HEARTBEAT_V2.replace("\"instanceId\" : \"%s\",".formatted(TEST_INSTANCE_ID), "")),
                Arguments.of("healthStatus", JSON_HEARTBEAT_V2.replace("\"healthStatus\" : \"DOWN\",", "")),
                Arguments.of("memoryDetails", JSON_HEARTBEAT_V2.replaceAll("\"memoryDetails\" : \\{[^}]*},", "")),
                Arguments.of("heap", JSON_HEARTBEAT_V2.replace("\"heap\" : 34000", "")),
                // absent transactions default to an empty list in the generated model, only an explicit null is
                // missing.
                Arguments.of(
                        "transactions",
                        JSON_HEARTBEAT_V2.replaceAll("\"transactions\" : \\[[\\s\\S]*]", "\"transactions\" : null")));
    }

    @Test
    void shouldRejectHeartbeatAndDeRegisterInstanceWhenStarterVersionIsNotSupported() {
        // given. e.g. registered before the Master was upgraded past the starter's compatibility window
        instanceRegistry.register(TestInstanceFactory.withStarterVersion(TEST_INSTANCE_ID, "9.0.0"));

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/heartbeat/v2")
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON_HEARTBEAT_V2)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CONFLICT);

        // and then.
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID))).isEmpty();
    }

    @Test
    void shouldReturnConflictOnHeartbeatOfUnknownInstance() {
        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/heartbeat/v2")
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON_HEARTBEAT_V2)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CONFLICT);

        // and then.
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID))).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    void shouldReturnUnauthorized(String scenario, RestTestClient restTestClient, String prefix) {
        // when.
        EntityExchangeResult<Void> response = restTestClient
                .post()
                .uri(URI.create("http://localhost:" + port + prefix + "internal/service/register"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON_REQUEST)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // and then.
        Optional<Instance> registeredInstance = instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID));
        assertThat(registeredInstance).isEmpty();
        assertThat(capturingIamWebInterceptor.accessDeniedEndpoint()).isNull();
        assertThat(capturingIamWebInterceptor.authenticationFailureEndpoint()).isNull();
        assertThat(capturingIamWebInterceptor.successfulEndpoint()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    void shouldReturnUnauthorizedOnHeartbeat(String scenario, RestTestClient restTestClient, String prefix) {
        // when.
        EntityExchangeResult<Void> response = restTestClient
                .post()
                .uri(URI.create("http://localhost:" + port + prefix + "internal/service/heartbeat/v2"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON_HEARTBEAT_V2)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static List<Arguments> invalidTokens(@Autowired RestTestClientBuilder builder) {
        RestTestClient withoutToken = builder.withoutToken();
        RestTestClient expiredToken = builder.withExpiredTokenInAuthHeader();
        RestTestClient malformedToken = builder.withMalformedTokenInAuthHeader();

        return List.of(
                Arguments.of("without token /api/", withoutToken, "/api/"),
                Arguments.of("without token /api;/", withoutToken, "/api;/"),
                Arguments.of("without token /api;param=value/", withoutToken, "/api;param=value/"),
                Arguments.of("without token /%61pi/", withoutToken, "/%61pi/"),
                Arguments.of("expired token /api/", expiredToken, "/api/"),
                Arguments.of("expired token /api;/", expiredToken, "/api;/"),
                Arguments.of("expired token /api;param=value/", expiredToken, "/api;param=value/"),
                Arguments.of("expired token /%61pi/", expiredToken, "/%61pi/"),
                Arguments.of("malformed token /api/", malformedToken, "/api/"),
                Arguments.of("malformed token /api;/", malformedToken, "/api;/"),
                Arguments.of("malformed token /api;param=value/", malformedToken, "/api;param=value/"),
                Arguments.of("malformed token /%61pi/", malformedToken, "/%61pi/"));
    }

    /**
     * @param sbom the SBOM, embedded into the basic registration metadata as a JSON string
     */
    private static String requestWithSbom(String sbom) {
        String escaped = sbom.replace("\"", "\\\"").replace("\n", "\\n");
        return JSON_REQUEST.replace(
                "\"serviceVersion\" :", "\"sbom\" : \"%s\",\n     \"serviceVersion\" :".formatted(escaped));
    }

    @Test
    void shouldStoreThatTheInstanceDetectedNoFeatures() {
        // given. unlike the starters before 1.3, which do not report the field at all.
        String requestWithNoFeatures = JSON_REQUEST
                .replace("\"version\" : \"1.4.0-SNAPSHOT\"", "\"version\" : \"1.3.0\"")
                .replace("\"insights\" : {", "\"detectedFeatures\" : [ ],\n\"insights\" : {");

        // when.
        EntityExchangeResult<Void> response = restTemplate
                .withTechUserTokenInAuthorizationHeader(TechUser.MANAGED_SERVICE)
                .post()
                .uri("/api/internal/service/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestWithNoFeatures)
                .exchange()
                .returnResult(Void.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(instanceRegistry.get(InstanceId.of(TEST_INSTANCE_ID)))
                .get()
                .extracting(Instance::detectedFeatures)
                .isEqualTo(new DetectedFeatures(EnumSet.noneOf(InstanceFeature.class)));
    }
}
