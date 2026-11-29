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

import java.util.Map;

import org.jspecify.annotations.NonNull;

import org.springframework.core.io.Resource;

import com.axelixlabs.axelix.master.exception.StateExportException;

/**
 * Interface for customizing or processing heap dump resources.
 *
 * @author Nikita Kirillov
 */
public interface HeapDumpCustomizer {

    /**
     * Customizes the provided original heap dump resource.
     *
     * @param originalHeapDump the raw heap dump
     * @param parameters options supplied for this heap dump
     * @return the processed heap dump resource
     * @throws StateExportException if heap dump customization failed
     */
    @NonNull
    Resource customize(Resource originalHeapDump, Map<String, String> parameters) throws StateExportException;
}
