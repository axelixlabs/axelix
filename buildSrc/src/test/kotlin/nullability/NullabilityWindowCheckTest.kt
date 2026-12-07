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
import org.junit.jupiter.api.Assertions.assertTrue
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

    @Test // GH-1691
    fun `a nullable inside the window passes`() {
        assertEquals(emptyList<String>(), check(field("@RequiredSince(\"1.3.0\") @Nullable"), "1.6.0"))
    }

    @Test // GH-1691
    fun `a nullable required in the current release passes`() {
        assertEquals(emptyList<String>(), check(field("@RequiredSince(\"1.3.0\") @Nullable"), "1.3.0"))
    }

    @Test // GH-1691
    fun `a nullable that outlived the window fails`() {
        val problems = check(field("@RequiredSince(\"1.3.0\") @Nullable"), "1.7.0")

        assertEquals(
            listOf(
                "Sample.java:3: 'pid' is required since 1.3.0 and the compatibility window has passed "
                    + "for the version being built (1.7.0): remove @Nullable and @RequiredSince"),
            problems)
    }

    @Test // GH-1691
    fun `a snapshot is judged by its minor`() {
        assertEquals(1, check(field("@RequiredSince(\"1.3.0\") @Nullable"), "1.7.0-SNAPSHOT").size)
        assertEquals(emptyList<String>(), check(field("@RequiredSince(\"1.3.0\") @Nullable"), "1.6.0-SNAPSHOT"))
    }

    @Test // GH-1691
    fun `a next major ends the window`() {
        assertEquals(1, check(field("@RequiredSince(\"1.3.0\") @Nullable"), "2.0.0").size)
    }

    @Test // GH-1691
    fun `the value spelled out and the named value are the same`() {
        assertEquals(1, check(field("@RequiredSince(value = \"1.3.0\") @Nullable"), "1.7.0").size)
        assertEquals(1, check(field("@RequiredSince(\"1.3\") @Nullable"), "1.7.0").size)
    }

    @Test // GH-1691
    fun `a required since without a nullable has nothing to reconsider`() {
        assertEquals(emptyList<String>(), check(field("@RequiredSince(\"1.3.0\")"), "9.9.0"))
    }

    @ParameterizedTest // GH-1691
    @ValueSource(strings = ["SINCE", "\"abc\"", "\"1.\" + \"3.0\""])
    fun `a required since without a nullable is not validated either`(since: String) {
        assertEquals(emptyList<String>(), check(field("@RequiredSince($since)"), "9.9.0"))
    }

    @Test // GH-1691
    fun `a nullable element of an array does not make the field nullable`() {
        val source = "class Sample {\n    @RequiredSince(\"1.3.0\") private @Nullable String[] names;\n}\n"

        assertEquals(emptyList<String>(), check(source, "9.9.0"))
    }

    @Test // GH-1691
    fun `a nullable array is judged`() {
        val source = "class Sample {\n    @RequiredSince(\"1.3.0\") private String @Nullable [] names;\n}\n"

        assertEquals(1, check(source, "1.7.0").size)
    }

    @Test // GH-1691
    fun `a nullable without a required since is not judged`() {
        assertEquals(emptyList<String>(), check(field("@Nullable"), "9.9.0"))
    }

    @Test // GH-1691
    fun `qualified annotations are judged too`() {
        val problems = check(
            field("@com.axelixlabs.axelix.master.api.external.RequiredSince(\"1.3.0\") @org.jspecify.annotations.Nullable"),
            "1.7.0")

        assertEquals(1, problems.size)
    }

    @Test // GH-1691
    fun `a nullable between the modifiers is judged`() {
        val source = "class Sample {\n    @RequiredSince(\"1.3.0\")\n    private @Nullable Long pid;\n}\n"

        assertEquals(1, check(source, "1.7.0").size)
    }

    @Test // GH-1691
    fun `record components are judged and reported at the marker line`() {
        val source = """
            record Sample(
                    String name,
                    @RequiredSince(value = "1.3.0") @Nullable Long pid,
                    @RequiredSince(value = "1.6.0") @Nullable String processUser) {}
        """.trimIndent()

        val problems = check(source, "1.7.0")

        assertEquals(1, problems.size)
        assertTrue(problems.single().startsWith("Sample.java:3: 'pid' "), problems.single())
    }

    @Test // GH-1691
    fun `every violation is reported`() {
        val source = """
            class Sample {
                @RequiredSince("1.0.0") @Nullable Long first;
                @RequiredSince("1.1.0") @Nullable Long second;
            }
        """.trimIndent()

        assertEquals(2, check(source, "1.7.0").size)
    }

    @ParameterizedTest // GH-1691
    @ValueSource(strings = ["abc", "1", "1.x", "1.3.0.1", "v1.3", " 1.3", "1.3-SNAPSHOT", "", "99999999999.1"])
    fun `a version that is not a version fails`(since: String) {
        val problems = check(field("@RequiredSince(\"$since\") @Nullable"), "1.4.0")

        assertEquals(
            listOf(
                "Sample.java:3: @RequiredSince value '$since' of 'pid' is not a valid Axelix version: "
                    + "expected 'major.minor' or 'major.minor.patch', for example '1.3'"),
            problems)
    }

    @ParameterizedTest // GH-1691
    @ValueSource(strings = ["SINCE", "\"1.\" + \"3.0\"", "(\"1.3.0\")"])
    fun `a version that is not a literal fails`(since: String) {
        val problems = check(field("@RequiredSince($since) @Nullable"), "1.4.0")

        assertEquals(
            listOf(
                "Sample.java:3: @RequiredSince of 'pid' is not a string literal: the version has to be "
                    + "spelled out for it to be checked"),
            problems)
    }

    @Test // GH-1691
    fun `an annotation in a comment or in a string is not judged`() {
        val source = """
            /** @RequiredSince("1.0.0") @Nullable Long pid */
            class Sample {
                // @RequiredSince("1.0.0") @Nullable Long pid;
                private static final String TEXT = "@RequiredSince(\"1.0.0\") @Nullable Long pid";
            }
        """.trimIndent()

        assertEquals(emptyList<String>(), check(source, "9.9.0"))
    }

    @Test // GH-1691
    fun `invalid Java source produces a parser diagnostic`() {
        val problems = check("class Sample {", "1.7.0")

        assertEquals(1, problems.size)
        assertTrue(problems.single().contains("Sample.java:1:"))
    }

    private fun field(annotations: String): String =
        "class Sample {\n\n    $annotations Long pid;\n}\n"

    private fun check(source: String, currentVersion: String): List<String> {
        val file = root.resolve("Sample.java")
        file.toFile().writeText(source)
        return NullabilityWindowCheck.check(listOf(file), root, Version.parse(currentVersion)!!)
    }
}
