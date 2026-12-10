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

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;

import com.axelixlabs.axelix.master.api.external.ApiPaths;
import com.axelixlabs.axelix.master.api.external.ExternalApiRestController;
import com.axelixlabs.axelix.master.api.external.response.dashboard.SpringPortfolioApplication;
import com.axelixlabs.axelix.master.api.external.response.dashboard.SpringPortfolioResponse;
import com.axelixlabs.axelix.master.service.dashboard.DashboardService;
import com.axelixlabs.axelix.master.service.ecosystem.SpringPortfolioService;

/**
 * API for the Spring portfolio dashboard.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 * @author Vyacheslav Yanin
 */
@ExternalApiRestController
public class SpringPortfolioDashboardApi {

    private final DashboardService dashboardService;
    private final SpringPortfolioService springPortfolioService;

    public SpringPortfolioDashboardApi(
            DashboardService dashboardService, SpringPortfolioService springPortfolioService) {
        this.dashboardService = dashboardService;
        this.springPortfolioService = springPortfolioService;
    }

    /**
     * Retrieve the fleet-wide Spring Boot / Spring Framework version portfolio.
     */
    @GetMapping(path = ApiPaths.DashboardApi.SPRING_PORTFOLIO)
    public SpringPortfolioResponse getSpringPortfolio() {
        return dashboardService.getSpringPortfolio();
    }

    /**
     * Retrieve the Spring release lines and OSS support status of every portfolio application.
     */
    @GetMapping(path = ApiPaths.DashboardApi.SPRING_PORTFOLIO_APPLICATIONS)
    public List<SpringPortfolioApplication> getSpringPortfolioApplications() {
        return springPortfolioService.getApplications();
    }
}
