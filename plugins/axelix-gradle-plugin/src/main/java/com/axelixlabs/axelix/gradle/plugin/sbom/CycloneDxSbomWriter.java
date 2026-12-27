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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.cyclonedx.Version;
import org.cyclonedx.exception.GeneratorException;
import org.cyclonedx.generators.BomGeneratorFactory;
import org.cyclonedx.model.Bom;
import org.cyclonedx.model.Component;
import org.cyclonedx.model.Dependency;
import org.cyclonedx.model.Metadata;

import com.axelixlabs.axelix.gradle.plugin.sbom.SbomGraph.Coordinates;

/**
 * The only class that touches CycloneDX types. It runs inside the classloader-isolated worker, so
 * the construction of the CycloneDX 1.6 document is delegated to cyclonedx-core-java.
 */
final class CycloneDxSbomWriter {

    private CycloneDxSbomWriter() {}

    static void write(SbomGraph graph, String outputFile) {
        String json = serialize(bomOf(graph));
        File target = new File(outputFile);
        File parent = target.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IllegalStateException("Cannot create directory " + parent);
        }
        try {
            Files.write(target.toPath(), json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write the Axelix dependency SBOM to " + target, e);
        }
    }

    /**
     * Assembles a CycloneDX 1.6 document from the collected graph: a metadata component for the
     * application, a flat list of library components, and the {@code dependsOn} edges.
     */
    private static Bom bomOf(SbomGraph graph) {
        Bom bom = new Bom();
        Metadata metadata = new Metadata();
        metadata.setComponent(componentOf(graph.root, Component.Type.APPLICATION));
        bom.setMetadata(metadata);

        List<Component> components = new ArrayList<>(graph.libraries.size());
        for (Coordinates library : graph.libraries) {
            components.add(componentOf(library, Component.Type.LIBRARY));
        }
        bom.setComponents(components);

        List<Dependency> dependencies = new ArrayList<>(graph.edges.size());
        graph.edges.forEach((source, targets) -> {
            Dependency dependency = new Dependency(source);
            for (String target : targets) {
                dependency.addDependency(new Dependency(target));
            }
            dependencies.add(dependency);
        });
        bom.setDependencies(dependencies);
        return bom;
    }

    private static Component componentOf(Coordinates coordinates, Component.Type type) {
        String reference = coordinates.reference();

        Component result = new Component();
        result.setType(type);
        result.setBomRef(reference);
        if (coordinates.group != null) {
            result.setGroup(coordinates.group);
        }
        result.setName(coordinates.name);
        if (coordinates.version != null) {
            result.setVersion(coordinates.version);
        }
        result.setPurl(reference);
        return result;
    }

    private static String serialize(Bom bom) {
        try {
            return BomGeneratorFactory.createJson(Version.VERSION_16, bom).toJsonString(true);
        } catch (GeneratorException e) {
            throw new IllegalStateException("Failed to serialize the Axelix dependency SBOM", e);
        }
    }
}
