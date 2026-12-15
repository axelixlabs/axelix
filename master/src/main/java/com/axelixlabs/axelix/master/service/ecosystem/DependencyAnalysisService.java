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

import com.axelixlabs.axelix.master.api.external.response.dashboard.DependenciesDashboardResponse;
import com.axelixlabs.axelix.master.api.external.response.dashboard.DependencyApplicationsResponse;
import com.axelixlabs.axelix.master.api.external.response.dashboard.DependencyLibrariesResponse;
import com.axelixlabs.axelix.master.api.external.response.dependencies.DependencyAnalysisResponse;
import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.ecosystem.projects.SupportStatus;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;
import com.axelixlabs.axelix.master.exception.InstanceNotFoundException;
import com.axelixlabs.axelix.master.exception.SbomNotAvailableException;
import com.axelixlabs.axelix.master.service.transport.BadRequestException;

/**
 * Keeps and analyzes the runtime dependency SBOMs of the managed applications.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
public interface DependencyAnalysisService {

    /**
     * @param instanceId the instance to analyze
     *
     * @return the dependency analysis of the instance
     *
     * @throws InstanceNotFoundException when the instance is not known to this Axelix Master
     * @throws SbomNotAvailableException when the instance serves no SBOM, i.e. the application was built without an
     *                                   Axelix build plugin
     */
    DependencyAnalysisResponse analyzeFor(InstanceId instanceId);

    /**
     * Retrieves the raw CycloneDX SBOM of the given instance.
     *
     * @param instanceId the instance whose SBOM to retrieve
     * @return the raw CycloneDX SBOM bytes
     * @throws InstanceNotFoundException when the instance is not known to this Axelix Master
     * @throws SbomNotAvailableException when the instance serves no SBOM
     */
    byte[] getRawSbomFor(InstanceId instanceId);

    /**
     * Replaces the dependency SBOM of the given instance and of its application.
     *
     * @param instance the instance that reported the SBOM
     * @param sbom     the SBOM exactly as the Axelix build plugins generated it
     */
    void store(Instance instance, String sbom);

    /**
     * Returns the dependency health dashboard for the given applications.
     */
    DependenciesDashboardResponse getDashboard(List<ApplicationId> applications);

    /**
     * @param query which page of the libraries to return, and how to filter them
     *
     * @return the requested page of the libraries used across every application that reported its SBOM, the ones
     *         in a status other than {@link SupportStatus#ACTIVE} first, then the most widely used first
     *
     * @throws BadRequestException when the page is negative or the size is not between 1 and 100
     */
    DependencyLibrariesResponse getLibraries(DependencyLibrariesQuery query, List<ApplicationId> applications);

    /** Returns one row per matching application, sorted by group and artifact before pagination. */
    DependencyApplicationsResponse getApplications(DependencyApplicationsQuery query, List<ApplicationId> applications);
}
