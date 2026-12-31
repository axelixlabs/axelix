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
package com.axelixlabs.axelix.master.service.dashboard;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.master.api.external.contract.PersistenceDashboardResponse;
import com.axelixlabs.axelix.master.api.external.contract.TreemapEntry;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.ServicePersistenceInsights;
import com.axelixlabs.axelix.master.service.state.DatabaseHistoricalApplicationSnapshotService;

/**
 * Builds persistence dashboards for the given applications.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
@Service
public class PersistenceDashboardService {

    private final DatabaseHistoricalApplicationSnapshotService snapshotService;

    public PersistenceDashboardService(DatabaseHistoricalApplicationSnapshotService snapshotService) {
        this.snapshotService = snapshotService;
    }

    /**
     * Builds the aggregated, ecosystem-wide persistence problems view used to render the persistence dashboard.
     * For every service only the most recent snapshot is considered, and its N + 1 and in-memory pagination
     * occasions are counted into a single per-service magnitude (how many associations / queries are affected,
     * independent of how many times each was loaded). Services without a given problem are omitted from the
     * corresponding treemap.
     *
     * @return the {@link PersistenceDashboardResponse} with one treemap entry per affected service.
     */
    public PersistenceDashboardResponse getDashboard(List<ApplicationId> applications) {
        List<ServicePersistenceInsights> latestPerService = snapshotService.getPersistenceInsights(applications);

        List<TreemapEntry> nPlusOne = new ArrayList<>();
        List<TreemapEntry> inMemoryPagination = new ArrayList<>();

        for (ServicePersistenceInsights service : latestPerService) {
            PersistenceInsights insights = service.persistenceInsights();

            int nPlusOneTotal = totalNPlusOneOccasions(insights);
            if (nPlusOneTotal > 0) {
                nPlusOne.add(new TreemapEntry().appName(service.artifactId()).size(nPlusOneTotal));
            }

            int inMemoryPaginationTotal = totalInMemoryPaginationOccasions(insights);
            if (inMemoryPaginationTotal > 0) {
                inMemoryPagination.add(
                        new TreemapEntry().appName(service.artifactId()).size(inMemoryPaginationTotal));
            }
        }

        return new PersistenceDashboardResponse()
                .nPlusOne(nPlusOne)
                .inMemoryPagination(inMemoryPagination)
                .computedAt(Instant.now());
    }

    /**
     * Counts the N + 1 occasions of a service: a lazy-loading target is an N + 1 only when the very same
     * association was lazily loaded more than once ({@code count > 1}). A single lazy load is legitimate and does
     * not qualify. Only the fact that an association is an N + 1 matters, not how many extra queries it triggered,
     * so every qualifying association contributes exactly one.
     */
    private static int totalNPlusOneOccasions(PersistenceInsights insights) {
        return (int) insights.getTransactions().stream()
                .flatMap(transaction -> transaction.getLazyLoadingTargets().stream())
                .filter(lazyLoadingTarget -> lazyLoadingTarget.getCount() > 1)
                .count();
    }

    /**
     * Counts the in-memory pagination occasions of a service. Paginating in memory is a problem the moment it
     * happens, so every paginated query contributes exactly one, regardless of how many times it occurred.
     */
    private static int totalInMemoryPaginationOccasions(PersistenceInsights insights) {
        return (int) insights.getTransactions().stream()
                .flatMap(transaction -> transaction.getInMemoryPagination().keySet().stream())
                .count();
    }
}
