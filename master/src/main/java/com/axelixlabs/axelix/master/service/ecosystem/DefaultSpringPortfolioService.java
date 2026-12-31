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

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.util.StringUtils;

import com.axelixlabs.axelix.master.api.external.contract.MaintenanceWindowEntry;
import com.axelixlabs.axelix.master.api.external.contract.PlatformDistribution;
import com.axelixlabs.axelix.master.api.external.contract.PlatformLineUsage;
import com.axelixlabs.axelix.master.api.external.contract.PlatformMajorGroup;
import com.axelixlabs.axelix.master.api.external.contract.SpringPlatform;
import com.axelixlabs.axelix.master.api.external.contract.SpringPortfolioApplication;
import com.axelixlabs.axelix.master.api.external.contract.SpringPortfolioResponse;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.Platform;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.PlatformName;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.PlatformReleaseLine;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.ApplicationPlatformVersions;
import com.axelixlabs.axelix.master.service.ecosystem.platform.PlatformCatalog;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;

/**
 * Default implementation of {@link SpringPortfolioService}.
 *
 * @author Nikita Kirillov
 */
public class DefaultSpringPortfolioService implements SpringPortfolioService {

    private final DatabaseHistoricalApplicationSnapshotService snapshotService;
    private final PlatformCatalog platformCatalog;

    public DefaultSpringPortfolioService(
            DatabaseHistoricalApplicationSnapshotService snapshotService, PlatformCatalog platformCatalog) {
        this.snapshotService = snapshotService;
        this.platformCatalog = platformCatalog;
    }

    @Override
    public SpringPortfolioResponse getSpringPortfolio(List<ApplicationId> applicationIds) {
        List<ApplicationPlatformVersions> applications = snapshotService.getPlatformVersions(applicationIds);

        LocalDate today = LocalDate.now();
        Platform springBoot = platformCatalog.find(PlatformName.SPRING_BOOT);
        Platform springFramework = platformCatalog.find(PlatformName.SPRING_FRAMEWORK);

        int applicationsTotal = applications.size();

        int fullyOssSupported = (int) applications.stream()
                .filter(app -> isFullyOssSupported(app, springBoot, springFramework, today))
                .count();

        List<PlatformReleaseLine> bootLines = applications.stream()
                .map(app -> springBoot.lineOf(app.springBootVersion()))
                .flatMap(Optional::stream)
                .toList();

        List<PlatformReleaseLine> frameworkLines = applications.stream()
                .map(app -> springFramework.lineOf(app.springFrameworkVersion()))
                .flatMap(Optional::stream)
                .toList();

        PlatformDistribution springBootPlatformDistribution =
                distribution(SpringPlatform.SPRING_BOOT, bootLines, applicationsTotal, today);

        PlatformDistribution springFrameworkPlatformDistribution =
                distribution(SpringPlatform.SPRING_FRAMEWORK, frameworkLines, applicationsTotal, today);

        List<MaintenanceWindowEntry> linesInUse = Stream.concat(
                        linesInUse(SpringPlatform.SPRING_BOOT, bootLines, today).stream(),
                        linesInUse(SpringPlatform.SPRING_FRAMEWORK, frameworkLines, today).stream())
                .toList();

        return new SpringPortfolioResponse()
                .applicationsTotal(applicationsTotal)
                .applicationsFullyOssSupported(fullyOssSupported)
                .springBoot(springBootPlatformDistribution)
                .springFramework(springFrameworkPlatformDistribution)
                .linesInUse(linesInUse)
                .computedAt(Instant.now());
    }

    @Override
    public List<SpringPortfolioApplication> getApplications(List<ApplicationId> applicationIds) {
        LocalDate today = LocalDate.now();
        Platform springBoot = platformCatalog.find(PlatformName.SPRING_BOOT);
        Platform springFramework = platformCatalog.find(PlatformName.SPRING_FRAMEWORK);

        return snapshotService.getPlatformVersions(applicationIds).stream()
                .map(app -> new SpringPortfolioApplication()
                        .name(assembleAppName(app))
                        .springBootLine(Platform.springReleaseLine(app.springBootVersion()))
                        .springFrameworkLine(Platform.springReleaseLine(app.springFrameworkVersion()))
                        .ossSupported(isFullyOssSupported(app, springBoot, springFramework, today)))
                .sorted(Comparator.comparing(SpringPortfolioApplication::getName))
                .toList();
    }

    private static String assembleAppName(ApplicationPlatformVersions app) {
        if (StringUtils.hasText(app.groupId())) {
            // it might be that groupId is empty, e.g. it is possible for gradle projects
            return app.groupId() + ":" + app.artifactId();
        } else {
            return app.artifactId();
        }
    }

    private boolean isFullyOssSupported(
            ApplicationPlatformVersions app, Platform springBoot, Platform springFramework, LocalDate today) {

        Optional<PlatformReleaseLine> bootLine = springBoot.lineOf(app.springBootVersion());
        Optional<PlatformReleaseLine> frameworkLine = springFramework.lineOf(app.springFrameworkVersion());

        return bootLine.map(line -> line.ossSupportedAt(today)).orElse(false)
                && frameworkLine.map(line -> line.ossSupportedAt(today)).orElse(false);
    }

    private PlatformDistribution distribution(
            SpringPlatform platform, List<PlatformReleaseLine> resolvedLines, int applicationsTotal, LocalDate today) {

        Map<PlatformReleaseLine, Long> applicationsPerLine = countByLine(resolvedLines);

        int applicationsOnOssSupportedLine = applicationsPerLine.entrySet().stream()
                .filter(entry -> entry.getKey().ossSupportedAt(today))
                .mapToInt(entry -> entry.getValue().intValue())
                .sum();

        List<PlatformMajorGroup> majors = applicationsPerLine.entrySet().stream()
                .collect(Collectors.groupingBy(entry -> majorOf(entry.getKey())))
                .entrySet()
                .stream()
                .map(byMajor -> toMajorGroup(byMajor.getKey(), byMajor.getValue(), applicationsTotal, today))
                .sorted(Comparator.comparingInt((PlatformMajorGroup group) -> Integer.parseInt(group.getMajor()))
                        .reversed())
                .toList();

        return new PlatformDistribution()
                .platform(platform)
                .applicationsOnOssSupportedLine(applicationsOnOssSupportedLine)
                .applicationsTotal(applicationsTotal)
                .majors(majors);
    }

    private List<MaintenanceWindowEntry> linesInUse(
            SpringPlatform platform, List<PlatformReleaseLine> resolvedLines, LocalDate today) {
        return countByLine(resolvedLines).entrySet().stream()
                .map(entry -> new MaintenanceWindowEntry()
                        .platform(platform)
                        .line(entry.getKey().line())
                        .releasedAt(entry.getKey().releasedAt())
                        .ossSupportEndsAt(Objects.requireNonNull(
                                entry.getKey().ossSupportEndsAt(), "Spring maintenance deadline"))
                        .ossSupported(entry.getKey().ossSupportedAt(today))
                        .applicationCount(entry.getValue().intValue()))
                .sorted(Comparator.comparing(MaintenanceWindowEntry::getReleasedAt))
                .toList();
    }

    private static Map<PlatformReleaseLine, Long> countByLine(List<PlatformReleaseLine> resolvedLines) {
        return resolvedLines.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    private PlatformMajorGroup toMajorGroup(
            String major, List<Map.Entry<PlatformReleaseLine, Long>> lines, int applicationsTotal, LocalDate today) {

        List<PlatformLineUsage> lineUsages = lines.stream()
                .map(entry -> new PlatformLineUsage()
                        .line(entry.getKey().line())
                        .applicationCount(entry.getValue().intValue())
                        .applicationPercentage(percentageOf(entry.getValue(), applicationsTotal))
                        .ossSupported(entry.getKey().ossSupportedAt(today)))
                .sorted(Comparator.comparing(PlatformLineUsage::getLine).reversed())
                .toList();

        long applicationsOnMajor = lines.stream().mapToLong(Map.Entry::getValue).sum();

        return new PlatformMajorGroup()
                .major(major)
                .applicationCount(applicationsOnMajor)
                .applicationPercentage(percentageOf(applicationsOnMajor, applicationsTotal))
                .lines(lineUsages);
    }

    /**
     * The major generation a release line belongs to, e.g. {@code "3"} for the line {@code 3.5.x}.
     */
    private static String majorOf(PlatformReleaseLine platformReleaseLine) {
        return platformReleaseLine
                .line()
                .substring(0, platformReleaseLine.line().indexOf('.'));
    }

    private static int percentageOf(long count, int total) {
        return total == 0 ? 0 : (int) Math.round((count * 100.0) / total);
    }
}
