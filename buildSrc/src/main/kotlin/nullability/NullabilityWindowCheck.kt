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

import com.sun.source.tree.AnnotatedTypeTree
import com.sun.source.tree.AnnotationTree
import com.sun.source.tree.ArrayTypeTree
import com.sun.source.tree.AssignmentTree
import com.sun.source.tree.CompilationUnitTree
import com.sun.source.tree.ExpressionTree
import com.sun.source.tree.LiteralTree
import com.sun.source.tree.Tree
import com.sun.source.tree.VariableTree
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
 * Checks the fields of the external Axelix Master API that are both `@Nullable` and `@RequiredSince` against
 * the backward-compatibility window.
 *
 * The Master proxies the fields of Axelix Starter to its UI. A field that was introduced in the starter later
 * than the schema was born has to be `@Nullable` in the Master for as long as the starters older than the
 * `@RequiredSince` version are within the [CompatibilityWindow]. Once the window has passed for the version being
 * built, every supported starter sends the field, so the `@Nullable` no longer makes sense and has to be removed,
 * together with the `@RequiredSince` marker. This check fails for a `@Nullable` that outlived the window, and for
 * a `@RequiredSince` that cannot be understood as an Axelix version.
 *
 * It is the lightweight, source-level sibling of the stateless contract invariants, and the nullability
 * counterpart of the `DeprecationWindowCheck`.
 *
 * @author Chandra Sekhar Reddy
 */
object NullabilityWindowCheck {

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
                DeclarationVisitor(unit, positions, fileName, currentVersion).scan(unit, problems)
            }
            diagnostics.diagnostics.filter { it.kind == Diagnostic.Kind.ERROR }.forEach {
                problems.add("${it.source.name}:${it.lineNumber}: ${it.getMessage(null)}")
            }
            problems
        }
    }

    private class DeclarationVisitor(
        private val unit: CompilationUnitTree,
        private val positions: SourcePositions,
        private val fileName: String,
        private val currentVersion: Version
    ) : TreeScanner<Unit, MutableList<String>>() {

        private val source by lazy { unit.sourceFile.getCharContent(true) }

        // Fields, record components and parameters alike: all of them are variables for javac
        override fun visitVariable(variable: VariableTree, problems: MutableList<String>) {
            problem(variable)?.let(problems::add)
            super.visitVariable(variable, problems)
        }

        private fun problem(variable: VariableTree): String? {
            val requiredSince = (variable.modifiers.annotations + typeAnnotations(variable.type))
                .firstOrNull { it.isNamed("RequiredSince") } ?: return null
            // Nothing to reconsider without the @Nullable, so the @RequiredSince is not even looked at
            if (!isNullable(variable)) return null
            val line = unit.lineMap.getLineNumber(positions.getStartPosition(unit, requiredSince))
            val location = "$fileName:$line:"

            val value = valueOf(requiredSince)
            // javac can fold adjacent string literals into one LiteralTree even during parsing.
            val since = (value as? LiteralTree)?.value as? String
            if (value == null || since == null || !STRING_LITERAL.matches(sourceOf(value))) {
                return "$location @RequiredSince of '${variable.name}' is not a string literal: " +
                    "the version has to be spelled out for it to be checked"
            }
            val sinceVersion = CompatibilityWindow.parseSince(since)
                ?: return "$location @RequiredSince value '$since' of '${variable.name}' is not a valid Axelix " +
                    "version: expected 'major.minor' or 'major.minor.patch', for example '1.3'"

            return if (CompatibilityWindow.hasPassed(currentVersion, sinceVersion)) {
                "$location '${variable.name}' is required since $since and the compatibility window has passed " +
                    "for the version being built ($currentVersion): remove @Nullable, then @RequiredSince"
            } else null
        }

        /**
         * Whether the variable itself is nullable. For an array, a @Nullable in front of the type is a TYPE_USE
         * annotation of the element type (`@Nullable String[]`), so it does not make the field nullable, unlike the
         * one of the array itself (`String @Nullable []`).
         */
        private fun isNullable(variable: VariableTree): Boolean {
            val inModifiers = if (isArray(variable.type)) emptyList() else variable.modifiers.annotations
            return (inModifiers + typeAnnotations(variable.type)).any { it.isNamed("Nullable") }
        }

        private fun isArray(type: Tree?): Boolean =
            (if (type is AnnotatedTypeTree) type.underlyingType else type) is ArrayTypeTree

        /** The annotations of a type, e.g. `@Nullable` of `Outer.@Nullable Inner`. */
        private fun typeAnnotations(type: Tree?): List<AnnotationTree> =
            (type as? AnnotatedTypeTree)?.annotations ?: emptyList()

        private fun AnnotationTree.isNamed(name: String): Boolean {
            val type = annotationType.toString()
            return type == name || type.endsWith(".$name")
        }

        /** `@RequiredSince("1.3.0")` and `@RequiredSince(value = "1.3.0")` are the same thing. */
        private fun valueOf(annotation: AnnotationTree): ExpressionTree? {
            val argument = annotation.arguments.singleOrNull() ?: return null
            if (argument !is AssignmentTree) return argument
            return if (argument.variable.toString() == "value") argument.expression else null
        }

        private fun sourceOf(tree: Tree): String = source.subSequence(
            positions.getStartPosition(unit, tree).toInt(), positions.getEndPosition(unit, tree).toInt()).toString()
    }
}
