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
package com.axelixlabs.axelix.master.api.external.endpoint.dashboard;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import com.axelixlabs.axelix.master.domain.ApplicationDependencies;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.service.auth.MasterWebEndpoints;
import com.axelixlabs.axelix.master.service.ecosystem.DependencyAnalysisService;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.utils.CycloneDxDocuments;
import com.axelixlabs.axelix.master.utils.IdentityAwareRestTestClient;
import com.axelixlabs.axelix.master.utils.TestInstanceFactory;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link DependenciesDashboardApi}.
 *
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
public class DependenciesDashboardApiTest extends AbstractDashboardApiTest {

    private static final String LIBRARY_APPLICATIONS =
            "/api/external/dashboard/dependencies/libraries/applications?groupId=org.example&artifactId=lib";

    @Autowired
    private InstanceRegistry registry;

    @Autowired
    private DependencyAnalysisService dependencyAnalysisService;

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
                      "succession": {
                        "kind": "NO_DIRECT_REPLACEMENT",
                        "value": "${json-unit.any-string}"
                      },
                      "reference": {
                        "label": "HdrHistogram",
                        "url": "https://github.com/HdrHistogram/HdrHistogram"
                      }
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
                .uri("/api/external/dashboard/dependencies/libraries?search=LOGBACK:LOGBACK")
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
                        MasterWebEndpoints.DASHBOARD_READ_DEPENDENCIES, "/api/external/dashboard/dependencies"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_DEPENDENCIES_LIBRARIES,
                        "/api/external/dashboard/dependencies/libraries"),
                new TestableMasterWebEndpoint(
                        MasterWebEndpoints.DASHBOARD_READ_DEPENDENCIES_LIBRARY_APPLICATIONS, LIBRARY_APPLICATIONS));
    }

    private Instance registeredInstanceOf(String groupId, String artifactId) {
        Instance instance = TestInstanceFactory.create(UUID.randomUUID().toString(), groupId, artifactId);
        registry.register(instance);
        return instance;
    }
}
