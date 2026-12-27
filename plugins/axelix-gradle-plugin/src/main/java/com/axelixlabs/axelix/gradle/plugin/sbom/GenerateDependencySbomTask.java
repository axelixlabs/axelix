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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.inject.Inject;

import org.gradle.api.DefaultTask;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.ModuleVersionIdentifier;
import org.gradle.api.artifacts.component.ComponentIdentifier;
import org.gradle.api.artifacts.component.ModuleComponentIdentifier;
import org.gradle.api.artifacts.result.DependencyResult;
import org.gradle.api.artifacts.result.ResolvedComponentResult;
import org.gradle.api.artifacts.result.ResolvedDependencyResult;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.gradle.workers.WorkerExecutor;

import com.axelixlabs.axelix.gradle.plugin.sbom.SbomGraph.Coordinates;

import static org.gradle.api.plugins.JavaPlugin.RUNTIME_CLASSPATH_CONFIGURATION_NAME;

/**
 * Builds the runtime dependency graph and submits it to the isolated CycloneDX worker.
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

    @OutputFile
    public abstract RegularFileProperty getOutputFile();

    @TaskAction
    public void generateSbom() {
        Configuration runtimeClasspath =
                getProject().getConfigurations().getByName(RUNTIME_CLASSPATH_CONFIGURATION_NAME);
        ResolvedComponentResult root =
                runtimeClasspath.getIncoming().getResolutionResult().getRoot();

        Map<ComponentIdentifier, ResolvedComponentResult> libraries = new LinkedHashMap<>();
        collectLibraries(root, libraries, new HashSet<>());

        List<Coordinates> components = new ArrayList<>(libraries.size());
        Map<String, Set<String>> edges = new LinkedHashMap<>();
        addEdges(root, edges);
        for (ResolvedComponentResult library : libraries.values()) {
            components.add(coordinatesOf(library));
            addEdges(library, edges);
        }

        SbomGraph graph = new SbomGraph(coordinatesOf(root), components, edges);
        File target = getOutputFile().get().getAsFile();
        workerExecutor
                .classLoaderIsolation(spec -> spec.getClasspath().from(getGeneratorClasspath()))
                .submit(GenerateSbomWorkAction.class, parameters -> {
                    parameters.getGraph().set(graph);
                    parameters.getOutputFile().set(target.getAbsolutePath());
                });
    }

    /**
     * Depth-first walk collecting every external module reachable from the root. Only components
     * whose identity is a {@link ModuleComponentIdentifier} are kept -those are the third-party
     * artifacts resolved from a repository. If the components do not have the {@link ModuleComponentIdentifier},
     * which is quite rare, we assume that this is the component that is bundled into classpath like a just a
     * separate file or by some other means.
     * <p>
     * Again, technically, in real SBOM, ideally, we would want to show it, but in our case it is not going make much sense,
     * since Axelix Master will just not recognize such component as the "well-known".
     * <p>
     * Keyed by identity so a diamond is kept once, and the {@code visited} set breaks any cycles Gradle may report.
     */
    private static void collectLibraries(
            ResolvedComponentResult node,
            Map<ComponentIdentifier, ResolvedComponentResult> libraries,
            Set<ComponentIdentifier> visited) {

        if (!visited.add(node.getId())) {
            return;
        }
        if (node.getId() instanceof ModuleComponentIdentifier) {
            libraries.put(node.getId(), node);
        }
        for (ResolvedComponentResult child : resolvedChildren(node)) {
            collectLibraries(child, libraries, visited);
        }
    }

    /**
     * Records the outgoing edges of an emitted node (the root application or a library) into the
     * dependency graph. A project component sitting between two libraries - e.g. {@code app ->
     * :sub -> guava} - is transparent: its nearest library descendants are attributed to the
     * emitted node instead, so the path stays {@code app -> guava} without leaking the internal
     * module structure that Master has no use for.
     */
    private static void addEdges(ResolvedComponentResult from, Map<String, Set<String>> edges) {
        Set<String> targets = new LinkedHashSet<>();
        Set<ComponentIdentifier> visited = new HashSet<>();
        for (ResolvedComponentResult child : resolvedChildren(from)) {
            collectNearestLibraries(child, targets, visited);
        }
        if (!targets.isEmpty()) {
            edges.put(coordinatesOf(from).reference(), targets);
        }
    }

    private static void collectNearestLibraries(
            ResolvedComponentResult node, Set<String> targets, Set<ComponentIdentifier> visited) {

        if (!visited.add(node.getId())) {
            return;
        }
        // direct outgoing edge to other component
        if (node.getId() instanceof ModuleComponentIdentifier) {
            targets.add(coordinatesOf(node).reference());
            return;
        }
        // A "project" component on the path, e.g. something like that
        //
        // dependencies {
        //     implementation(project(":sub-compnent"))
        // }
        //
        // So we need it to go through it to the libraries beneath.
        for (ResolvedComponentResult child : resolvedChildren(node)) {
            collectNearestLibraries(child, targets, visited);
        }
    }

    private static List<ResolvedComponentResult> resolvedChildren(ResolvedComponentResult node) {
        List<ResolvedComponentResult> children = new ArrayList<>();
        // The application's own project components (root and sub-modules) are not
        // libraries and are deliberately excluded here.
        for (DependencyResult dependency : node.getDependencies()) {
            // A constraint (e.g. from a platform/BOM) pins a version without pulling the artifact in
            // on its own, so it is not a real edge in the shipped graph.
            if (dependency.isConstraint()) {
                continue;
            }
            if (!(dependency instanceof ResolvedDependencyResult)) {
                // An unresolved dependency never made it onto the runtime classpath (e.g. Gradle
                // selected a different version), so it is not part of what actually ships.
                continue;
            }
            children.add(((ResolvedDependencyResult) dependency).getSelected());
        }
        return children;
    }

    /**
     * The Maven coordinates of a resolved component. Libraries take them from the module identifier
     * (always complete); the root application falls back to its project coordinates, which Gradle
     * populates even when unset (an unset version resolves to {@code unspecified}), or to the
     * identifier's display name in the rare case none are available.
     */
    private static Coordinates coordinatesOf(ResolvedComponentResult component) {
        ComponentIdentifier id = component.getId();
        if (id instanceof ModuleComponentIdentifier) {
            ModuleComponentIdentifier module = (ModuleComponentIdentifier) id;
            return new Coordinates(module.getGroup(), module.getModule(), module.getVersion());
        }
        ModuleVersionIdentifier moduleVersion = component.getModuleVersion();
        if (moduleVersion == null) {
            return new Coordinates(null, id.getDisplayName(), null);
        }
        return new Coordinates(moduleVersion.getGroup(), moduleVersion.getName(), moduleVersion.getVersion());
    }
}
