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
package com.axelixlabs.axelix.master.domain.findings;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.type.TypeReference;
import tools.jackson.dataformat.yaml.YAMLMapper;

import org.springframework.core.io.ClassPathResource;

/**
 * Built-in recommendations indexed by their stable finding IDs.
 */
public final class FindingRegistry {

    private static final Map<FindingId, AxelixFinding> FINDINGS = load();

    private FindingRegistry() {}

    /**
     * @return the finding with the given ID
     * @throws IllegalArgumentException if the ID is absent from the catalog
     */
    public static AxelixFinding getFinding(FindingId id) {
        AxelixFinding finding = FINDINGS.get(id);
        if (finding == null) {
            throw new IllegalArgumentException("Unknown Axelix finding: " + id.value());
        }
        return finding;
    }

    private static Map<FindingId, AxelixFinding> load() {
        YAMLMapper mapper = YAMLMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .build();
        Map<FindingId, AxelixFinding> findings = new HashMap<>();
        for (Technology technology : Technology.values()) {
            String path = "axelix/findings/" + technology.name().toLowerCase(Locale.ROOT) + ".yaml";
            try (InputStream source = new ClassPathResource(path).getInputStream()) {
                Map<String, Definition> definitions = mapper.readValue(source, new TypeReference<>() {});
                definitions.forEach((key, definition) -> {
                    FindingId id = new FindingId(key);
                    AxelixFinding finding = new AxelixFinding(
                            id, technology, definition.title(), definition.concern(), definition.rationale());
                    AxelixFinding previous = findings.putIfAbsent(id, finding);
                    if (previous != null) {
                        throw new IllegalStateException("Duplicate finding ID %s in %s and %s"
                                .formatted(key, previous.technology(), technology));
                    }
                });
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to load " + path, e);
            }
        }
        return Map.copyOf(findings);
    }

    private record Definition(String title, Concern concern, String rationale) {}
}
