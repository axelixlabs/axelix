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

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Dependency data passed to the isolated worker without Gradle or CycloneDX objects.
 */
final class SbomGraph implements Serializable {

    private static final long serialVersionUID = 1L;

    final Coordinates root;
    final List<Coordinates> libraries;
    final Map<String, Set<String>> edges;

    SbomGraph(Coordinates root, List<Coordinates> libraries, Map<String, Set<String>> edges) {
        this.root = root;
        this.libraries = libraries;
        this.edges = edges;
    }

    static final class Coordinates implements Serializable {

        private static final long serialVersionUID = 1L;

        final @Nullable String group;
        final String name;
        final @Nullable String version;

        Coordinates(@Nullable String group, String name, @Nullable String version) {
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
