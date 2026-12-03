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

import contract.CompatibilityWindow
import contract.Version

/**
 * Checks the Java code that is deprecated for removal against the backward-compatibility window.
 *
 * Code deprecated with `@Deprecated(forRemoval = true, since = "1.3")` is retained solely for the backward
 * compatibility, so there is a clear agenda on when it goes away: once the [CompatibilityWindow] has passed for
 * the version being built. This check fails for such code that outlived the window, and for a `since` that
 * cannot be understood as an Axelix version.
 *
 * A `forRemoval = true` deprecation without a `since` is not a compatibility deprecation: there is no window
 * opened for it, so there is nothing to check it against. An empty `since` is not the same as a missing one: it
 * is spelled out, and it is not a version, so it fails like any other `since` that is not a version.
 *
 * @author Chandra Sekhar Reddy
 */
object DeprecationWindowCheck {

    private val SINCE_FORMAT = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""")

    private val DEPRECATED = Regex("""@\s*(?:java\s*\.\s*lang\s*\.\s*)?Deprecated\b""")

    private val ATTRIBUTE_NAME = Regex("""^\s*([A-Za-z_]\w*)\s*=""")

    private val STRING_LITERAL = Regex("^\"((?:[^\"\\\\]|\\\\.)*)\"$")

    private const val MAX_DECLARATION_LENGTH = 100

    /**
     * @param fileName the name of the file, as it is going to be shown in the problems
     * @param source the contents of the Java source file
     * @param currentVersion the version being built
     * @return the problems found, empty when there are none
     */
    fun check(fileName: String, source: String, currentVersion: Version): List<String> {
        val scanned = scan(source)
        return DEPRECATED.findAll(scanned.masked).mapNotNull { match ->
            val annotation = annotationAt(scanned, match.range.last + 1)
            val attributes = attributesOf(annotation)
            val sinceAttribute = attributes["since"] ?: return@mapNotNull null
            val location = "$fileName:${lineOf(source, match.range.first)}: '${declarationAfter(scanned, annotation.end)}'"

            when (attributes["forRemoval"]?.maskedValue) {
                null, "false" -> return@mapNotNull null
                "true" -> Unit
                else -> return@mapNotNull "$location has a 'forRemoval' that is not a boolean literal: " +
                    "the value has to be spelled out for it to be checked"
            }
            val since = STRING_LITERAL.matchEntire(sinceAttribute.value)?.groupValues?.get(1)
                ?: return@mapNotNull "$location is marked for removal, but its 'since' is not a string literal: " +
                    "the version has to be spelled out for it to be checked"
            val sinceVersion = parseSince(since)
                ?: return@mapNotNull "$location is marked for removal, but its 'since' value '$since' is not a valid " +
                    "Axelix version: expected 'major.minor' or 'major.minor.patch', for example '1.3'"

            if (CompatibilityWindow.hasPassed(currentVersion, sinceVersion)) {
                "$location has been deprecated for removal since $since and the compatibility window has passed " +
                    "for the version being built ($currentVersion): remove it"
            } else {
                null
            }
        }.toList()
    }

    private fun parseSince(since: String): Version? {
        val match = SINCE_FORMAT.matchEntire(since) ?: return null
        val (major, minor, patch) = match.destructured
        return Version(
            major.toIntOrNull() ?: return null,
            minor.toIntOrNull() ?: return null,
            if (patch.isEmpty()) 0 else patch.toIntOrNull() ?: return null)
    }

    private fun annotationAt(scanned: Scanned, afterName: Int): ParsedAnnotation {
        val open = skipWhitespace(scanned.masked, afterName)
        if (open >= scanned.masked.length || scanned.masked[open] != '(') {
            return ParsedAnnotation("", "", afterName)
        }
        val close = closingParenthesis(scanned.masked, open)
        return ParsedAnnotation(
            scanned.code.substring(open + 1, close),
            scanned.masked.substring(open + 1, close),
            minOf(close + 1, scanned.code.length))
    }

    private fun attributesOf(annotation: ParsedAnnotation): Map<String, Attribute> {
        val masked = annotation.maskedArguments
        val attributes = mutableMapOf<String, Attribute>()
        var start = 0
        var depth = 0
        for (index in 0..masked.length) {
            val char = masked.getOrNull(index)
            when (char) {
                '(', '{', '[' -> depth++
                ')', '}', ']' -> depth--
            }
            if (char == null || (char == ',' && depth == 0)) {
                val name = ATTRIBUTE_NAME.find(masked.substring(start, index))
                if (name != null) {
                    val valueStart = start + name.range.last + 1
                    attributes[name.groupValues[1]] = Attribute(
                        annotation.arguments.substring(valueStart, index).trim(),
                        masked.substring(valueStart, index).trim())
                }
                start = index + 1
            }
        }
        return attributes
    }

    private fun declarationAfter(scanned: Scanned, from: Int): String {
        val masked = scanned.masked
        var position = skipWhitespace(masked, from)
        while (position < masked.length && masked[position] == '@' && !masked.startsWith("@interface", position)) {
            position++
            while (position < masked.length && (masked[position].isJavaIdentifierPart() || masked[position] == '.')) {
                position++
            }
            position = skipWhitespace(masked, position)
            if (position < masked.length && masked[position] == '(') {
                position = minOf(closingParenthesis(masked, position) + 1, masked.length)
            }
            position = skipWhitespace(masked, position)
        }
        var end = position
        var parentheses = 0
        var angles = 0
        while (end < masked.length) {
            when (masked[end]) {
                '(' -> parentheses++
                ')' -> parentheses--
                '<' -> angles++
                '>' -> angles--
                '{', ';', '=' -> if (parentheses <= 0) break
                ',' -> if (parentheses <= 0 && angles <= 0) break
            }
            end++
        }
        val declaration = scanned.code.substring(position, end).replace(Regex("""\s+"""), " ").trim()
        return when {
            declaration.isEmpty() -> "<unknown declaration>"
            declaration.length > MAX_DECLARATION_LENGTH -> declaration.take(MAX_DECLARATION_LENGTH) + "..."
            else -> declaration
        }
    }

    private fun skipWhitespace(text: String, from: Int): Int {
        var position = from
        while (position < text.length && text[position].isWhitespace()) {
            position++
        }
        return position
    }

    private fun closingParenthesis(text: String, open: Int): Int {
        var depth = 0
        for (index in open until text.length) {
            when (text[index]) {
                '(' -> depth++
                ')' -> if (--depth == 0) return index
            }
        }
        return text.length
    }

    // A line break is a LF, a CR or a CRLF, which is a single one.
    private fun lineOf(source: String, index: Int): Int =
        1 + (0 until index).count { source[it] == '\n' || (source[it] == '\r' && source.getOrNull(it + 1) != '\n') }

    // An annotation in a comment or in a string literal must not be taken for an annotation. The 'code' has the
    // comments blanked, the 'masked' has the contents of the literals blanked as well, so that the parentheses
    // and the quotes in the literals do not confuse the search. Both keep the length of the source and its line
    // breaks, so an index and a line number of one are an index and a line number of the other.
    private fun scan(source: String): Scanned {
        val code = StringBuilder(source.length)
        val masked = StringBuilder(source.length)

        fun emit(from: Int, to: Int, keepInCode: Boolean) {
            for (index in from until to) {
                val char = source[index]
                val blank = if (char == '\n' || char == '\r') char else ' '
                code.append(if (keepInCode) char else blank)
                masked.append(blank)
            }
        }

        var position = 0
        while (position < source.length) {
            when {
                source.startsWith("//", position) -> {
                    val end = (position until source.length).firstOrNull { source[it] == '\n' || source[it] == '\r' }
                        ?: source.length
                    emit(position, end, keepInCode = false)
                    position = end
                }
                source.startsWith("/*", position) -> {
                    val end = source.indexOf("*/", position + 2).let { if (it < 0) source.length else it + 2 }
                    emit(position, end, keepInCode = false)
                    position = end
                }
                source.startsWith("\"\"\"", position) -> {
                    var end = position + 3
                    while (end < source.length && !source.startsWith("\"\"\"", end)) {
                        end += if (source[end] == '\\') 2 else 1
                    }
                    end = minOf(end + 3, source.length)
                    emit(position, end, keepInCode = true)
                    position = end
                }
                source[position] == '"' || source[position] == '\'' -> {
                    val quote = source[position]
                    var end = position + 1
                    while (end < source.length && source[end] != quote && source[end] != '\n' && source[end] != '\r') {
                        end += if (source[end] == '\\') 2 else 1
                    }
                    end = if (end < source.length && source[end] == quote) end + 1 else minOf(end, source.length)
                    emit(position, end, keepInCode = true)
                    position = end
                }
                else -> {
                    code.append(source[position])
                    masked.append(source[position])
                    position++
                }
            }
        }
        return Scanned(code.toString(), masked.toString())
    }

    private class Scanned(val code: String, val masked: String)

    private class ParsedAnnotation(val arguments: String, val maskedArguments: String, val end: Int)

    private class Attribute(val value: String, val maskedValue: String)
}
