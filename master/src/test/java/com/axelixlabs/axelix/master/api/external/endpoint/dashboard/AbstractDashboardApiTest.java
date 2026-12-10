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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import com.axelixlabs.axelix.master.domain.ApplicationDependencies;
import com.axelixlabs.axelix.master.domain.HistoricalApplicationSnapshot;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.service.dashboard.DashboardRefreshScheduler;
import com.axelixlabs.axelix.master.utils.RestTestClientBuilder;
import com.axelixlabs.axelix.master.utils.auth.AbstractProtectedEndpointTest;

/**
 * Shared database and cache setup for dashboard integration tests.
 *
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
abstract class AbstractDashboardApiTest extends AbstractProtectedEndpointTest {

    @Autowired
    RestTestClientBuilder restClient;

    @Autowired
    JdbcAggregateTemplate jdbcAggregateTemplate;

    @Autowired
    DashboardRefreshScheduler scheduler;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void prepare() {
        for (String name : cacheManager.getCacheNames()) {
            var cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }

        clearDashboardData();
    }

    @AfterEach
    void clearDashboardData() {
        jdbcAggregateTemplate.deleteAll(Instance.class);
        jdbcAggregateTemplate.deleteAll(HistoricalApplicationSnapshot.class);
        jdbcAggregateTemplate.deleteAll(ApplicationDependencies.class);
    }
}
