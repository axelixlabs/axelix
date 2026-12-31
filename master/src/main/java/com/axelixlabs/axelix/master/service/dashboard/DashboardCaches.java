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

import java.time.Duration;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;

import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;

import com.axelixlabs.axelix.master.api.external.contract.LanguagesProfileResponse;
import com.axelixlabs.axelix.master.api.external.contract.PersistenceDashboardResponse;
import com.axelixlabs.axelix.master.api.external.contract.SpringPortfolioResponse;
import com.axelixlabs.axelix.master.api.external.response.dashboard.DependenciesDashboardResponse;

/**
 * Names and construction of the dashboard {@link CacheManager}.
 *
 * <p>One manager holds a separate cache per dashboard. Each cache keeps a single entry: the result rendered on that
 * dashboard.
 *
 * @author Vyacheslav Yanin
 */
public final class DashboardCaches {

    public static final String PERSISTENCE = "persistence";

    public static final String DEPENDENCIES = "dependencies";

    public static final String SPRING_PORTFOLIO = "springPortfolio";

    public static final String LANGUAGES = "languages";

    private static final long MAXIMUM_SIZE = 1;

    private DashboardCaches() {}

    public static CacheManager cacheManager() {
        CaffeineCacheManager cacheManager =
                new CaffeineCacheManager(PERSISTENCE, DEPENDENCIES, SPRING_PORTFOLIO, LANGUAGES);
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(MAXIMUM_SIZE)
                .expireAfter(Expiry.writing(
                        (key, value) -> hasData(value) ? Duration.ofNanos(Long.MAX_VALUE) : Duration.ZERO))
                .executor(Runnable::run));
        return cacheManager;
    }

    private static boolean hasData(Object value) {
        return switch (value) {
            case PersistenceDashboardResponse dashboard ->
                !dashboard.getnPlusOne().isEmpty()
                        || !dashboard.getInMemoryPagination().isEmpty();
            case DependenciesDashboardResponse dashboard -> dashboard.totalApplications() > 0;
            case SpringPortfolioResponse dashboard -> dashboard.getApplicationsTotal() > 0;
            case LanguagesProfileResponse dashboard ->
                dashboard.getApplicationsOnLts() > 0 || dashboard.getApplicationsOnNonLts() > 0;
            default -> true;
        };
    }
}
