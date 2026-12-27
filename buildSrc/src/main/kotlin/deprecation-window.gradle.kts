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
import deprecation.DeprecationWindowCheckTask

plugins {
    java
}

val checkDeprecationWindow = tasks.register<DeprecationWindowCheckTask>("checkDeprecationWindow") {
    group = "verification"
    description = "Fails when code deprecated for removal outlived the backward-compatibility window"

    axelixVersion.set(project.version.toString())
    rootDirectory.set(rootProject.layout.projectDirectory)
}

// Every source set, including the ones that are only added later, e.g. the test fixtures
sourceSets.configureEach {
    val buildDirectory = layout.buildDirectory.get().asFile
    checkDeprecationWindow.configure {
        // The generated sources are not ours to maintain, i.e. openapi-generated pojos end up in the build directory,
        // and we do not need to inspect them since they do not contain @Deprecated annotations with metadta to check,
        // they have their own checks by the sibling 'master-starter-contracts' plugin.
        sources.from(allJava.matching { exclude { element -> element.file.toPath().startsWith(buildDirectory.toPath()) } })
    }
}

tasks.named("check") {
    dependsOn(checkDeprecationWindow)
}
