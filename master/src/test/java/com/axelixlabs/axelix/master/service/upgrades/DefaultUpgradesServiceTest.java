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
import java.util.List;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.common.domain.insights.GarbageCollector;
import com.axelixlabs.axelix.common.domain.version.AxelixVersionDiscoverer;
import com.axelixlabs.axelix.master.api.external.contract.ObservedService;
import com.axelixlabs.axelix.master.api.external.contract.StarterVersionUsage;
import com.axelixlabs.axelix.master.api.external.contract.UpgradeImpactResponse;
import com.axelixlabs.axelix.master.api.external.contract.UpgradesResponse;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot.SnapshotId;
import com.axelixlabs.axelix.master.domain.Insights;
import com.axelixlabs.axelix.master.domain.JavaVersion;
import com.axelixlabs.axelix.master.domain.JdkVendor;
import com.axelixlabs.axelix.master.service.discovery.WindowCompatibilityDetectionStrategy;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;
import com.axelixlabs.axelix.master.utils.SemanticVersion;
import com.axelixlabs.axelix.master.utils.database.DatabaseMatrixTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link DefaultUpgradesService}.
 *
 * @author Nikita Kirillov
 */
@DatabaseMatrixTest
class DefaultUpgradesServiceTest {

    @Autowired
    private UpgradesService subject;

    @Autowired
    private AxelixVersionDiscoverer axelixVersionDiscoverer;

    @Autowired
    private JdbcAggregateTemplate jdbcAggregateTemplate;

    private String masterVersion;

    @BeforeEach
    @AfterEach
    void cleanHistoricalApplicationSnapshots() {
        jdbcAggregateTemplate.deleteAll(HistoricalApplicationSnapshot.class);
    }

    @BeforeEach
    void setUp() {
        masterVersion =
                SemanticVersion.parse(axelixVersionDiscoverer.getVersion()).majorMinor();
    }

    @Test
    void returnsAnEmptyResponseWhenNoServiceHasBeenSeen() {
        // when.
        UpgradesResponse response = subject.getUpgrades();

        // then.
        assertThat(response.getMasterVersion()).isEqualTo(masterVersion);
        assertThat(response.getCompatibilityWindow()).isEqualTo(WindowCompatibilityDetectionStrategy.WINDOW_SIZE);
        assertThat(response.getStarterVersions()).isEmpty();
        assertThat(response.getServices()).isEmpty();
    }

    @Test
    void groupsStarterVersionsAndReturnsAllServicesOldestStarterFirst() {
        // given. four services with different starter versions and observation dates.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(List.of(
                snapshot("app-a", today, "1.10.2"),
                snapshot("app-b", today, "1.3.1"),
                snapshot("app-c", today, "1.2.1"),
                snapshot("app-d", today.minusDays(5), "1.2.10")));

        // when.
        UpgradesResponse response = subject.getUpgrades();

        // then.
        assertThat(response.getMasterVersion()).isEqualTo(masterVersion);

        assertThat(response.getStarterVersions())
                .extracting(StarterVersionUsage::getVersion, StarterVersionUsage::getServiceCount)
                .containsExactly(Tuple.tuple("1.10", 1), Tuple.tuple("1.3", 1), Tuple.tuple("1.2", 2));

        assertThat(response.getServices())
                .extracting(
                        ObservedService::getArtifactId,
                        ObservedService::getGroupId,
                        ObservedService::getStarterVersion,
                        ObservedService::getLastSeen)
                .containsExactly(
                        Tuple.tuple("app-c", "com.example", "1.2.1", today),
                        Tuple.tuple("app-d", "com.example", "1.2.10", today.minusDays(5)),
                        Tuple.tuple("app-b", "com.example", "1.3.1", today),
                        Tuple.tuple("app-a", "com.example", "1.10.2", today));
    }

    @Test
    void ignoresServicesNotSeenWithinTheObservationWindow() {
        // given. one service seen today, another outside the 30-day window.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(List.of(
                snapshot("current", today, "1.4.0"),
                snapshot("stale", today.minusDays(DefaultUpgradesService.OBSERVATION_WINDOW_DAYS + 1), "1.0.0")));

        // when.
        UpgradesResponse response = subject.getUpgrades();

        // then.
        assertThat(response.getStarterVersions())
                .extracting(StarterVersionUsage::getVersion)
                .containsExactly("1.4");
        assertThat(response.getServices())
                .extracting(ObservedService::getArtifactId)
                .containsExactly("current");
    }

    @Test
    void onlyTheLatestSnapshotOfEachServiceWithinTheWindowCounts() {
        // given. the same service reported an older version yesterday, and a newer one today.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(
                List.of(snapshot("app-a", today.minusDays(1), "1.2.0"), snapshot("app-a", today, "1.4.0")));

        // when.
        UpgradesResponse response = subject.getUpgrades();

        // then.
        assertThat(response.getServices())
                .extracting(ObservedService::getStarterVersion, ObservedService::getLastSeen)
                .containsExactly(Tuple.tuple("1.4.0", today));
    }

    @Test
    void skipsServicesWhoseStarterVersionCannotBeParsed() {
        // given. one service on a valid version, another whose starter version is not a semantic version.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(
                List.of(snapshot("valid", today, "1.4.0"), snapshot("broken", today, "not-a-version")));

        // when.
        UpgradesResponse response = subject.getUpgrades();

        // then. the unparseable service is ignored everywhere.
        assertThat(response.getStarterVersions())
                .extracting(StarterVersionUsage::getVersion)
                .containsExactly("1.4");
        assertThat(response.getServices())
                .extracting(ObservedService::getArtifactId)
                .containsExactly("valid");
    }

    @Test
    void returnsZeroWhenNoServiceHasBeenSeen() {
        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then.
        assertThat(response.getTargetVersion()).isEqualTo("1.6");
        assertThat(response.getLostApplications()).isZero();
    }

    @Test
    void countsServicesFallingOutOfTheCompatibilityWindowOfTheTargetVersion() {
        // given. the window of 1.6 covers starters from 1.3 up to 1.6.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(List.of(
                snapshot("same-minor", today, "1.6.0"),
                snapshot("window-edge", today, "1.3.9"),
                snapshot("too-old", today, "1.2.5"),
                snapshot("newer-than-target", today, "1.7.0"),
                snapshot("other-major", today, "2.4.0")));

        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then.
        assertThat(response.getLostApplications()).isEqualTo(3);
    }

    @Test
    void upgradeImpactIgnoresMalformedStarterVersions() {
        // given. one service on an incompatible version, another whose starter version is not a semantic version.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(
                List.of(snapshot("too-old", today, "1.2.5"), snapshot("broken", today, "not-a-version")));

        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then. the unparseable service is ignored, while the incompatible valid service is counted.
        assertThat(response.getTargetVersion()).isEqualTo("1.6");
        assertThat(response.getLostApplications()).isEqualTo(1);
    }

    @Test
    void returnsZeroLostApplicationsWhenAllStarterVersionsAreMalformed() {
        // given. services whose starter versions are not semantic versions.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(
                List.of(snapshot("broken-a", today, "not-a-version"), snapshot("broken-b", today, "not-a-version")));

        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then.
        assertThat(response.getTargetVersion()).isEqualTo("1.6");
        assertThat(response.getLostApplications()).isZero();
    }

    @Test
    void upgradeImpactIgnoresServicesNotSeenWithinTheObservationWindow() {
        // given. an incompatible service that was last seen outside the 30-day window.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(List.of(
                snapshot("current", today, "1.6.0"),
                snapshot("stale", today.minusDays(DefaultUpgradesService.OBSERVATION_WINDOW_DAYS + 1), "1.0.0")));

        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then.
        assertThat(response.getLostApplications()).isZero();
    }

    @Test
    void onlyTheLatestSnapshotOfEachServiceCounts() {
        // given. the service was on an incompatible version yesterday, but upgraded today.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbcAggregateTemplate.insertAll(
                List.of(snapshot("app-a", today.minusDays(1), "1.0.0"), snapshot("app-a", today, "1.5.0")));

        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then.
        assertThat(response.getLostApplications()).isZero();
    }

    @Test
    void rejectsTargetVersionThatIsNotMajorMinor() {
        assertThatThrownBy(() -> subject.getUpgradeImpact("not-a-version")).isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsTargetVersionThatCarriesAPatchSegment() {
        assertThatThrownBy(() -> subject.getUpgradeImpact("1.6.0")).isInstanceOf(BadRequestException.class);
    }

    private static HistoricalApplicationSnapshot snapshot(String artifactId, LocalDate date, String starterVersion) {
        return new HistoricalApplicationSnapshot(
                new SnapshotId("com.example", artifactId, date),
                new Insights(
                        new Insights.HotSpot(
                                new Insights.HotSpot.ProjectLeyden(false, false),
                                new Insights.HotSpot.GarbageCollector(false, GarbageCollector.G1),
                                new Insights.HotSpot.ProjectLilliput(false)),
                        new Insights.SpringFramework(false),
                        new PersistenceInsights().transactions(List.of())),
                new HistoricalApplicationSnapshot.Versions(
                        starterVersion, "3.5.0", "6.2.0", new JavaVersion(21, 0, 0, 0), JdkVendor.ADOPTIUM, null));
    }
}
