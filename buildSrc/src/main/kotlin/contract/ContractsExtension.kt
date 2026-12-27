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
package contract

import org.gradle.api.provider.Property

/**
 * Configuration of the 'master-starter-contracts' convention plugin
 *
 * @author Mikhail Polivakha
 */
interface ContractsExtension {

    /**
     * The base package the generated contract classes of this module live in. The feature name
     * of the contract document is appended to it, e.g. a base package of {@code a.b.contract}
     * puts the classes of the 'logger' feature documents into {@code a.b.contract.logger}.
     */
    val modelBasePackage: Property<String>
}
