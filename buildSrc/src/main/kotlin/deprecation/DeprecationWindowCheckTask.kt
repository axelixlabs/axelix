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
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Fails the build when the Java code that is deprecated for removal outlived the backward-compatibility
 * window, see [DeprecationWindowCheck].
 *
 * @author Chandra Sekhar Reddy
 */
abstract class DeprecationWindowCheckTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Input
    abstract val axelixVersion: Property<String>

    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    @TaskAction
    fun check() {
        val currentVersion = Version.parse(axelixVersion.get())
            ?: throw GradleException(
                "The project version '${axelixVersion.get()}' is not of the expected x.y.z[-QUALIFIER] form")
        val root = rootDirectory.get().asFile.toPath()

        val problems = sources.files
            .filter { file -> file.isFile && file.name.endsWith(".java") }
            .sortedBy { file -> file.path }
            .flatMap { file ->
                val fileName = runCatching { root.relativize(file.toPath()).toString() }
                    .getOrDefault(file.path)
                    .replace('\\', '/')
                DeprecationWindowCheck.check(fileName, file.readText(), currentVersion)
            }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "Code that is deprecated for removal outlived the compatibility window:\n"
                    + problems.joinToString("\n") { problem -> " - $problem" })
        }
    }
}
