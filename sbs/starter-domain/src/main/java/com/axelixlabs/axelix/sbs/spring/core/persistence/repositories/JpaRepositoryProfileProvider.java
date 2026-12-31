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

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.metadata.JpaRepositories;
import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryCheck;
import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryFinding;
import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryMethod;
import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryMethodSource;
import com.axelixlabs.axelix.common.contract.metadata.JpaRepositoryProfile;
import com.axelixlabs.axelix.sbs.spring.core.log.Logger;

/**
 * Converts the repositories initialized at registration time into persistence insights.
 *
 * @author Mikhail Polivakha
 */
public final class JpaRepositoryProfileProvider {

    private final Supplier<List<RepositoryProfile>> scanner;
    private final Logger logger;

    public JpaRepositoryProfileProvider(Supplier<List<RepositoryProfile>> scanner, Logger logger) {
        this.scanner = scanner;
        this.logger = logger;
    }

    /**
     * @return the inspected repositories, or {@code null} if inspection failed.
     */
    public @Nullable JpaRepositories getRepositories() {
        try {
            return new JpaRepositories()
                    .repositories(scanner.get().stream()
                            .map(JpaRepositoryProfileProvider::repository)
                            .collect(Collectors.toList()));
        } catch (RuntimeException | LinkageError e) {
            logger.info("Failed to inspect Spring Data JPA repositories, registering without them", e);
            return null;
        }
    }

    private static JpaRepositoryProfile repository(RepositoryProfile repository) {
        return new JpaRepositoryProfile()
                .beanName(repository.beanName())
                .repositoryInterface(repository.repositoryInterface())
                .domainType(repository.domainType())
                .methods(repository.methods().stream()
                        .map(JpaRepositoryProfileProvider::method)
                        .collect(Collectors.toList()));
    }

    private static JpaRepositoryMethod method(MethodProfile method) {
        return new JpaRepositoryMethod()
                .name(method.name())
                .parameterTypes(method.parameterTypes())
                .returnType(method.returnType())
                .source(JpaRepositoryMethodSource.valueOf(method.source().name()))
                .findings(method.findings().stream()
                        .map(finding -> new JpaRepositoryFinding()
                                .check(JpaRepositoryCheck.valueOf(
                                        finding.check().name()))
                                .paths(finding.paths()))
                        .collect(Collectors.toList()));
    }
}
