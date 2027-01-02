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
package nullability

import contract.Version
import java.nio.file.Path
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * Unit tests for [NullabilityWindowCheck].
 *
 * @author Chandra Sekhar Reddy
 */
class NullabilityWindowCheckTest {

    @TempDir
    lateinit var root: Path

    @ParameterizedTest // GH-2293
    @ValueSource(strings = ["1.3.0", "1.6.0", "1.6.0-SNAPSHOT"])
    fun `an optional property inside the window passes`(current: String) {
        assertEquals(emptyList<String>(), check("type: integer, x-axelix-required-since: 1.3.0", current))
    }

    @Test // GH-2293
    fun `an optional property that outlived the window fails`() {
        assertEquals(
            listOf(
                "sample.yaml: 'Sample.pid' is required since 1.3.0 and the compatibility window has passed "
                    + "for the version being built (1.7.0): make it required and non-null, "
                    + "then remove x-axelix-required-since"),
            check("type: integer, x-axelix-required-since: 1.3.0", "1.7.0"))
    }

    @ParameterizedTest // GH-2293
    @ValueSource(strings = ["1.7.0-SNAPSHOT", "1.7.3", "2.0.0"])
    fun `an optional property after the window fails`(current: String) {
        assertEquals(1, check("type: integer, x-axelix-required-since: 1.3.0", current).size)
    }

    @ParameterizedTest // GH-2293
    @ValueSource(strings = ["type: [integer, 'null']", "oneOf: [{ type: integer }, { type: 'null' }]"])
    fun `a required property that accepts null is judged`(type: String) {
        assertEquals(1, check("$type, x-axelix-required-since: 1.3.0", "1.7.0", required = true).size)
    }

    @ParameterizedTest // GH-2293
    @ValueSource(strings = ["1.3.0", "abc"])
    fun `a required property has nothing to reconsider`(since: String) {
        assertEquals(
            emptyList<String>(),
            check("type: integer, x-axelix-required-since: $since", "9.9.0", required = true))
    }

    @Test // GH-2293
    fun `an optional property without the marker is not judged`() {
        assertEquals(emptyList<String>(), check("type: integer", "9.9.0"))
    }

    @Test // GH-2293
    fun `an invalid version of an property is reported`() {
        assertEquals(
            listOf(
                "sample.yaml: x-axelix-required-since value 'abc' of 'Sample.pid' is not a valid Axelix version: "
                    + "expected 'major.minor' or 'major.minor.patch', for example '1.3'"),
            check("type: integer, x-axelix-required-since: abc", "1.3.0"))
    }

    @Test // GH-2293
    fun `a version of an property without the patch has to be quoted`() {
        assertEquals(
            listOf("sample.yaml: x-axelix-required-since of 'Sample.pid' is not a string: the version has to be quoted"),
            check("type: integer, x-axelix-required-since: 1.10", "1.10.0"))
        assertEquals(
            emptyList<String>(), check("type: integer, x-axelix-required-since: '1.10'", "1.10.0"))
    }

    private fun check(property: String, current: String, required: Boolean = false): List<String> {
        val document = root.resolve("sample.yaml")
        document.toFile().writeText(
            """
            components:
              schemas:
                Sample:
                  type: object
                  required: [${if (required) "pid" else ""}]
                  properties:
                    pid: { $property }
            """.trimIndent())
        return NullabilityWindowCheck.check(listOf(document), root, Version.parse(current)!!)
    }
}
