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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.axelixlabs.axelix.common.domain.version.AxelixVersionDiscoverer;
import com.axelixlabs.axelix.master.api.external.response.upgrades.UpgradeImpactResponse;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.LatestStarterVersion;
import com.axelixlabs.axelix.master.service.dashboard.DashboardService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DefaultUpgradesService}.
 *
 * @author Nikita Kirillov
 */
@ExtendWith(MockitoExtension.class)
class DefaultUpgradesServiceUnitTest {

    @Mock
    private DashboardService dashboardService;

    private DefaultUpgradesService subject;

    @BeforeEach
    void setUp() {
        AxelixVersionDiscoverer axelixVersionDiscoverer = () -> "1.6.0";
        subject = new DefaultUpgradesService(dashboardService, axelixVersionDiscoverer);
    }

    @Test
    void skipsMalformedStarterVersionsWhenCalculatingUpgradeImpact() {
        // given.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        when(dashboardService.getStarterVersionsSince(any(LocalDate.class)))
                .thenReturn(List.of(
                        snapshot("valid-older", "1.2.5", today), snapshot("malformed", "not-a-version", today)));

        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then.
        assertThat(response.targetVersion()).isEqualTo("1.6");
        assertThat(response.lostApplications()).isEqualTo(1);
    }

    @Test
    void returnsZeroLostApplicationsWhenAllStarterVersionsAreMalformed() {
        // given.
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        when(dashboardService.getStarterVersionsSince(any(LocalDate.class)))
                .thenReturn(List.of(snapshot("malformed", "not-a-version", today)));

        // when.
        UpgradeImpactResponse response = subject.getUpgradeImpact("1.6");

        // then.
        assertThat(response.targetVersion()).isEqualTo("1.6");
        assertThat(response.lostApplications()).isZero();
    }

    private static LatestStarterVersion snapshot(String artifactId, String starterVersion, LocalDate date) {
        return new LatestStarterVersion("com.example", artifactId, starterVersion, date);
    }
}
