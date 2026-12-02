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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for {@link CompatibilityWindow}.
 *
 * @author Chandra Sekhar Reddy
 */
class CompatibilityWindowTest {

    @Test // GH-2056
    fun `the window is four minors including the current one`() {
        val since = Version(1, 3, 0)

        assertEquals(false, CompatibilityWindow.hasPassed(Version(1, 3, 0), since))
        assertEquals(false, CompatibilityWindow.hasPassed(Version(1, 5, 7), since))
        assertEquals(true, CompatibilityWindow.hasPassed(Version(1, 6, 0), since))
    }

    @Test // GH-2056
    fun `a greater major passes the window outright`() {
        assertEquals(true, CompatibilityWindow.hasPassed(Version(2, 0, 0), Version(1, 9, 0)))
    }

    @Test // GH-2056
    fun `the same window is used by the contract schemas`() {
        assertEquals(CompatibilityWindow.MINORS, ContractSchema.WINDOW_MINORS)
    }
}
