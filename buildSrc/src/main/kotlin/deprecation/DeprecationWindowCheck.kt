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

import com.sun.source.tree.AnnotationTree
import com.sun.source.tree.AssignmentTree
import com.sun.source.tree.CompilationUnitTree
import com.sun.source.tree.LiteralTree
import com.sun.source.tree.Tree
import com.sun.source.util.JavacTask
import com.sun.source.util.SourcePositions
import com.sun.source.util.TreeScanner
import com.sun.source.util.Trees
import contract.CompatibilityWindow
import contract.Version
import java.nio.file.Path
import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.ToolProvider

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

    private val STRING_LITERAL = Regex("^\"((?:[^\"\\\\]|\\\\.)*)\"$")

    fun check(files: List<Path>, root: Path, currentVersion: Version): List<String> {
        if (files.isEmpty()) return emptyList()

        val compiler = ToolProvider.getSystemJavaCompiler()
        val diagnostics = DiagnosticCollector<JavaFileObject>()
        return compiler.getStandardFileManager(diagnostics, null, Charsets.UTF_8).use { manager ->
            val sources = manager.getJavaFileObjectsFromPaths(files)
            val task = compiler.getTask(null, manager, diagnostics, emptyList(), null, sources) as JavacTask
            val positions = Trees.instance(task).sourcePositions
            val problems = mutableListOf<String>()
            for (unit in task.parse()) {
                val path = Path.of(unit.sourceFile.toUri())
                val fileName = path.toFile().relativeToOrSelf(root.toFile()).invariantSeparatorsPath
                AnnotationVisitor(unit, positions, fileName, currentVersion).scan(unit, problems)
            }
            diagnostics.diagnostics.filter { it.kind == Diagnostic.Kind.ERROR }.forEach {
                problems.add("${it.source.name}:${it.lineNumber}: ${it.getMessage(null)}")
            }
            problems
        }
    }

    private class AnnotationVisitor(
        private val unit: CompilationUnitTree,
        private val positions: SourcePositions,
        private val fileName: String,
        private val currentVersion: Version
    ) : TreeScanner<Unit, MutableList<String>>() {

        private val source by lazy { unit.sourceFile.getCharContent(true) }

        override fun visitAnnotation(annotation: AnnotationTree, problems: MutableList<String>) {
            if (annotation.annotationType.toString() in setOf("Deprecated", "java.lang.Deprecated")) {
                problem(annotation)?.let(problems::add)
            }
            super.visitAnnotation(annotation, problems)
        }

        private fun problem(annotation: AnnotationTree): String? {
            val attributes = annotation.arguments.filterIsInstance<AssignmentTree>()
                .associate { it.variable.toString() to it.expression }
            val sinceAttribute = attributes["since"] ?: return null
            val forRemoval = attributes["forRemoval"] ?: return null
            val line = unit.lineMap.getLineNumber(positions.getStartPosition(unit, annotation))
            val location = "$fileName:$line:"
            when ((forRemoval as? LiteralTree)?.value) {
                false -> return null
                true -> Unit
                else -> return "$location @Deprecated has a 'forRemoval' that is not a boolean literal: " +
                    "the value has to be spelled out for it to be checked"
            }
            // javac can fold adjacent string literals into one LiteralTree even during parsing.
            val since = (sinceAttribute as? LiteralTree)?.value as? String
            if (since == null || !STRING_LITERAL.matches(sourceOf(sinceAttribute))) {
                return "$location code is marked for removal, but its 'since' is not a string literal: " +
                    "the version has to be spelled out for it to be checked"
            }
            val sinceVersion = parseSince(since)
                ?: return "$location code is marked for removal, but its 'since' value '$since' is not a valid " +
                    "Axelix version: expected 'major.minor' or 'major.minor.patch', for example '1.3'"

            return if (CompatibilityWindow.hasPassed(currentVersion, sinceVersion)) {
                "$location code has been deprecated for removal since $since and the compatibility window has passed " +
                    "for the version being built ($currentVersion): remove it"
            } else null
        }

        private fun sourceOf(tree: Tree): String = source.subSequence(
            positions.getStartPosition(unit, tree).toInt(), positions.getEndPosition(unit, tree).toInt()).toString()
    }

    private fun parseSince(since: String): Version? {
        val match = SINCE_FORMAT.matchEntire(since) ?: return null
        val (major, minor, patch) = match.destructured
        return Version(
            major.toIntOrNull() ?: return null,
            minor.toIntOrNull() ?: return null,
            if (patch.isEmpty()) 0 else patch.toIntOrNull() ?: return null)
    }
}
