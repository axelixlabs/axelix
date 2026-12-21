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
package com.axelixlabs.axelix.sbs.spring.core.persistence.repositories;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RepositoryProfile}.
 *
 * @author Mikhail Polivakha
 */
class RepositoryProfileTest {

    @Test
    void snapshotsTheMethodSignaturesAndFindings() {
        // given.
        List<String> paths = new ArrayList<>(List.of("orders", "addresses"));
        List<Finding> findings =
                new ArrayList<>(List.of(new Finding(Finding.Check.PARALLEL_ENTITY_GRAPH_COLLECTIONS, paths)));
        List<String> parameters = new ArrayList<>(List.of("java.lang.String"));
        MethodProfile method =
                new MethodProfile("findByName", parameters, "Customer", MethodProfile.Source.DERIVED, findings);
        List<MethodProfile> methods = new ArrayList<>(List.of(method));
        RepositoryProfile profile = new RepositoryProfile("customers", "CustomerRepository", "Customer", methods);

        // when.
        methods.clear();
        parameters.clear();
        findings.clear();
        paths.clear();

        // then.
        assertThat(profile.methods()).containsExactly(method);
        assertThat(method.parameterTypes()).containsExactly("java.lang.String");
        assertThat(method.findings())
                .singleElement()
                .satisfies(finding -> assertThat(finding.paths()).containsExactly("orders", "addresses"));
        assertThatThrownBy(() -> profile.methods().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void comparesProfilesByValueIncludingTheCollectionPath() {
        // given.
        RepositoryProfile original = profileWithPath("orders");

        // when.
        RepositoryProfile same = profileWithPath("orders");
        RepositoryProfile different = profileWithPath("tags");

        // then.
        assertThat(same).isEqualTo(original).hasSameHashCodeAs(original);
        assertThat(different).isNotEqualTo(original);
    }

    private static RepositoryProfile profileWithPath(String path) {
        Finding finding = new Finding(Finding.Check.PAGINATION_WITH_COLLECTION_FETCH, List.of(path));
        MethodProfile method = new MethodProfile(
                "findAll", List.of("Pageable"), "Page<Customer>", MethodProfile.Source.BUILT_IN, List.of(finding));
        return new RepositoryProfile("customers", "CustomerRepository", "Customer", List.of(method));
    }
}
