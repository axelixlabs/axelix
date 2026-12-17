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

import com.axelixlabs.axelix.master.domain.ApplicationId;
import com.axelixlabs.axelix.master.domain.instance.Instance;
import com.axelixlabs.axelix.master.domain.instance.InstanceId;

/**
 * Additional filtering of managed instances and applications.
 *
 * @author Nikita Kirillov
 */
public interface AdditionalInstanceFilter {

    /**
     * Returns the instances retained by this filter.
     */
    List<Instance> filter(List<Instance> instances);

    /**
     * Rejects the operation if the instance is excluded by this filter.
     */
    void filter(InstanceId instanceId);

    /**
     * Returns the applications retained by this filter.
     */
    List<ApplicationId> filterApplications(List<ApplicationId> applications);

    /**
     * Rejects the operation if the application is excluded by this filter.
     */
    void filter(ApplicationId applicationId);

    /**
     * Whether filtering is enabled for the current invocation.
     */
    boolean isFilteringEnabled();
}
