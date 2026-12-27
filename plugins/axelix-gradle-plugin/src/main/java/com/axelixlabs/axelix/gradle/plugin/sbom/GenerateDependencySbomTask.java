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
package com.axelixlabs.axelix.gradle.plugin.sbom;

import javax.inject.Inject;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.gradle.workers.WorkerExecutor;

/**
 * Task action for {@link DependencySbomGenerator}. Holds the injected {@link WorkerExecutor} so
 * the CycloneDX generator runs isolated from the shared build plugin classpath.
 */
@DisableCachingByDefault(because = "The generated SBOM includes a creation timestamp.")
public abstract class GenerateDependencySbomTask extends DefaultTask {

    private final WorkerExecutor workerExecutor;

    @Inject
    public GenerateDependencySbomTask(WorkerExecutor workerExecutor) {
        this.workerExecutor = workerExecutor;
    }

    @Classpath
    public abstract ConfigurableFileCollection getGeneratorClasspath();

    @TaskAction
    public void generateSbom() {
        DependencySbomGenerator.writeSbom(getProject(), workerExecutor, getGeneratorClasspath());
    }
}
