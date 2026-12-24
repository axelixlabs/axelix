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

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.cyclonedx.Version;
import org.cyclonedx.exception.GeneratorException;
import org.cyclonedx.generators.BomGeneratorFactory;
import org.cyclonedx.model.Bom;
import org.cyclonedx.model.Component;
import org.cyclonedx.model.Dependency;
import org.cyclonedx.model.Metadata;
import org.jspecify.annotations.Nullable;

/**
 * The only class that touches CycloneDX types. It runs inside the classloader-isolated worker, so
 * the construction of the CycloneDX 1.6 document is delegated to cyclonedx-core-java.
 */
final class CycloneDxSbomWriter {

    private CycloneDxSbomWriter() {}

    static void write(String graphData, String outputFile) {
        String json = serialize(bomOf(graphData));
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
    private static Bom bomOf(String graphData) {
        try {
            DataInputStream in = new DataInputStream(
                    new ByteArrayInputStream(Base64.getDecoder().decode(graphData)));
            Coordinates root = readCoordinates(in);

            int libraryCount = in.readInt();
            List<Component> components = new ArrayList<>(libraryCount);
            for (int i = 0; i < libraryCount; i++) {
                components.add(componentOf(readCoordinates(in), Component.Type.LIBRARY));
            }

            int edgeCount = in.readInt();
            List<Dependency> dependencies = new ArrayList<>(edgeCount);
            for (int i = 0; i < edgeCount; i++) {
                Dependency dependency = new Dependency(in.readUTF());
                int targetCount = in.readInt();
                for (int j = 0; j < targetCount; j++) {
                    dependency.addDependency(new Dependency(in.readUTF()));
                }
                dependencies.add(dependency);
            }

            Bom bom = new Bom();
            Metadata metadata = new Metadata();
            metadata.setComponent(componentOf(root, Component.Type.APPLICATION));
            bom.setMetadata(metadata);
            bom.setComponents(components);
            bom.setDependencies(dependencies);
            return bom;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to decode the Axelix dependency graph", e);
        }
    }

    private static Coordinates readCoordinates(DataInputStream in) throws IOException {
        String group = readNullable(in);
        String name = in.readUTF();
        String version = readNullable(in);
        return new Coordinates(group, name, version);
    }

    private static @Nullable String readNullable(DataInputStream in) throws IOException {
        return in.readBoolean() ? in.readUTF() : null;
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

    private static final class Coordinates {

        private final @Nullable String group;
        private final String name;
        private final @Nullable String version;

        private Coordinates(@Nullable String group, String name, @Nullable String version) {
            this.group = group;
            this.name = name;
            this.version = version;
        }

        /**
         * The package URL Master parses back into coordinates, so the {@code group/name@version}
         * form must be exact.
         */
        String reference() {
            if (group == null || version == null) {
                return name;
            }
            return "pkg:maven/" + group + "/" + name + "@" + version + "?type=jar";
        }
    }
}
