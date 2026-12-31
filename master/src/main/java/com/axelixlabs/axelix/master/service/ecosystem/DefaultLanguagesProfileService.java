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

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.master.api.external.contract.JavaPortfolioApplication;
import com.axelixlabs.axelix.master.api.external.contract.JavaPortfolioResponse;
import com.axelixlabs.axelix.master.api.external.contract.JavaReleaseUsage;
import com.axelixlabs.axelix.master.api.external.contract.JdkReleaseLine;
import com.axelixlabs.axelix.master.api.external.contract.JdkVendorUsage;
import com.axelixlabs.axelix.master.api.external.contract.KotlinReleaseUsage;
import com.axelixlabs.axelix.master.api.external.contract.LanguageMix;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.JdkVendor;
import com.axelixlabs.axelix.master.domain.ecosystem.platform.PlatformReleaseLine;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.ApplicationLanguages;
import com.axelixlabs.axelix.master.service.ecosystem.platform.PlatformCatalog;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;
import com.axelixlabs.axelix.master.utils.SemanticVersion;

/**
 * Default implementation of {@link LanguagesProfileService}.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
public class DefaultLanguagesProfileService implements LanguagesProfileService {

    private final DatabaseHistoricalApplicationSnapshotService snapshotService;

    private final PlatformCatalog platformCatalog;

    public DefaultLanguagesProfileService(
            DatabaseHistoricalApplicationSnapshotService snapshotService, PlatformCatalog platformCatalog) {
        this.platformCatalog = platformCatalog;
        this.snapshotService = snapshotService;
    }

    @Override
    public JavaPortfolioResponse getLanguagesProfile(List<ApplicationId> applicationIds) {
        List<ApplicationLanguages> applications = snapshotService.getLanguages(applicationIds);

        int applicationsTotal = applications.size();

        List<JavaReleaseUsage> javaReleases = buildJavaReleaseUsage(applications);

        int applicationsOnLts = javaReleases.stream()
                .filter(JavaReleaseUsage::getLts)
                .mapToInt(JavaReleaseUsage::getApplicationCount)
                .sum();

        List<JdkVendorUsage> jdkVendors = buildJdkVendorsUsage(applications, applicationsTotal);

        // Kotlin adoption, per application. An application uses Kotlin when it reports a Kotlin version.
        List<String> kotlinReleasesPerApplication = applications.stream()
                .map(ApplicationLanguages::kotlinVersion)
                .filter(Objects::nonNull)
                .map(kotlinVersion -> SemanticVersion.tryParse(kotlinVersion)
                        .map(SemanticVersion::majorMinor)
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();

        int kotlinApplicationsCount = kotlinReleasesPerApplication.size();

        LanguageMix languageMix = null;
        List<KotlinReleaseUsage> kotlinReleases = List.of();

        if (kotlinApplicationsCount > 0) {
            int javaOnlyApplications = applicationsTotal - kotlinApplicationsCount;

            languageMix = new LanguageMix()
                    .javaOnlyApplications(javaOnlyApplications)
                    .javaOnlyPercentage(percentageOf(javaOnlyApplications, applicationsTotal))
                    .kotlinApplications(kotlinApplicationsCount)
                    .kotlinPercentage(percentageOf(kotlinApplicationsCount, applicationsTotal));

            kotlinReleases = buildKotlinReleaseUsage(kotlinReleasesPerApplication, kotlinApplicationsCount);
        }

        Instant computedAt = Instant.now();

        return new JavaPortfolioResponse()
                .applicationsOnLts(applicationsOnLts)
                .applicationsOnNonLts(applicationsTotal - applicationsOnLts)
                .javaReleases(javaReleases)
                .jdkVendors(jdkVendors)
                .languageMix(languageMix)
                .kotlinReleases(kotlinReleases)
                .computedAt(computedAt);
    }

    private static List<KotlinReleaseUsage> buildKotlinReleaseUsage(
            List<String> kotlinReleasesPerApplication, int kotlinApplicationsCount) {

        Map<String, Long> applicationsPerKotlinRelease = kotlinReleasesPerApplication.stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        List<KotlinReleaseUsage> kotlinReleases = applicationsPerKotlinRelease.entrySet().stream()
                .map(entry -> new KotlinReleaseUsage()
                        .release(entry.getKey())
                        .applicationCount(entry.getValue().intValue())
                        .applicationPercentage(percentageOf(entry.getValue(), kotlinApplicationsCount)))
                .sorted(Comparator.comparing(KotlinReleaseUsage::getRelease).reversed())
                .toList();

        return kotlinReleases;
    }

    private List<JdkVendorUsage> buildJdkVendorsUsage(List<ApplicationLanguages> applications, int total) {
        LocalDate today = LocalDate.now();
        var byVendor = applications.stream().collect(Collectors.groupingBy(ApplicationLanguages::jdkVendor));
        return byVendor.entrySet().stream()
                .map(entry -> {
                    var byRelease = entry.getValue().stream()
                            .collect(Collectors.groupingBy(
                                    app -> app.javaVersion().feature(), Collectors.counting()));
                    List<JdkReleaseLine> lines = byRelease.entrySet().stream()
                            .map(line -> releaseLine(
                                    entry.getKey(),
                                    line.getKey(),
                                    line.getValue().intValue(),
                                    today))
                            .sorted(Comparator.comparingInt(JdkReleaseLine::getRelease)
                                    .reversed())
                            .toList();
                    int count = entry.getValue().size();
                    return new JdkVendorUsage()
                            .vendor(entry.getKey().getDisplayName())
                            .applicationCount(count)
                            .applicationPercentage(percentageOf(count, total))
                            .lines(lines);
                })
                .sorted(Comparator.comparingInt(JdkVendorUsage::getApplicationCount)
                        .reversed()
                        .thenComparing(JdkVendorUsage::getVendor))
                .toList();
    }

    private JdkReleaseLine releaseLine(JdkVendor vendor, int release, int count, LocalDate today) {
        var policy = policyFor(vendor, release);
        return new JdkReleaseLine()
                .release(release)
                .releasedAt(policy.map(PlatformReleaseLine::releasedAt).orElse(null))
                .ossSupportEndsAt(
                        policy.map(PlatformReleaseLine::ossSupportEndsAt).orElse(null))
                .ossSupported(supportAt(policy, today))
                .applicationCount(count);
    }

    private Optional<PlatformReleaseLine> policyFor(JdkVendor vendor, int release) {
        return Optional.ofNullable(vendor.getPlatformName())
                .map(platformCatalog::find)
                .flatMap(platform -> platform.lineOf(Integer.toString(release)));
    }

    private static @Nullable Boolean supportAt(Optional<PlatformReleaseLine> policy, LocalDate today) {
        return policy.filter(line -> line.ossSupportEndsAt() != null)
                .map(line -> line.ossSupportedAt(today))
                .orElse(null);
    }

    @Override
    public List<JavaPortfolioApplication> getApplications(List<ApplicationId> applicationIds) {
        LocalDate today = LocalDate.now();
        return snapshotService.getLanguages(applicationIds).stream()
                .map(app -> {
                    int release = app.javaVersion().feature();
                    return new JavaPortfolioApplication()
                            .groupId(app.groupId())
                            .artifactId(app.artifactId())
                            .javaRelease(release)
                            .javaVersion(app.javaVersion().render())
                            .jdkVendor(app.jdkVendor().getDisplayName())
                            .ossSupported(supportAt(policyFor(app.jdkVendor(), release), today));
                })
                .sorted(Comparator.comparing(JavaPortfolioApplication::getGroupId)
                        .thenComparing(JavaPortfolioApplication::getArtifactId))
                .toList();
    }

    private static List<JavaReleaseUsage> buildJavaReleaseUsage(List<ApplicationLanguages> applications) {

        Map<Integer, Long> applicationsPerJavaRelease = applications.stream()
                .map(app -> app.javaVersion().feature())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        List<JavaReleaseUsage> javaReleases = applicationsPerJavaRelease.entrySet().stream()
                .map(entry -> new JavaReleaseUsage()
                        .release(entry.getKey())
                        .applicationCount(entry.getValue().intValue())
                        .applicationPercentage(percentageOf(entry.getValue(), applications.size()))
                        .lts(isLtsRelease(entry.getKey())))
                .sorted(Comparator.comparingInt(JavaReleaseUsage::getRelease).reversed())
                .toList();

        return javaReleases;
    }

    /**
     * Whether the given Java release is a long-term-support release. Java 8, 11 and 17 are LTS; from Java 21 onwards
     * LTS lands every four releases (21, 25, 29, ...).
     */
    private static boolean isLtsRelease(int featureJavaVersion) {
        if (featureJavaVersion == 8 || featureJavaVersion == 11 || featureJavaVersion == 17) {
            return true;
        }
        return featureJavaVersion >= 21 && (featureJavaVersion - 21) % 4 == 0;
    }

    private static int percentageOf(long count, int total) {
        return total == 0 ? 0 : (int) Math.round((count * 100.0) / total);
    }
}
