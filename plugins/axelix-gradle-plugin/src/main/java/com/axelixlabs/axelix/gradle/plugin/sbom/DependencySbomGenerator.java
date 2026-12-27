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

import java.io.File;

import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;

import com.axelixlabs.axelix.gradle.plugin.ConfigurationCacheSupport;
import com.axelixlabs.axelix.gradle.plugin.GeneratedResourcesPackager;
import com.axelixlabs.axelix.gradle.plugin.properties.ProjectInfoGenerator;

import static org.gradle.api.plugins.JavaPlugin.RUNTIME_CLASSPATH_CONFIGURATION_NAME;

/**
 * Configures the CycloneDX SBOM generation task and packages its output into the
 * archive at {@code META-INF/axelix/dependencies.cdx.json}, alongside the build-info written by
 * {@link ProjectInfoGenerator}.
 *
 * <p>The SBOM is built from the fully resolved {@code runtimeClasspath} - the exact set of
 * libraries and versions that ship and run - so Axelix Master can tell which known libraries an
 * application actually depends on and along which path each was pulled in. The graph edges
 * ({@code dependsOn}) are what let Master reconstruct that resolution path.
 *
 * <p>The CycloneDX generator uses a detached dependency graph and runs in a classloader-isolated
 * worker to keep its libraries off the shared plugin classpath (see GH-2227).
 *
 * @author Mikhail Polivakha
 */
public final class DependencySbomGenerator {

    public static final String GENERATE_TASK_NAME = "generateAxelixDependenciesSbom";

    public static final String SBOM_RESOURCE_PATH = "META-INF/axelix/dependencies.cdx.json";

    // TODO:
    //  Can we take this version from the property in Gradle? We have the same in
    //  gradle build file, so we essentially duplicate it here.
    private static final String CYCLONEDX_CORE = "org.cyclonedx:cyclonedx-core-java:13.5.0";

    private DependencySbomGenerator() {}

    public static void configure(final Project project) {
        Configuration runtimeClasspath = project.getConfigurations().findByName(RUNTIME_CLASSPATH_CONFIGURATION_NAME);
        if (runtimeClasspath == null) {
            // No runtime classpath to describe (e.g. a project that applies 'java' transitively but
            // declares no runtime configuration). Nothing to generate.
            return;
        }

        // Use the project's repositories without applying its configurations.configureEach rules.
        Configuration generatorClasspath = project.getConfigurations()
                .detachedConfiguration(project.getDependencies().create(CYCLONEDX_CORE));

        File generatedDir = project.getLayout()
                .getBuildDirectory()
                .dir("generated/axelix-sbom")
                .get()
                .getAsFile();

        GenerateDependencySbomTask generateTask =
                project.getTasks().create(GENERATE_TASK_NAME, GenerateDependencySbomTask.class);
        generateTask.setGroup("build");
        generateTask.setDescription(
                "Generates META-INF/axelix/dependencies.cdx.json - a CycloneDX SBOM of the runtime dependency graph.");
        ConfigurationCacheSupport.markNotCompatible(
                generateTask,
                "Dependency SBOM generation resolves the project dependency graph during task execution.");

        // Tracking the resolved classpath as an input invalidates the SBOM whenever a dependency is
        // added, removed or its resolved version changes. Resolution is deferred to input
        // snapshotting (execution time), so this does not resolve the graph at configuration time.
        generateTask.getInputs().files(runtimeClasspath).withPropertyName(RUNTIME_CLASSPATH_CONFIGURATION_NAME);
        generateTask.getGeneratorClasspath().from(generatorClasspath);
        generateTask.getOutputFile().set(new File(generatedDir, SBOM_RESOURCE_PATH));

        GeneratedResourcesPackager.packageIntoArchives(project, generateTask, generatedDir);
    }
}
