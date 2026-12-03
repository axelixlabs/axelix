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
package deprecation

import contract.Version
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * Unit tests for {@link DeprecationWindowCheck}.
 *
 * @author Chandra Sekhar Reddy
 */
class DeprecationWindowCheckTest {

    @Test // GH-2056
    fun `code deprecated in the last allowed minor passes`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = true, since = \"1.3\""), "1.6.0"))
    }

    @Test // GH-2056
    fun `code deprecated in the current minor passes`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = true, since = \"1.3\""), "1.3.0"))
    }

    @Test // GH-2056
    fun `code retained in the first failing minor fails`() {
        val problems = check(method("forRemoval = true, since = \"1.3\""), "1.7.0")

        assertEquals(
            listOf(
                "Sample.java:2: 'public void legacy()' has been deprecated for removal since 1.3 and the "
                    + "compatibility window has passed for the version being built (1.7.0): remove it"),
            problems)
    }

    @Test // GH-2056
    fun `a snapshot of the first failing minor fails`() {
        assertEquals(1, check(method("forRemoval = true, since = \"1.3\""), "1.7.0-SNAPSHOT").size)
    }

    @Test // GH-2056
    fun `a snapshot of the last allowed minor passes`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = true, since = \"1.3\""), "1.6.0-SNAPSHOT"))
    }

    @Test // GH-2056
    fun `a patch release is judged by its minor`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = true, since = \"1.3\""), "1.6.9"))
        assertEquals(1, check(method("forRemoval = true, since = \"1.3\""), "1.7.3").size)
    }

    @Test // GH-2056
    fun `a version with the patch is understood`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = true, since = \"1.3.0\""), "1.6.0"))
        assertEquals(1, check(method("forRemoval = true, since = \"1.3.0\""), "1.7.0").size)
    }

    @Test // GH-2056
    fun `code deprecated in a previous major fails in the next one`() {
        assertEquals(1, check(method("forRemoval = true, since = \"1.3\""), "2.0.0").size)
    }

    @Test // GH-2056
    fun `code deprecated in a major passes in the first release of it`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = true, since = \"2.0\""), "2.0.0"))
    }

    @ParameterizedTest // GH-2056
    @ValueSource(strings = ["abc", "1", "1.x", "1.3.0.1", "v1.3", " 1.3", "1.3-SNAPSHOT", "1.3.", "99999999999.1"])
    fun `a since that is not a version fails`(since: String) {
        val problems = check(method("forRemoval = true, since = \"$since\""), "1.4.0")

        assertEquals(
            listOf(
                "Sample.java:2: 'public void legacy()' is marked for removal, but its 'since' value '$since' is not "
                    + "a valid Axelix version: expected 'major.minor' or 'major.minor.patch', for example '1.3'"),
            problems)
    }

    @Test // GH-2056
    fun `a since that is not a literal fails`() {
        val problems = check(method("forRemoval = true, since = SINCE"), "1.4.0")

        assertEquals(
            listOf(
                "Sample.java:2: 'public void legacy()' is marked for removal, but its 'since' is not a string "
                    + "literal: the version has to be spelled out for it to be checked"),
            problems)
    }

    @Test // GH-2056
    fun `a removal deprecation without a since has no window to be judged by`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = true"), "9.9.0"))
    }

    @ParameterizedTest // GH-2056
    @ValueSource(strings = ["", " ", "   "])
    fun `a blank since fails`(since: String) {
        val problems = check(method("forRemoval = true, since = \"$since\""), "1.4.0")

        assertEquals(1, problems.size)
        assertTrue(problems[0].contains("its 'since' value '$since' is not a valid Axelix version"), problems[0])
    }

    @Test // GH-2056
    fun `an attribute name inside a string literal is not taken for an attribute`() {
        assertEquals(emptyList<String>(), check(method("since = \"forRemoval = true\""), "9.9.0"))
        assertEquals(emptyList<String>(), check(method("forRemoval = false, since = \"forRemoval = true\""), "9.9.0"))
        assertEquals(emptyList<String>(), check(method("forRemoval = true, other = \"since = \\\"1.0\\\"\""), "9.9.0"))
    }

    @Test // GH-2056
    fun `the since of the attribute is the one that is judged`() {
        val problems = check(method("other = \"since = \\\"abc\\\"\", forRemoval = true, since = \"1.3\""), "1.7.0")

        assertEquals(1, problems.size)
        assertTrue(problems[0].contains("has been deprecated for removal since 1.3 "), problems[0])
    }

    @ParameterizedTest // GH-2056
    @ValueSource(strings = ["true && false", "(true)", "!false", "REMOVE"])
    fun `a forRemoval that is not a boolean literal fails`(forRemoval: String) {
        val problems = check(method("forRemoval = $forRemoval, since = \"1.0\""), "9.9.0")

        assertEquals(
            listOf(
                "Sample.java:2: 'public void legacy()' has a 'forRemoval' that is not a boolean literal: the value "
                    + "has to be spelled out for it to be checked"),
            problems)
    }

    @Test // GH-2056
    fun `a forRemoval that is not a literal is not judged without a since`() {
        assertEquals(emptyList<String>(), check(method("forRemoval = REMOVE"), "9.9.0"))
    }

    @ParameterizedTest // GH-2056
    @ValueSource(strings = ["\"\" + \"1.0\"", "\"1.\" + \"0\"", "\"1.0\" + \"\"", "(\"1.0\")", "SINCE + \"\""])
    fun `a since that is only a part of the value fails`(since: String) {
        val problems = check(method("forRemoval = true, since = $since"), "9.9.0")

        assertEquals(
            listOf(
                "Sample.java:2: 'public void legacy()' is marked for removal, but its 'since' is not a string "
                    + "literal: the version has to be spelled out for it to be checked"),
            problems)
    }

    @Test // GH-2056
    fun `a comma inside a literal or a nested expression does not split the attributes`() {
        assertEquals(1, check(method("other = \"a, b\", forRemoval = true, since = \"1.3\""), "1.7.0").size)
        assertEquals(1, check(method("other = {1, 2}, forRemoval = true, since = \"1.3\""), "1.7.0").size)
        assertEquals(1, check(method("other = f(1, 2), forRemoval = true, since = \"1.3\""), "1.7.0").size)
    }

    @Test // GH-2056
    fun `an ordinary deprecation is not judged`() {
        val deprecations = listOf(
            "", "since = \"1.0\"", "forRemoval = false, since = \"1.0\"", "forRemoval=false,since=\"1.0\"")

        deprecations.forEach { arguments ->
            assertEquals(emptyList<String>(), check(method(arguments), "9.9.0"), "@Deprecated($arguments)")
        }
        assertEquals(
            emptyList<String>(),
            check("public class Sample {\n    @Deprecated\n    public void legacy() {\n    }\n}\n", "9.9.0"))
    }

    @Test // GH-2056
    fun `a line comment ends at a CR as well`() {
        val source = "// header\rclass Sample {\r@Deprecated(forRemoval = true, since = \"1.3\")\rvoid legacy() {}\r}"

        assertEquals(1, check(source, "1.7.0").size)
    }

    @Test // GH-2056
    fun `a string literal ends at a CR as well`() {
        val source = "class Sample {\r'\r@Deprecated(forRemoval = true, since = \"1.3\")\rvoid legacy() {}\r}"

        assertEquals(1, check(source, "1.7.0").size)
    }

    @Test // GH-2056
    fun `the line is counted for every kind of a line break`() {
        val declaration = "@Deprecated(forRemoval = true, since = \"1.3\")\nvoid legacy() {}"

        for (lineBreak in listOf("\n", "\r", "\r\n")) {
            val source = "class Sample {$lineBreak$lineBreak${declaration.replace("\n", lineBreak)}$lineBreak}"

            val problems = check(source, "1.7.0")

            assertEquals(1, problems.size, "line break: ${lineBreak.length}")
            assertTrue(problems[0].startsWith("Sample.java:3: "), problems[0])
        }
    }

    @Test // GH-2056
    fun `the order of the attributes does not matter`() {
        assertEquals(1, check(method("since = \"1.3\", forRemoval = true"), "1.7.0").size)
        assertEquals(1, check(method("since=\"1.3\",forRemoval=true"), "1.7.0").size)
    }

    @Test // GH-2056
    fun `the fully qualified annotation is judged too`() {
        val source = """
            public class Sample {
                @java.lang.Deprecated(forRemoval = true, since = "1.3")
                public void legacy() {
                }
            }
        """.trimIndent()

        assertEquals(1, check(source, "1.7.0").size)
    }

    @Test // GH-2056
    fun `an annotation spread over several lines is judged`() {
        val source = """
            public class Sample {
                @Deprecated(
                    forRemoval = true,
                    since = "1.3")
                public void legacy() {
                }
            }
        """.trimIndent()

        val problems = check(source, "1.7.0")

        assertEquals(1, problems.size)
        assertTrue(problems[0].startsWith("Sample.java:2: 'public void legacy()' "), problems[0])
    }

    @Test // GH-2056
    fun `an annotation in a comment or in a string is not judged`() {
        val source = """
            /**
             * Replaces {@code @Deprecated(forRemoval = true, since = "1.0")} and
             * @Deprecated(forRemoval = true, since = "1.0")
             */
            public class Sample {

                // @Deprecated(forRemoval = true, since = "1.0")
                /* @Deprecated(forRemoval = true, since = "1.0") */
                private static final String ANNOTATION = "@Deprecated(forRemoval = true, since = \"1.0\")";

                private static final String BLOCK = ""${'"'}
                    @Deprecated(forRemoval = true, since = "1.0")
                    ""${'"'};

                private static final char QUOTE = '"';
            }
        """.trimIndent()

        assertEquals(emptyList<String>(), check(source, "9.9.0"))
    }

    @Test // GH-2056
    fun `the declaration is identified`() {
        val source = """
            @Deprecated(forRemoval = true, since = "1.0")
            public class Sample {

                @Deprecated(forRemoval = true, since = "1.0")
                private int count = 1;

                @Deprecated(forRemoval = true, since = "1.0")
                @SuppressWarnings("unchecked")
                public <T> Map<String, T> find(String key,
                                               int limit) {
                    return null;
                }

                @Deprecated(forRemoval = true, since = "1.0")
                Sample() {
                }

                enum Kind {
                    @Deprecated(forRemoval = true, since = "1.0")
                    OLD,
                    NEW
                }
            }
        """.trimIndent()

        val problems = check(source, "9.9.0")

        assertEquals(
            listOf(
                "Sample.java:1: 'public class Sample'",
                "Sample.java:4: 'private int count'",
                "Sample.java:7: 'public <T> Map<String, T> find(String key, int limit)'",
                "Sample.java:14: 'Sample()'",
                "Sample.java:19: 'OLD'"),
            problems.map { problem -> problem.substringBefore(" has been deprecated") })
    }

    @Test // GH-2056
    fun `every violation of a file is reported`() {
        val source = """
            public class Sample {

                @Deprecated(forRemoval = true, since = "1.0")
                public void first() {
                }

                @Deprecated(forRemoval = true, since = "1.5")
                public void retained() {
                }

                @Deprecated(forRemoval = true, since = "1.1")
                public void second() {
                }
            }
        """.trimIndent()

        val problems = check(source, "1.5.0")

        assertEquals(
            listOf("Sample.java:3: 'public void first()'", "Sample.java:11: 'public void second()'"),
            problems.map { problem -> problem.substringBefore(" has been deprecated") })
    }

    private fun method(arguments: String): String =
        "public class Sample {\n    @Deprecated($arguments)\n    public void legacy() {\n    }\n}\n"

    private fun check(source: String, currentVersion: String): List<String> =
        DeprecationWindowCheck.check("Sample.java", source, Version.parse(currentVersion)!!)
}
