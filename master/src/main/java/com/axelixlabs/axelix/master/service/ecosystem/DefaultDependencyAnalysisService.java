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
package com.axelixlabs.axelix.master.service.ecosystem;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessException;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.axelixlabs.axelix.master.api.external.contract.ApplicationUsage;
import com.axelixlabs.axelix.master.api.external.contract.DependenciesDashboardResponse;
import com.axelixlabs.axelix.master.api.external.contract.DependencyApplicationsResponse;
import com.axelixlabs.axelix.master.api.external.contract.DependencyCoordinates;
import com.axelixlabs.axelix.master.api.external.contract.DependencyEcosystem;
import com.axelixlabs.axelix.master.api.external.contract.DependencyLibrariesResponse;
import com.axelixlabs.axelix.master.api.external.contract.DependencySupportStatus;
import com.axelixlabs.axelix.master.api.external.contract.SoftwareProjectReference;
import com.axelixlabs.axelix.master.api.external.contract.SoftwareProjectSuccession;
import com.axelixlabs.axelix.master.api.external.contract.SuccessionKind;
import com.axelixlabs.axelix.master.api.external.contract.UsedLibrary;
import com.axelixlabs.axelix.master.api.external.contract.VersionUsage;
import com.axelixlabs.axelix.master.api.external.response.dependencies.AnalyzedDependency;
import com.axelixlabs.axelix.master.api.external.response.dependencies.AppFrameworkInfo;
import com.axelixlabs.axelix.master.api.external.response.dependencies.DependencyAnalysisResponse;
import com.axelixlabs.axelix.master.domain.ActuatorEndpoints;
import com.axelixlabs.axelix.master.domain.ApplicationDependencies;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.ecosystem.libraries.Library;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.Platform;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.PlatformName;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.PlatformReleaseLine;
import com.axelixlabs.axelix.master.domain.ecosystem.projects.SoftwareProject;
import com.axelixlabs.axelix.master.domain.ecosystem.projects.SupportStatus;
import com.axelixlabs.axelix.master.domain.http.NoHttpPayload;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.domain.instance.InstanceSbom;
import com.axelixlabs.axelix.master.exception.SbomNotAvailableException;
import com.axelixlabs.axelix.master.repository.ApplicationDependenciesRepository;
import com.axelixlabs.axelix.master.service.ecosystem.platform.PlatformCatalog;
import com.axelixlabs.axelix.master.service.ecosystem.projects.SoftwareProjectsCatalog;
import com.axelixlabs.axelix.master.service.ecosystem.sbom.ParsedSbom;
import com.axelixlabs.axelix.master.service.ecosystem.sbom.ParsedSbom.ResolvedSbomComponent;
import com.axelixlabs.axelix.master.service.ecosystem.sbom.SbomParser;
import com.axelixlabs.axelix.master.service.ecosystem.sbom.SbomParsingException;
import com.axelixlabs.axelix.master.service.state.InstanceRegistry;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;
import com.axelixlabs.axelix.master.service.transport.EndpointInvoker;

/**
 * Default {@link DependencyAnalysisService}.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
public class DefaultDependencyAnalysisService implements DependencyAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(DefaultDependencyAnalysisService.class);

    private static final int MAX_PAGE_SIZE = 100;

    private final EndpointInvoker endpointInvoker;
    private final ApplicationDependenciesRepository applicationDependenciesRepository;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;
    private final SbomParser sbomParser;
    private final SoftwareProjectsCatalog softwareProjectsCatalog;
    private final PlatformCatalog platformCatalog;
    private final InstanceRegistry instanceRegistry;
    private final TransactionTemplate nestedTransaction;

    public DefaultDependencyAnalysisService(
            EndpointInvoker endpointInvoker,
            ApplicationDependenciesRepository applicationDependenciesRepository,
            JdbcAggregateTemplate jdbcAggregateTemplate,
            SbomParser sbomParser,
            SoftwareProjectsCatalog softwareProjectsCatalog,
            PlatformCatalog platformCatalog,
            InstanceRegistry instanceRegistry,
            PlatformTransactionManager transactionManager) {
        this.endpointInvoker = endpointInvoker;
        this.applicationDependenciesRepository = applicationDependenciesRepository;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
        this.sbomParser = sbomParser;
        this.softwareProjectsCatalog = softwareProjectsCatalog;
        this.platformCatalog = platformCatalog;
        this.instanceRegistry = instanceRegistry;
        this.nestedTransaction = new TransactionTemplate(transactionManager);
        this.nestedTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
    }

    @Override
    public DependencyAnalysisResponse analyzeFor(InstanceId instanceId) {
        Instance instance = instanceRegistry.getOrThrow(instanceId);

        ParsedSbom sbom = sbomParser.parse(rawSbomOf(instanceId));

        List<AnalyzedDependency> dependencies = sbom.components().stream()
                .map(component -> new AnalyzedDependency(
                        new AnalyzedDependency.Dependency(component.coordinates(), component.version()),
                        sbom.resolutionPathOf(component),
                        softwareProjectsCatalog.resolve(component.coordinates()).orElse(null)))
                .toList();

        return new DependencyAnalysisResponse(
                sbom.rootCoordinates(), Instant.now(), platformWindowOf(instance), dependencies);
    }

    @Override
    public byte[] getRawSbomFor(InstanceId instanceId) {
        instanceRegistry.getOrThrow(instanceId);

        return rawSbomOf(instanceId);
    }

    @Override
    public void store(Instance instance, String sbom) {
        ApplicationId applicationId = instance.applicationId();

        try {
            sbomParser.parse(sbom.getBytes(StandardCharsets.UTF_8));
        } catch (SbomParsingException e) {
            log.warn("Ignoring the malformed dependency SBOM reported by '{}'", applicationId, e);
            return;
        }

        jdbcAggregateTemplate.upsert(new InstanceSbom(instance.id(), sbom, Instant.now()));

        Optional<ApplicationDependencies> current = applicationDependenciesRepository.findByApplication(
                applicationId.groupId(), applicationId.artifactId());

        if (current.isPresent()) {
            jdbcAggregateTemplate.update(
                    new ApplicationDependencies(current.get().id(), applicationId, sbom, Instant.now()));
            return;
        }

        try {
            // the savepoint keeps the enclosing transaction usable if the insert below fails
            nestedTransaction.executeWithoutResult(_ -> jdbcAggregateTemplate.insert(
                    new ApplicationDependencies(UUID.randomUUID().toString(), applicationId, sbom, Instant.now())));
        } catch (DataAccessException e) {
            log.warn("Unable to store the dependency SBOM of '{}'", applicationId, e);
        }
    }

    // TODO: Drop the fallback to the instance in 1.6, together with ActuatorEndpoints.GET_DEPENDENCIES_SBOM.
    //  Until then, it serves the instances with starters older than 1.3, which do not report the SBOM on registration
    private byte[] rawSbomOf(InstanceId instanceId) {
        InstanceSbom stored = jdbcAggregateTemplate.findById(instanceId, InstanceSbom.class);

        if (stored != null) {
            return stored.sbom().getBytes(StandardCharsets.UTF_8);
        }

        byte[] rawSbom =
                endpointInvoker.invoke(instanceId, ActuatorEndpoints.GET_DEPENDENCIES_SBOM, NoHttpPayload.INSTANCE);

        if (rawSbom.length == 0) {
            throw new SbomNotAvailableException(instanceId);
        }

        return rawSbom;
    }

    @Override
    public DependenciesDashboardResponse getDashboard(List<ApplicationId> applications) {
        LibrariesUsage usage = aggregateLibrariesUsage(applications);

        Map<String, Long> librariesByStatus = new HashMap<>();
        Map<String, Map<String, Long>> riskyLibrariesByEcosystem = new HashMap<>();

        for (Library library : usage.applicationsCountByLibrary().keySet()) {
            softwareProjectsCatalog.resolve(library).ifPresent(project -> {
                librariesByStatus.merge(project.status().name(), 1L, Long::sum);
                if (project.status() != SupportStatus.ACTIVE) {
                    riskyLibrariesByEcosystem
                            .computeIfAbsent(project.ecosystem().name(), _ -> new HashMap<>())
                            .merge(project.status().name(), 1L, Long::sum);
                }
            });
        }

        return new DependenciesDashboardResponse()
                .totalApplications(usage.totalApplicationsCount())
                .applicationsWithRiskyDependencies(usage.applicationsWithRiskyDependencies())
                .applicationsByStatus(usage.applicationsCountByStatus())
                .totalLibraries((long) usage.applicationsCountByLibrary().size())
                .librariesByStatus(librariesByStatus)
                .riskyLibrariesByEcosystem(riskyLibrariesByEcosystem)
                .computedAt(Instant.now());
    }

    @Override
    public DependencyLibrariesResponse getLibraries(DependencyLibrariesQuery query, List<ApplicationId> applications) {
        validatePage(query.page(), query.size());

        LibrariesUsage usage = aggregateLibrariesUsage(applications);

        List<UsedLibrary> matching = usage.applicationsCountByLibrary().entrySet().stream()
                .map(entry -> toUsedLibrary(entry.getKey(), entry.getValue(), usage))
                .filter(library -> matches(library, query))
                .sorted(sortResults())
                .toList();

        List<UsedLibrary> page = matching.stream()
                .skip((long) query.page() * query.size())
                .limit(query.size())
                .toList();

        return new DependencyLibrariesResponse()
                .libraries(page)
                .matchingLibraries((long) matching.size())
                .page(query.page())
                .size(query.size());
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException(
                    "The page must be at least 0 and the size between 1 and %d".formatted(MAX_PAGE_SIZE));
        }
    }

    @Override
    public DependencyApplicationsResponse getApplications(
            DependencyApplicationsQuery query, List<ApplicationId> applications) {
        validatePage(query.page(), query.size());
        String search = query.search() == null ? "" : query.search().trim().toLowerCase(Locale.ROOT);
        List<ApplicationUsage> matching = getDependencies(applications).stream()
                .filter(application -> {
                    ApplicationId id = application.applicationId();
                    return (id.groupId() + ":" + id.artifactId())
                            .toLowerCase(Locale.ROOT)
                            .contains(search);
                })
                .flatMap(application -> parseOrSkip(application).stream().map(sbom -> {
                    List<String> versions = sbom.components().stream()
                            .filter(component -> component.coordinates().equals(query.library()))
                            .map(ResolvedSbomComponent::version)
                            .filter(query::matchesVersion)
                            .distinct()
                            .sorted(MavenVersionComparator.INSTANCE.reversed().thenComparing(Comparator.naturalOrder()))
                            .toList();
                    ApplicationId id = application.applicationId();
                    return new ApplicationUsage()
                            .applicationId(new DependencyCoordinates()
                                    .groupId(id.groupId())
                                    .artifactId(id.artifactId()))
                            .resolvedVersions(versions);
                }))
                .filter(application -> !application.getResolvedVersions().isEmpty())
                .sorted(Comparator.comparing(
                                (ApplicationUsage app) -> app.getApplicationId().getGroupId())
                        .thenComparing(app -> app.getApplicationId().getArtifactId()))
                .toList();
        List<ApplicationUsage> page = matching.stream()
                .skip((long) query.page() * query.size())
                .limit(query.size())
                .toList();
        return new DependencyApplicationsResponse()
                .applications(page)
                .matchingApplications((long) matching.size())
                .page(query.page())
                .size(query.size());
    }

    private static Comparator<UsedLibrary> sortResults() {
        return Comparator.comparing((UsedLibrary library) -> !isRisky(library.getStatus()))
                .thenComparing(Comparator.comparingLong(UsedLibrary::getApplicationCount)
                        .reversed())
                .thenComparing(DefaultDependencyAnalysisService::coordinatesOf);
    }

    private UsedLibrary toUsedLibrary(Library library, long applicationCount, LibrariesUsage usage) {
        List<VersionUsage> versions =
                usage.applicationsCountByLibraryVersion().getOrDefault(library, Map.of()).entrySet().stream()
                        .sorted(Map.Entry.<String, Long>comparingByKey(MavenVersionComparator.INSTANCE)
                                .reversed())
                        .map(entry -> new VersionUsage().version(entry.getKey()).applicationCount(entry.getValue()))
                        .toList();
        double share = (applicationCount * 100.0) / usage.totalApplicationsCount();

        UsedLibrary result = new UsedLibrary()
                .library(new DependencyCoordinates().groupId(library.groupId()).artifactId(library.artifactId()))
                .applicationCount(applicationCount)
                .share(share)
                .versions(versions);
        softwareProjectsCatalog.resolve(library).ifPresent(project -> {
            result.status(DependencySupportStatus.fromValue(project.status().name()))
                    .ecosystem(DependencyEcosystem.fromValue(project.ecosystem().name()))
                    .summary(project.summary())
                    .reference(new SoftwareProjectReference()
                            .label(project.reference().label())
                            .url(project.reference().url()));
            var succession = project.succession();
            if (succession != null) {
                result.succession(new SoftwareProjectSuccession()
                        .kind(SuccessionKind.fromValue(succession.kind().name()))
                        .value(succession.value()));
            }
        });
        return result;
    }

    private static String coordinatesOf(UsedLibrary library) {
        return library.getLibrary().getGroupId() + ":" + library.getLibrary().getArtifactId();
    }

    private static boolean matches(UsedLibrary library, DependencyLibrariesQuery query) {
        String search = query.search();
        boolean matchesSearch = search == null
                || search.isBlank()
                || coordinatesOf(library)
                        .toLowerCase(Locale.ROOT)
                        .contains(search.trim().toLowerCase(Locale.ROOT));

        return matchesSearch
                && (query.statuses().isEmpty() || query.statuses().contains(library.getStatus()))
                && (query.ecosystems().isEmpty() || query.ecosystems().contains(library.getEcosystem()));
    }

    private static boolean isRisky(@Nullable DependencySupportStatus status) {
        return status != null && status != DependencySupportStatus.ACTIVE;
    }

    /**
     * Walks every stored SBOM once. A service is counted once per library, and once per version of it.
     */
    private LibrariesUsage aggregateLibrariesUsage(List<ApplicationId> applications) {
        // TODO: Each selected application's full SBOM is loaded and parsed on every request.
        //  Avoid repeating this work when the stored SBOM has not changed.
        List<ParsedSbom> sboms = getDependencies(applications).stream()
                .map(this::parseOrSkip)
                .flatMap(Optional::stream)
                .toList();

        Map<Library, Long> applicationsCountByLibrary = new HashMap<>();
        Map<Library, Map<String, Long>> applicationsCountByLibraryVersion = new HashMap<>();
        Map<String, Long> applicationsCountByStatus = new HashMap<>();
        long applicationsWithRiskyDependencies = 0;

        for (ParsedSbom sbom : sboms) {
            Map<Library, Set<String>> versionsByLibrary = sbom.components().stream()
                    .collect(Collectors.groupingBy(
                            ResolvedSbomComponent::coordinates,
                            Collectors.mapping(ResolvedSbomComponent::version, Collectors.toSet())));

            versionsByLibrary.forEach((library, versions) -> {
                applicationsCountByLibrary.merge(library, 1L, Long::sum);
                Map<String, Long> applicationsByVersion =
                        applicationsCountByLibraryVersion.computeIfAbsent(library, _ -> new HashMap<>());
                versions.forEach(version -> applicationsByVersion.merge(version, 1L, Long::sum));
            });

            Set<SupportStatus> statuses = versionsByLibrary.keySet().stream()
                    .map(softwareProjectsCatalog::resolve)
                    .flatMap(Optional::stream)
                    .map(SoftwareProject::status)
                    .collect(Collectors.toSet());
            statuses.forEach(status -> applicationsCountByStatus.merge(status.name(), 1L, Long::sum));
            if (statuses.stream().anyMatch(status -> status != SupportStatus.ACTIVE)) {
                applicationsWithRiskyDependencies++;
            }
        }

        return new LibrariesUsage(
                sboms.size(),
                applicationsWithRiskyDependencies,
                applicationsCountByStatus,
                applicationsCountByLibrary,
                applicationsCountByLibraryVersion);
    }

    private record LibrariesUsage(
            long totalApplicationsCount,
            long applicationsWithRiskyDependencies,
            Map<String, Long> applicationsCountByStatus,
            Map<Library, Long> applicationsCountByLibrary,
            Map<Library, Map<String, Long>> applicationsCountByLibraryVersion) {}

    private Optional<ParsedSbom> parseOrSkip(ApplicationDependencies application) {
        try {
            return Optional.of(sbomParser.parse(application.sbom().getBytes(StandardCharsets.UTF_8)));
        } catch (SbomParsingException e) {
            log.warn("Skipping the unparsable dependency SBOM of '{}'", application.applicationId(), e);
            return Optional.empty();
        }
    }

    private List<ApplicationDependencies> getDependencies(List<ApplicationId> applications) {
        if (applications.isEmpty()) {
            return List.of();
        }
        List<Object[]> coordinates = applications.stream()
                .map(id -> new Object[] {id.groupId(), id.artifactId()})
                .toList();
        return applicationDependenciesRepository.findByApplications(coordinates);
    }

    private AppFrameworkInfo platformWindowOf(Instance instance) {
        Platform springBoot = platformCatalog.find(PlatformName.SPRING_BOOT);

        Optional<PlatformReleaseLine> releaseLine = springBoot.lineOf(instance.springBootVersion());

        return new AppFrameworkInfo(
                springBoot.name().name(),
                instance.springBootVersion(),
                releaseLine.orElse(null),
                springBoot.latestKnownReleaseLine(),
                springBoot.minimalOssSupportedReleaseLine());
    }
}
