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
import nullability.NullabilityWindowCheckTask

plugins {
    java
}

val checkNullabilityWindow = tasks.register<NullabilityWindowCheckTask>("checkNullabilityWindow") {
    group = "verification"
    description = "Fails when a @Nullable of the external API outlived the backward-compatibility window"

    axelixVersion.set(project.version.toString())
    rootDirectory.set(rootProject.layout.projectDirectory)
}

// Every source set, including the ones that are only added later, e.g. the test fixtures
sourceSets.configureEach {
    val buildDirectory = layout.buildDirectory.get().asFile
    checkNullabilityWindow.configure {
        // Generated sources (e.g. the openapi pojos) are not ours to maintain, and the sibling 'master-starter-contracts' plugin checks them
        sources.from(allJava.matching { exclude { element -> element.file.toPath().startsWith(buildDirectory.toPath()) } })
    }
}

tasks.named("check") {
    dependsOn(checkNullabilityWindow)
}
