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

import java.util.List;

import com.axelixlabs.axelix.master.api.external.response.dashboard.SpringPortfolioApplication;
import com.axelixlabs.axelix.master.api.external.response.dashboard.SpringPortfolioResponse;
import com.axelixlabs.axelix.master.domain.ApplicationId;

/**
 * Aggregates the fleet's Spring Boot / Spring Framework version portfolio.
 *
 * @author Nikita Kirillov
 */
public interface SpringPortfolioService {

    /**
     * @return the fleet-wide Spring version portfolio, computed from the given applications
     */
    SpringPortfolioResponse getSpringPortfolio(List<ApplicationId> applications);

    /**
     * Returns the given portfolio applications in name order, using each application's latest snapshot.
     */
    List<SpringPortfolioApplication> getApplications(List<ApplicationId> applications);
}
