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

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.NullMarked;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.axelixlabs.axelix.master.domain.MemoryUsage;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.repository.InstanceRepository;
import com.axelixlabs.axelix.master.service.InstanceFilters;

/**
 * JDBC-based implementation of {@link InstanceRegistry} that persists instances in a relational database.
 *
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 * @author Sergey Cherkasov
 */
@Service
@NullMarked
@Transactional
public class DatabaseInstanceRegistry implements InstanceRegistry {

    // Technically, mixing the Repositories with JdbcAggregateTemplate abstraction layers is not
    // the brightest idea, but that is a trade-off for not making Instance implement Persistable and stuff.
    private final InstanceRepository instanceRepository;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;
    private final InstanceFilters instanceFilters;

    public DatabaseInstanceRegistry(
            InstanceRepository instanceRepository,
            JdbcAggregateTemplate jdbcAggregateTemplate,
            InstanceFilters instanceFilters) {
        this.instanceRepository = instanceRepository;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
        this.instanceFilters = instanceFilters;
    }

    @Override
    public void register(Instance instance) {
        jdbcAggregateTemplate.upsert(instance);
    }

    @Override
    public void refreshFromHeartbeat(InstanceId instanceId, Instance.InstanceStatus status, MemoryUsage memoryUsage) {
        instanceRepository.refreshInstanceStatus(instanceId.instanceId(), status, memoryUsage.heap(), Instant.now());
    }

    @Override
    public void refreshFromAutoDiscovery(
            InstanceId instanceId, Instance.InstanceStatus status, MemoryUsage memoryUsage) {
        instanceRepository.refreshInstanceStatusWithoutHeartbeat(instanceId.instanceId(), status, memoryUsage.heap());
    }

    @Override
    public void deRegister(InstanceId instanceId) {
        instanceRepository.deleteById(instanceId);
    }

    @Override
    public Optional<Instance> get(InstanceId instanceId) {
        instanceFilters.filter(instanceId);
        return instanceRepository.findById(instanceId);
    }

    @Override
    public List<Instance> getAll() {
        return instanceFilters.filter(instanceRepository.findAll());
    }

    @Override
    public Set<Instance> findByQuery(String query) {
        List<Instance> instances = instanceRepository.findByNameLikeIgnoreCase("%" + query + "%").stream()
                .toList();
        return new HashSet<>(instanceFilters.filter(instances));
    }

    @Override
    public List<Instance> findSiblings(InstanceId instanceId) throws InstanceNotFoundException {
        instanceFilters.filter(instanceId);
        List<Instance> siblings = instanceRepository.findSiblings(instanceId.instanceId());

        // The siblings always include the instance itself, so nothing found means there is no such instance
        if (siblings.isEmpty()) {
            throw new InstanceNotFoundException(instanceId);
        }

        return instanceFilters.filter(siblings).stream()
                .sorted(Comparator.comparing(Instance::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public void truncateAllExcept(List<InstanceId> discoveredNow) {
        Set<String> toBeRetained = new HashSet<>(instanceRepository.findAllSelfRegisteredIds());
        discoveredNow.forEach(instanceId -> toBeRetained.add(instanceId.instanceId()));

        // The SBOMs of the removed instances are removed along with them, by the cascading foreign key
        if (toBeRetained.isEmpty()) {
            instanceRepository.deleteAll();
        } else {
            instanceRepository.deleteAllExcept(toBeRetained);
        }
    }
}
