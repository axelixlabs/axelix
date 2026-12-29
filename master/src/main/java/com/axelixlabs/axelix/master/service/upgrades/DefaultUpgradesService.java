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
package com.axelixlabs.axelix.master.service.upgrades;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.domain.version.AxelixVersionDiscoverer;
import com.axelixlabs.axelix.master.api.external.contract.ObservedService;
import com.axelixlabs.axelix.master.api.external.contract.StarterVersionUsage;
import com.axelixlabs.axelix.master.api.external.contract.UpgradeImpactResponse;
import com.axelixlabs.axelix.master.api.external.contract.UpgradesResponse;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.LatestStarterVersion;
import com.axelixlabs.axelix.master.service.dashboard.DashboardService;
import com.axelixlabs.axelix.master.service.discovery.WindowCompatibilityDetectionStrategy;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;
import com.axelixlabs.axelix.master.utils.SemanticVersion;

import static com.axelixlabs.axelix.master.service.discovery.WindowCompatibilityDetectionStrategy.WINDOW_SIZE;

/**
 * Default implementation of {@link UpgradesService}.
 *
 * @author Nikita Kirillov
 * @author Mahendra M R
 */
@Service
public class DefaultUpgradesService implements UpgradesService {

    public static final int OBSERVATION_WINDOW_DAYS = 30;

    private final DashboardService dashboardService;
    private final AxelixVersionDiscoverer axelixVersionDiscoverer;

    public DefaultUpgradesService(DashboardService dashboardService, AxelixVersionDiscoverer axelixVersionDiscoverer) {
        this.dashboardService = dashboardService;
        this.axelixVersionDiscoverer = axelixVersionDiscoverer;
    }

    @Override
    public UpgradesResponse getUpgrades() {
        String masterVersion =
                SemanticVersion.parse(axelixVersionDiscoverer.getVersion()).majorMinor();

        LocalDate since = LocalDate.now(ZoneOffset.UTC).minusDays(OBSERVATION_WINDOW_DAYS);
        List<LatestStarterVersion> snapshots = dashboardService.getStarterVersionsSince(since);

        List<ObservedService> services = new ArrayList<>();
        Map<String, Integer> serviceCountByVersion = new HashMap<>();

        for (LatestStarterVersion snapshot : snapshots) {
            Optional<SemanticVersion> parsed = SemanticVersion.tryParse(snapshot.starterVersion());
            if (parsed.isEmpty()) {
                continue;
            }
            SemanticVersion version = parsed.get();

            serviceCountByVersion.merge(version.majorMinor(), 1, Integer::sum);

            services.add(new ObservedService()
                    .artifactId(snapshot.artifactId())
                    .groupId(snapshot.groupId())
                    .starterVersion(snapshot.starterVersion())
                    .lastSeen(snapshot.date()));
        }

        services.sort(
                Comparator.comparing((ObservedService service) -> SemanticVersion.parse(service.getStarterVersion()))
                        .thenComparing(ObservedService::getLastSeen)
                        .thenComparing(ObservedService::getGroupId)
                        .thenComparing(ObservedService::getArtifactId));

        return new UpgradesResponse()
                .masterVersion(masterVersion)
                .compatibilityWindow(WINDOW_SIZE)
                .starterVersions(buildStarterVersions(serviceCountByVersion))
                .services(services);
    }

    @Override
    public UpgradeImpactResponse getUpgradeImpact(String targetVersion) {
        SemanticVersion target = SemanticVersion.tryParseMajorMinor(targetVersion)
                .orElseThrow(() -> new BadRequestException("Not a valid major.minor version: " + targetVersion));

        LocalDate since = LocalDate.now(ZoneOffset.UTC).minusDays(OBSERVATION_WINDOW_DAYS);

        int lostApplications = 0;
        for (LatestStarterVersion snapshot : dashboardService.getStarterVersionsSince(since)) {
            Optional<SemanticVersion> parsed = SemanticVersion.tryParse(snapshot.starterVersion());
            if (parsed.isEmpty()) {
                continue;
            }
            if (!WindowCompatibilityDetectionStrategy.isCompatible(target, parsed.get())) {
                lostApplications++;
            }
        }

        return new UpgradeImpactResponse().targetVersion(targetVersion).lostApplications(lostApplications);
    }

    private static List<StarterVersionUsage> buildStarterVersions(Map<String, Integer> serviceCountByVersion) {
        List<StarterVersionUsage> starterVersions = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : serviceCountByVersion.entrySet()) {
            starterVersions.add(
                    new StarterVersionUsage().version(entry.getKey()).serviceCount(entry.getValue()));
        }

        starterVersions.sort(DefaultUpgradesService::compareVersionsDescending);
        return starterVersions;
    }

    /**
     * Orders {@code major.minor} labels newest first.
     * A plain string comparison would sort {@code 1.10} before {@code 1.9}.
     */
    private static int compareVersionsDescending(StarterVersionUsage a, StarterVersionUsage b) {
        String[] partsA = a.getVersion().split("\\.", 2);
        String[] partsB = b.getVersion().split("\\.", 2);

        int majorCompare = Integer.compare(Integer.parseInt(partsB[0]), Integer.parseInt(partsA[0]));
        if (majorCompare != 0) {
            return majorCompare;
        }

        return Integer.compare(Integer.parseInt(partsB[1]), Integer.parseInt(partsA[1]));
    }
}
