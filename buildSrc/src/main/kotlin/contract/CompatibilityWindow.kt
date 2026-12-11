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

/**
 * The backward-compatibility window: how long something deprecated in a given version has to be retained
 * before it may, and has to, be removed. Shared by everything that enforces the window, the contract
 * documents as well as the Java sources.
 *
 * @author Chandra Sekhar Reddy
 */
object CompatibilityWindow {

    /** Number of subsequent minor releases covered by the window after the marker release. */
    const val MINORS = 3

    /**
     * Whether the compatibility window opened in the [since] version has passed for the [current] version
     * being built.
     *
     * A greater major passes outright for now: cross-major starters are rejected altogether. That probably
     * will change in the future.
     */
    fun hasPassed(current: Version, since: Version): Boolean =
        current.major > since.major
            || (current.major == since.major
                && current.minor - since.minor > MINORS)

    private val SINCE_FORMAT = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""")

    /**
     * Understands a version a source-level marker (`@Deprecated(since = ...)`, `@RequiredSince(...)`) is
     * spelled with: `major.minor` and `major.minor.patch` are both accepted, nothing else is.
     */
    fun parseSince(since: String): Version? {
        val match = SINCE_FORMAT.matchEntire(since) ?: return null
        val (major, minor, patch) = match.destructured
        return Version(
            major.toIntOrNull() ?: return null,
            minor.toIntOrNull() ?: return null,
            if (patch.isEmpty()) 0 else patch.toIntOrNull() ?: return null)
    }
}
