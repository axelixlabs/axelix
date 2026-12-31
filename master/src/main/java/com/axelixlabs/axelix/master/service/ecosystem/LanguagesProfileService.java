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

import com.axelixlabs.axelix.master.api.external.contract.JavaPortfolioApplication;
import com.axelixlabs.axelix.master.api.external.contract.JavaPortfolioResponse;
import com.axelixlabs.axelix.master.domain.ApplicationId;

/**
 * Aggregates the {@link JavaPortfolioResponse Java Portfolio} across the given applications.
 *
 * @author Mikhail Polivakha
 * @author Nikita Kirillov
 */
public interface LanguagesProfileService {

    /**
     * @return Java releases and JDK builds per application and, when present, Kotlin adoption across the estate.
     */
    JavaPortfolioResponse getLanguagesProfile(List<ApplicationId> applications);

    /** Returns the given services ordered by group and artifact id. */
    List<JavaPortfolioApplication> getApplications(List<ApplicationId> applications);
}
