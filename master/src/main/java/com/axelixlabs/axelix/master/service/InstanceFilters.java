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
package com.axelixlabs.axelix.master.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;

/**
 * Applies additional filters to instances and applications.
 *
 * @author Nikita Kirillov
 */
@Component
public class InstanceFilters {

    private final List<AdditionalInstanceFilter> filters;

    public InstanceFilters(List<AdditionalInstanceFilter> filters) {
        this.filters = filters;
    }

    /**
     * Returns instances retained by all configured filters.
     */
    public List<Instance> filter(List<Instance> instances) {
        for (AdditionalInstanceFilter filter : filters) {
            instances = filter.filter(instances);
        }
        return instances;
    }

    /**
     * Applies the configured filters to the instance.
     */
    public void filter(InstanceId instanceId) {
        filters.forEach(filter -> filter.filter(instanceId));
    }

    /**
     * Applies the configured filters to the application.
     */
    public void filter(ApplicationId applicationId) {
        filters.forEach(filter -> filter.filter(applicationId));
    }

    /**
     * Returns applications retained by all enabled filters.
     */
    public List<ApplicationId> filterApplications(List<ApplicationId> applications) {
        for (AdditionalInstanceFilter filter : filters) {
            if (filter.isFilteringEnabled()) {
                applications = filter.filterApplications(applications);
            }
        }
        return applications;
    }

    /**
     * Whether any additional filtering is enabled for the current invocation.
     */
    public boolean isFilteringEnabled() {
        return filters.stream().anyMatch(AdditionalInstanceFilter::isFilteringEnabled);
    }
}
