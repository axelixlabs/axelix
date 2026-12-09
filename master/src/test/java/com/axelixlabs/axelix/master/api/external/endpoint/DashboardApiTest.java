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
package com.axelixlabs.axelix.master.api.external.endpoint;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.CountedLazyLoadingTarget;
import com.axelixlabs.axelix.common.contract.metadata.ExecutionStats;
import com.axelixlabs.axelix.common.contract.metadata.GarbageCollector;
import com.axelixlabs.axelix.common.contract.metadata.LazyLoadingTarget;
import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.common.contract.metadata.TransactionAggregatedProfile;
import com.axelixlabs.axelix.common.contract.metadata.TransactionOrigin;
import com.axelixlabs.axelix.common.contract.metadata.TransactionalKey;
import com.axelixlabs.axelix.master.domain.ApplicationDependencies;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.Insights;
import com.axelixlabs.axelix.master.domain.JavaVersion;
import com.axelixlabs.axelix.master.domain.JdkVendor;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.PlatformName;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.dashboard.DashboardRefreshScheduler;
import com.axelixlabs.axelix.master.service.ecosystem.DependencyAnalysisService;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.CycloneDxDocuments;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;
import com.axelixlabs.axelix.master.utils.TestMetadataFactory;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static net.javacrumbs.jsonunit.core.Option.IGNORING_ARRAY_ORDER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link DashboardApi}.
 *
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
public class DashboardApiTest extends AbstractProtectedEndpointTest {

    private static final String LIBRARY_APPLICATIONS =
            "/api/external/dashboard/dependencies/libraries/applications?groupId=org.example&artifactId=lib";

    private static final String instance1Id = UUID.randomUUID().toString();
    private static final String instance2Id = UUID.randomUUID().toString();
    private static final String instance3Id = UUID.randomUUID().toString();

    @Autowired
    private RestTestClientBuilder restClient;

    @Autowired
    private InstanceRegistry registry;

    @Autowired
    private DatabaseHistoricalApplicationSnapshotService historicalApplicationSnapshotService;

    @Autowired
    private JdbcAggregateTemplate jdbcAggregateTemplate;

    @Autowired
    private DependencyAnalysisService dependencyAnalysisService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private DashboardRefreshScheduler scheduler;

    @BeforeEach
    void prepare() {
        for (String name : cacheManager.getCacheNames()) {
            var cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }

        // clear instanceRegistry before test
        deRegisterAll();

        // Register instances with different versions and statuses
        registry.register(TestInstanceFactory.create(
                instance1Id,
                "http://example.com/1",
                "test-name",
                Instance.InstanceStatus.UP,
                "25",
                "3.5.2",
                "6.0.2",
                "BellSoft",
                null));

        registry.register(TestInstanceFactory.create(
                instance2Id,
                "http://example.com/2",
                "test-name",
                Instance.InstanceStatus.UP,
                "25",
                "3.5.1",
                "6.0.1",
                "BellSoft",
                "1.9.0"));

        registry.register(TestInstanceFactory.create(
                instance3Id,
                "http://example.com/3",
                "test-name",
                Instance.InstanceStatus.DOWN,
                "17",
                "2.7.0",
                "5.3.0",
                "BellSoft",
                null));
    }

    @AfterEach
    void cleanup() {
        deRegisterAll();
    }

    @Test
    void shouldReturnPersistenceDashboardAggregatedAcrossServices() {
        // given one service with an N + 1 problem (plus a single lazy load that does not qualify) and another
        // with in-memory pagination.
        historicalApplicationSnapshotService.reloadCurrentStateBulk(List.of(
                persistenceMetadata(
                        "com.example", "service-a", List.of(nPlusOne("pets", 4), nPlusOne("category", 1)), Map.of()),
                persistenceMetadata("com.example", "service-b", List.of(), Map.of("owner", 3))));

        // when.
        scheduler.refresh();
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/persistence")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody())
                .when(IGNORING_ARRAY_ORDER)
                .node("nPlusOne")
                .isEqualTo("[{\"appName\":\"service-a\",\"size\":1}]");
        assertThatJson(response.getResponseBody())
                .when(IGNORING_ARRAY_ORDER)
                .node("inMemoryPagination")
                .isEqualTo("[{\"appName\":\"service-b\",\"size\":1}]");
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_PERSISTENCE, viewer.getActor());
    }

    @Test
    void shouldReturnSpringPortfolioDashboard() {
        // given a couple of applications with a persisted historical snapshot. The portfolio is aggregated from
        // the latest snapshot per service, not from the live instances table.
        historicalApplicationSnapshotService.reloadCurrentStateBulk(List.of(
                metadata("com.example", "service-a", GarbageCollector.G1),
                metadata("com.example", "service-b", GarbageCollector.ZGC)));

        // when.
        scheduler.refresh();
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/spring-portfolio")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).node("applicationsTotal").isEqualTo(2);
        assertThatJson(response.getResponseBody())
                .node("springBoot.platform")
                .isEqualTo(PlatformName.SPRING_BOOT.name());
        assertThatJson(response.getResponseBody())
                .node("springFramework.platform")
                .isEqualTo(PlatformName.SPRING_FRAMEWORK.name());
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_SPRING_PORTFOLIO, viewer.getActor());
    }

    @Test
    void shouldReturnSpringPortfolioApplications() {
        // given.
        historicalApplicationSnapshotService.reloadCurrentStateBulk(List.of(
                metadata("com.example", "service-b", GarbageCollector.G1),
                metadata("com.example", "service-a", GarbageCollector.G1)));
        IdentityAwareRestTestClient viewer = restClient.asViewer();

        // when.
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/spring-portfolio/applications")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).isEqualTo("""
                [
                  {
                    "name": "com.example:service-a",
                    "springBootLine": "3.5.x",
                    "springFrameworkLine": "6.1.x",
                    "ossSupported": false
                  },
                  {
                    "name": "com.example:service-b",
                    "springBootLine": "3.5.x",
                    "springFrameworkLine": "6.1.x",
                    "ossSupported": false
                  }
                ]
                """);
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_SPRING_PORTFOLIO_APPLICATIONS, viewer.getActor());
    }

    @Test
    void shouldReturnLanguagesProfileAggregatedAcrossApplications() {
        // given two distinct applications, one Java-only and one that also contains Kotlin, aggregated from the
        // latest snapshot per service.
        deRegisterAll();
        jdbcAggregateTemplate.insertAll(List.of(
                languagesSnapshot("com.example", "a", "25", JdkVendor.BELLSOFT_LIBERICA, null),
                languagesSnapshot("com.example", "b", "21", JdkVendor.ADOPTIUM, "2.1.0")));

        // when.
        scheduler.refresh();
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response =
                viewer.get().uri("/api/external/dashboard/languages").exchange().returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).node("applicationsOnLts").isEqualTo(2);
        assertThatJson(response.getResponseBody()).node("applicationsOnNonLts").isEqualTo(0);
        assertThatJson(response.getResponseBody())
                .node("languageMix.kotlinApplications")
                .isEqualTo(1);
        assertThatJson(response.getResponseBody())
                .node("kotlinReleases")
                .isArray()
                .hasSize(1);
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_LANGUAGES, viewer.getActor());
    }

    @Test
    void shouldReturnJdkSupportLinesForTheReleasesInUse() {
        // given.
        deRegisterAll();
        jdbcAggregateTemplate.insertAll(List.of(
                languagesSnapshot("org.example", "worker", "24", JdkVendor.ADOPTIUM, null),
                languagesSnapshot("org.example", "api", "24.0.1", JdkVendor.ADOPTIUM, null),
                languagesSnapshot("org.example", "batch", "17", JdkVendor.TENCENT_KONA, null)));
        scheduler.refresh();

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/dashboard/languages")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).node("jdkVendors").isEqualTo("""
                [
                  {
                    "vendor": "Eclipse Temurin",
                    "applicationCount": 2,
                    "applicationPercentage": 67,
                    "lines": [
                      {
                        "release": 24,
                        "releasedAt": "2025-03-20",
                        "ossSupportEndsAt": "2025-09-22",
                        "ossSupported": false,
                        "applicationCount": 2
                      }
                    ]
                  },
                  {
                    "vendor": "Tencent Kona",
                    "applicationCount": 1,
                    "applicationPercentage": 33,
                    "lines": [
                      {
                        "release": 17,
                        "releasedAt": "2021-11-04",
                        "ossSupportEndsAt": null,
                        "ossSupported": null,
                        "applicationCount": 1
                      }
                    ]
                  }
                ]
                """);
    }

    @Test
    void shouldReturnAllLanguageApplicationsOrderedByCoordinates() {
        // given.
        deRegisterAll();
        jdbcAggregateTemplate.insertAll(List.of(
                languagesSnapshot("org.b", "worker", "17.0.12", JdkVendor.UNKNOWN, null),
                languagesSnapshot("org.a", "worker", "21", JdkVendor.UNKNOWN, null)));
        IdentityAwareRestTestClient viewer = restClient.asViewer();

        // when.
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/languages/applications")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).isEqualTo("""
                [
                  {
                    "groupId": "org.a",
                    "artifactId": "worker",
                    "javaRelease": 21,
                    "javaVersion": "21",
                    "jdkVendor": "Unknown",
                    "ossSupported": null
                  },
                  {
                    "groupId": "org.b",
                    "artifactId": "worker",
                    "javaRelease": 17,
                    "javaVersion": "17.0.12",
                    "jdkVendor": "Unknown",
                    "ossSupported": null
                  }
                ]
                """);
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_LANGUAGES_APPLICATIONS, viewer.getActor());
    }

    @Test
    void shouldReturnDependenciesDashboardAggregatedAcrossApplications() {
        // given.
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-a"),
                CycloneDxDocuments.of(
                        "com.example:service-a:1.0.0",
                        "org.springframework.cloud:spring-cloud-starter-sleuth:3.1.11",
                        "org.hdrhistogram:HdrHistogram:2.2.2",
                        "org.springframework:spring-core:6.1.5"));
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-b"),
                CycloneDxDocuments.of(
                        "com.example:service-b:1.0.0",
                        "org.hdrhistogram:HdrHistogram:2.2.2",
                        "io.prometheus:simpleclient:0.16.0",
                        "io.prometheus:simpleclient_common:0.16.0"));
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-c"),
                CycloneDxDocuments.of(
                        "com.example:service-c:1.0.0",
                        "ch.qos.logback:logback-classic:1.5.18",
                        "org.springframework:spring-core:6.1.5"));

        // when.
        scheduler.refresh();
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/dependencies")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThatJson(response.getResponseBody()).node("totalApplications").isEqualTo(3);
        // and then. the application with only an ACTIVE project is the one not at risk.
        assertThatJson(response.getResponseBody())
                .node("applicationsWithRiskyDependencies")
                .isEqualTo(2);
        assertThatJson(response.getResponseBody()).node("applicationsByStatus").isEqualTo("""
                {
                  "SUNSET": 1,
                  "DORMANT": 2,
                  "MAINTENANCE": 1,
                  "ACTIVE": 1
                }
                """);
        // and then. spring-core is not curated: it counts as a library, but has no status.
        assertThatJson(response.getResponseBody()).node("totalLibraries").isEqualTo(6);
        assertThatJson(response.getResponseBody()).node("librariesByStatus").isEqualTo("""
                {
                  "SUNSET": 1,
                  "DORMANT": 1,
                  "MAINTENANCE": 2,
                  "ACTIVE": 1
                }
                """);
        assertThatJson(response.getResponseBody())
                .node("riskyLibrariesByEcosystem")
                .isEqualTo("""
                {
                  "OBSERVABILITY": {
                    "SUNSET": 1,
                    "DORMANT": 1,
                    "MAINTENANCE": 2
                  }
                }
                """);
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_DEPENDENCIES, viewer.getActor());
    }

    @Test
    void shouldReturnEmptyDependenciesDashboardWhenNothingRecorded() {
        // when.
        scheduler.refresh();
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/dashboard/dependencies")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).node("totalApplications").isEqualTo(0);
        assertThatJson(response.getResponseBody())
                .node("applicationsWithRiskyDependencies")
                .isEqualTo(0);
        assertThatJson(response.getResponseBody()).node("applicationsByStatus").isEqualTo("{}");
        assertThatJson(response.getResponseBody()).node("totalLibraries").isEqualTo(0);
        assertThatJson(response.getResponseBody()).node("librariesByStatus").isEqualTo("{}");
        assertThatJson(response.getResponseBody())
                .node("riskyLibrariesByEcosystem")
                .isEqualTo("{}");
        assertThatJson(response.getResponseBody()).node("computedAt").isPresent();
        assertThatJson(response.getResponseBody()).node("hasData").isAbsent();
    }

    @Test
    void shouldSkipUnparsableSbomInDependenciesDashboard() {
        // given.
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-a"),
                CycloneDxDocuments.of("com.example:service-a:1.0.0", "ch.qos.logback:logback-classic:1.5.18"));
        // the store() rejects a malformed SBOM, so the row is inserted directly
        jdbcAggregateTemplate.insert(new ApplicationDependencies(
                UUID.randomUUID().toString(),
                ApplicationId.of("com.example", "service-b"),
                "not a CycloneDX SBOM",
                Instant.now()));

        // when.
        scheduler.refresh();
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/dashboard/dependencies")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).node("totalApplications").isEqualTo(1);
        assertThatJson(response.getResponseBody()).node("totalLibraries").isEqualTo(1);
    }

    @Test
    void shouldReturnUsedLibrariesWithTheirVersionDistribution() {
        // given.
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-a"),
                CycloneDxDocuments.of(
                        "com.example:service-a:1.0.0",
                        "org.hdrhistogram:HdrHistogram:2.2.2",
                        "com.example.platform:platform-commons:1.9.2"));
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-b"),
                CycloneDxDocuments.of(
                        "com.example:service-b:1.0.0",
                        "org.hdrhistogram:HdrHistogram:2.1.12",
                        "com.example.platform:platform-commons:1.10.0"));
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-c"),
                CycloneDxDocuments.of("com.example:service-c:1.0.0", "com.example.platform:platform-commons:1.10.0"));

        // when.
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri("/api/external/dashboard/dependencies/libraries")
                .exchange()
                .returnResult(String.class);

        // then. the risky library comes first, even though the internal one is more widely used.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).withTolerance(0.01).isEqualTo("""
                {
                  "libraries": [
                    {
                      "library": {
                        "groupId": "org.hdrhistogram",
                        "artifactId": "HdrHistogram"
                      },
                      "applicationCount": 2,
                      "share": 66.67,
                      "versions": [
                        {
                          "version": "2.2.2",
                          "applicationCount": 1
                        },
                        {
                          "version": "2.1.12",
                          "applicationCount": 1
                        }
                      ],
                      "status": "DORMANT",
                      "ecosystem": "OBSERVABILITY",
                      "summary": "${json-unit.any-string}",
                      "succession": "${json-unit.ignore}",
                      "reference": "${json-unit.ignore}"
                    },
                    {
                      "library": {
                        "groupId": "com.example.platform",
                        "artifactId": "platform-commons"
                      },
                      "applicationCount": 3,
                      "share": 100.0,
                      "versions": [
                        {
                          "version": "1.10.0",
                          "applicationCount": 2
                        },
                        {
                          "version": "1.9.2",
                          "applicationCount": 1
                        }
                      ],
                      "status": null,
                      "ecosystem": null,
                      "summary": null,
                      "succession": null,
                      "reference": null
                    }
                  ],
                  "matchingLibraries": 2,
                  "page": 0,
                  "size": 10
                }
                """);
        assertSuccessfulCallback(MasterWebEndpoints.DASHBOARD_READ_DEPENDENCIES_LIBRARIES, viewer.getActor());
    }

    @Test
    void shouldFilterAndPageUsedLibraries() {
        // given.
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service-a"),
                CycloneDxDocuments.of(
                        "com.example:service-a:1.0.0",
                        "org.springframework.cloud:spring-cloud-starter-sleuth:3.1.11",
                        "org.hdrhistogram:HdrHistogram:2.2.2",
                        "io.prometheus:simpleclient:0.16.0",
                        "io.prometheus:simpleclient_common:0.16.0",
                        "ch.qos.logback:logback-classic:1.5.18"));

        // when.
        EntityExchangeResult<String> byStatusAndEcosystem = restClient
                .asViewer()
                .get()
                .uri("/api/external/dashboard/dependencies/libraries"
                        + "?status=MAINTENANCE&status=SUNSET&ecosystem=OBSERVABILITY&page=1&size=2")
                .exchange()
                .returnResult(String.class);
        EntityExchangeResult<String> bySearch = restClient
                .asViewer()
                .get()
                .uri("/api/external/dashboard/dependencies/libraries?search=LOGBACK")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThatJson(byStatusAndEcosystem.getResponseBody())
                .node("matchingLibraries")
                .isEqualTo(3);
        assertThatJson(byStatusAndEcosystem.getResponseBody())
                .inPath("libraries[*].library.artifactId")
                .isEqualTo("[\"spring-cloud-starter-sleuth\"]");
        assertThatJson(byStatusAndEcosystem.getResponseBody()).node("page").isEqualTo(1);
        assertThatJson(byStatusAndEcosystem.getResponseBody()).node("size").isEqualTo(2);

        // and then.
        assertThatJson(bySearch.getResponseBody())
                .inPath("libraries[*].library.artifactId")
                .isEqualTo("[\"logback-classic\"]");
    }

    @Test
    void shouldRejectAnInvalidPageOfUsedLibraries() {
        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri("/api/external/dashboard/dependencies/libraries?size=0")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldPageDistinctApplicationsWithTheirMatchingVersions() {
        // given.
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "billing-worker"),
                CycloneDxDocuments.of(
                        "com.example:billing-worker:1",
                        "org.example:lib:1.9",
                        "org.example:lib:1.10",
                        "org.example:lib:1.11",
                        "other:lib:1.9.5"));
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "billing-api"),
                CycloneDxDocuments.of("com.example:billing-api:1", "org.example:lib:1.10"));
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "catalog"),
                CycloneDxDocuments.of("com.example:catalog:1", "org.example:lib:1.10"));

        // when.
        IdentityAwareRestTestClient viewer = restClient.asViewer();
        EntityExchangeResult<String> response = viewer.get()
                .uri(LIBRARY_APPLICATIONS + "&search=EXAMPLE:BILL&fromVersion=1.9&toVersion=1.10&page=1&size=1")
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThatJson(response.getResponseBody()).isEqualTo("""
                {
                  "applications": [
                    {
                      "applicationId": {
                        "groupId": "com.example",
                        "artifactId": "billing-worker"
                      },
                      "resolvedVersions": ["1.10", "1.9"]
                    }
                  ],
                  "matchingApplications": 2,
                  "page": 1,
                  "size": 1
                }
                """);
        assertSuccessfulCallback(
                MasterWebEndpoints.DASHBOARD_READ_DEPENDENCIES_LIBRARY_APPLICATIONS, viewer.getActor());
    }

    static Stream<Arguments> versionFilters() {
        return Stream.of(
                Arguments.of("&fromVersion=1.0&toVersion=1.0", List.of("1.0", "1.0.0")),
                Arguments.of("&toVersion=1.0", List.of("1.0", "1.0.0")),
                Arguments.of("&fromVersion=1.1", List.of("1.2")),
                Arguments.of("", List.of("1.2", "1.0", "1.0.0")));
    }

    @ParameterizedTest
    @MethodSource("versionFilters")
    void shouldApplyVersionFilter(String filters, List<String> expectedVersions) {
        // given.
        dependencyAnalysisService.store(
                registeredInstanceOf("com.example", "service"),
                CycloneDxDocuments.of(
                        "com.example:service:1",
                        "org.example:lib:1.0",
                        "org.example:lib:1.0.0",
                        "org.example:lib:1.2"));

        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri(LIBRARY_APPLICATIONS + filters)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThatJson(response.getResponseBody())
                .node("applications[0].resolvedVersions")
                .isEqualTo(expectedVersions);
        assertThatJson(response.getResponseBody()).node("matchingApplications").isEqualTo(1);
        assertThatJson(response.getResponseBody()).node("size").isEqualTo(10);
    }

    @ParameterizedTest
    @ValueSource(strings = {"&fromVersion=1.10&toVersion=1.9", "&page=-1", "&size=0", "&size=101"})
    void shouldRejectInvalidApplicationFilters(String filters) {
        // when.
        EntityExchangeResult<String> response = restClient
                .asViewer()
                .get()
                .uri(LIBRARY_APPLICATIONS + filters)
                .exchange()
                .returnResult(String.class);

        // then.
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Override
    protected Set<TestableMasterWebEndpoint> endpointsUnderTest() {
        return Set.of(
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_PERSISTENCE, "/api/external/dashboard/persistence"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_DEPENDENCIES_LIBRARY_APPLICATIONS, LIBRARY_APPLICATIONS));
    }

    private void deRegisterAll() {
        jdbcAggregateTemplate.deleteAll(Instance.class);
        jdbcAggregateTemplate.deleteAll(HistoricalApplicationSnapshot.class);
        jdbcAggregateTemplate.deleteAll(ApplicationDependencies.class);
    }

    private static BasicRegistrationMetadata metadata(
            String groupId, String artifactId, GarbageCollector garbageCollector) {
        return TestMetadataFactory.withFeatures(
                groupId, artifactId, false, false, false, false, false, garbageCollector);
    }

    private static BasicRegistrationMetadata persistenceMetadata(
            String groupId,
            String artifactId,
            List<CountedLazyLoadingTarget> lazyLoadingTargets,
            Map<String, Integer> inMemoryPagination) {
        TransactionAggregatedProfile profile = new TransactionAggregatedProfile()
                .transactionOrigin(TransactionOrigin.APPLICATION_DECLARATIVE)
                .transactionalKey(new TransactionalKey()
                        .className("com.example.OwnerService")
                        .methodName("loadOwners"))
                .transactionOverallStats(
                        new ExecutionStats().minMs(1L).maxMs(10L).averageMs(5L))
                .lazyLoadingTargets(lazyLoadingTargets)
                .inMemoryPagination(inMemoryPagination)
                .externalCalls(List.of())
                .propagation("REQUIRED")
                .isolation("DEFAULT")
                .readOnly(false);
        return TestMetadataFactory.withPersistenceInsights(
                groupId, artifactId, new PersistenceInsights().transactions(List.of(profile)));
    }

    private static CountedLazyLoadingTarget nPlusOne(String associationPropertyName, int count) {
        return new CountedLazyLoadingTarget()
                .target(new LazyLoadingTarget()
                        .ownerEntityClass(String.class.getName())
                        .associationPropertyName(associationPropertyName))
                .count(count);
    }

    private static HistoricalApplicationSnapshot languagesSnapshot(
            String groupId,
            String artifactId,
            String javaVersion,
            JdkVendor jdkVendor,
            @Nullable String kotlinVersion) {
        return new HistoricalApplicationSnapshot(
                new HistoricalApplicationSnapshot.SnapshotId(groupId, artifactId, LocalDate.now(ZoneOffset.UTC)),
                new Insights(
                        new Insights.HotSpot(
                                new Insights.HotSpot.ProjectLeyden(false, false),
                                new Insights.HotSpot.GarbageCollector(
                                        false, com.axelixlabs.axelix.common.domain.insights.GarbageCollector.G1),
                                new Insights.HotSpot.ProjectLilliput(false)),
                        new Insights.SpringFramework(false),
                        new PersistenceInsights().transactions(List.of())),
                new HistoricalApplicationSnapshot.Versions(
                        "1.0.0", "3.5.2", "6.2.1", JavaVersion.parse(javaVersion), jdkVendor, kotlinVersion));
    }

    private Instance registeredInstanceOf(String groupId, String artifactId) {
        Instance instance = TestInstanceFactory.create(UUID.randomUUID().toString(), groupId, artifactId);
        registry.register(instance);
        return instance;
    }
}
