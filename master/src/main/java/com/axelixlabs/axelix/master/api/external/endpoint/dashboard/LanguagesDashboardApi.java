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
import com.axelixlabs.axelix.master.api.external.response.dashboard.LanguageApplication;
import com.axelixlabs.axelix.master.api.external.response.dashboard.LanguagesProfileResponse;
import com.axelixlabs.axelix.master.service.dashboard.DashboardService;
import com.axelixlabs.axelix.master.service.ecosystem.LanguagesProfileService;

/**
 * API for the languages dashboard.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 * @author Vyacheslav Yanin
 */
@ExternalApiRestController
public class LanguagesDashboardApi {

    private final DashboardService dashboardService;
    private final LanguagesProfileService languagesProfileService;

    public LanguagesDashboardApi(DashboardService dashboardService, LanguagesProfileService languagesProfileService) {
        this.dashboardService = dashboardService;
        this.languagesProfileService = languagesProfileService;
    }

    /**
     * Retrieve the fleet-wide languages profile: Java releases, JDK builds and Kotlin adoption across the ecosystem.
     */
    @GetMapping(path = ApiPaths.DashboardApi.LANGUAGES)
    public LanguagesProfileResponse getLanguagesProfile() {
        return dashboardService.getLanguagesProfile();
    }

    /** Returns the services and the OSS support status of their JDK releases. */
    @GetMapping(path = ApiPaths.DashboardApi.LANGUAGES_APPLICATIONS)
    public List<LanguageApplication> getLanguageApplications() {
        return languagesProfileService.getApplications();
    }
}
