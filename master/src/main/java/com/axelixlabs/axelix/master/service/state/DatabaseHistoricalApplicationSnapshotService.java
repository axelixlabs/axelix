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
package com.axelixlabs.axelix.master.service.state;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.axelixlabs.axelix.common.contract.metadata.BasicRegistrationMetadata;
import com.axelixlabs.axelix.common.contract.metadata.PersistenceInsights;
import com.axelixlabs.axelix.common.contract.metadata.TransactionAggregatedProfile;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot.SnapshotId;
import com.axelixlabs.axelix.master.domain.Insights;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.ApplicationLanguages;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.ApplicationPlatformVersions;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.LatestStarterVersion;
import com.axelixlabs.axelix.master.repository.HistoricalApplicationSnapshotRepository.ServicePersistenceInsights;
import com.axelixlabs.axelix.master.service.InstanceFilters;
import com.axelixlabs.axelix.master.service.convert.HistoricalApplicationSnapshotConverter;

/**
 * Service for operating over the {@link HistoricalApplicationSnapshot}.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
// TODO: Extract an interface
@Service
public class DatabaseHistoricalApplicationSnapshotService {

    private final HistoricalApplicationSnapshotConverter converter;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;
    private final HistoricalApplicationSnapshotRepository repository;
    private final InstanceFilters instanceFilters;

    public DatabaseHistoricalApplicationSnapshotService(
            HistoricalApplicationSnapshotConverter converter,
            JdbcAggregateTemplate jdbcAggregateTemplate,
            HistoricalApplicationSnapshotRepository repository,
            InstanceFilters instanceFilters) {
        this.converter = converter;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
        this.repository = repository;
        this.instanceFilters = instanceFilters;
    }

    /**
     * Returns applications with stored snapshots or dependencies.
     */
    @Transactional(readOnly = true)
    public List<ApplicationId> getApplications() {
        return repository.findApplications();
    }

    /**
     * Returns the latest language information for the given applications.
     */
    @Transactional(readOnly = true)
    public List<ApplicationLanguages> getLanguages(List<ApplicationId> applications) {
        return applications.isEmpty() ? List.of() : repository.findLatestLanguagesPerService(coordinates(applications));
    }

    /**
     * Returns the latest Spring platform versions for the given applications.
     */
    @Transactional(readOnly = true)
    public List<ApplicationPlatformVersions> getPlatformVersions(List<ApplicationId> applications) {
        return applications.isEmpty()
                ? List.of()
                : repository.findLatestPlatformVersionsPerService(coordinates(applications));
    }

    /**
     * Returns the latest persistence insights for the given applications.
     */
    @Transactional(readOnly = true)
    public List<ServicePersistenceInsights> getPersistenceInsights(List<ApplicationId> applications) {
        return applications.isEmpty()
                ? List.of()
                : repository.findLatestPersistenceInsightsPerService(coordinates(applications));
    }

    /**
     * Returns the latest starter versions observed since the date for the given applications.
     */
    @Transactional(readOnly = true)
    public List<LatestStarterVersion> getStarterVersionsSince(LocalDate since, List<ApplicationId> applications) {
        return applications.isEmpty()
                ? List.of()
                : repository.findLatestStarterVersionsSince(since, coordinates(applications));
    }

    @Transactional(readOnly = true)
    public HistoricalApplicationSnapshot getCurrentRecord(ApplicationId applicationId) {
        instanceFilters.filter(applicationId);
        return repository.findLatestApplicationSnapshot(applicationId.groupId(), applicationId.artifactId());
    }

    @Transactional(readOnly = true)
    public @Nullable PersistenceInsights getLatestPersistenceInsights(InstanceId instanceId) {
        instanceFilters.filter(instanceId);
        return repository.findLatestPersistenceInsightsForInstance(instanceId.instanceId());
    }

    /**
     * {@code metadata} is expected to already carry a valid starter version.
     */
    @Transactional
    public void reloadCurrentState(BasicRegistrationMetadata metadata) {
        HistoricalApplicationSnapshot applicationSnapshot = converter.currentSnapshot(metadata);

        jdbcAggregateTemplate.upsert(applicationSnapshot);
    }

    /**
     * Replaces the transactions inside the current snapshot of the given application, keeping everything
     * else as it was reported during the latest registration.
     */
    @Transactional
    public void reloadTransactions(ApplicationId applicationId, List<TransactionAggregatedProfile> transactions) {
        HistoricalApplicationSnapshot latest =
                repository.findLatestApplicationSnapshot(applicationId.groupId(), applicationId.artifactId());

        if (latest == null) {
            return;
        }

        Insights insights = latest.insights();
        PersistenceInsights persistenceInsights = new PersistenceInsights()
                .transactions(transactions)
                .entitiesMap(insights.persistenceInsights().getEntitiesMap())
                .jpaRepositories(insights.persistenceInsights().getJpaRepositories());

        jdbcAggregateTemplate.upsert(new HistoricalApplicationSnapshot(
                new SnapshotId(applicationId.groupId(), applicationId.artifactId(), LocalDate.now(ZoneOffset.UTC)),
                new Insights(insights.hotSpot(), insights.springFramework(), persistenceInsights),
                latest.versions()));
    }

    /**
     * Every entry in {@code metadata} is expected to already carry a valid starter version.
     */
    @Transactional
    public void reloadCurrentStateBulk(Collection<BasicRegistrationMetadata> metadata) {
        // TODO:
        //  The incoming metadata array can generally be quite large (up to a couple of thousand of instances).
        //  By mapping inside the transaction in the loop, we're effectively elongating the transaction unnecessarily
        //  which is generally a bad practise.
        Set<HistoricalApplicationSnapshot> snapshots =
                metadata.stream().map(converter::currentSnapshot).collect(Collectors.toSet());

        jdbcAggregateTemplate.deleteAllById(
                snapshots.stream()
                        .map(HistoricalApplicationSnapshot::snapshotId)
                        .toList(),
                HistoricalApplicationSnapshot.class);

        jdbcAggregateTemplate.insertAll(snapshots);
    }

    private static List<Object[]> coordinates(List<ApplicationId> applications) {
        return applications.stream()
                .map(id -> new Object[] {id.groupId(), id.artifactId()})
                .toList();
    }
}
