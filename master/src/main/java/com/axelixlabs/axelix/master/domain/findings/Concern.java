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
package com.axelixlabs.axelix.master.domain.findings;

/**
 * The primary concern addressed by a {@link AxelixFinding}.
 *
 * @author Mikhvail Polivakha
 */
public enum Concern {

    /**
     * This finding undermines the security of the application to some degree.
     */
    SECURITY,

    /**
     * This finding undermines the performance of the application to some degree.
     */
    PERFORMANCE,

    /**
     * This finding may lead to bugs in the future.
     */
    RELIABILITY
}
