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
import java.util.Objects;

/**
 * An immutable snapshot of a repository and its inspected methods.
 *
 * @author Mikhail Polivakha
 */
public final class RepositoryProfile {

    private final String beanName;
    private final String repositoryInterface;
    private final String domainType;
    private final List<MethodProfile> methods;

    public RepositoryProfile(
            String beanName, String repositoryInterface, String domainType, List<MethodProfile> methods) {
        this.beanName = beanName;
        this.repositoryInterface = repositoryInterface;
        this.domainType = domainType;
        this.methods = List.copyOf(methods);
    }

    public String beanName() {
        return beanName;
    }

    public String repositoryInterface() {
        return repositoryInterface;
    }

    public String domainType() {
        return domainType;
    }

    public List<MethodProfile> methods() {
        return methods;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RepositoryProfile)) {
            return false;
        }
        RepositoryProfile that = (RepositoryProfile) other;
        return Objects.equals(beanName, that.beanName)
                && Objects.equals(repositoryInterface, that.repositoryInterface)
                && Objects.equals(domainType, that.domainType)
                && Objects.equals(methods, that.methods);
    }

    @Override
    public int hashCode() {
        return Objects.hash(beanName, repositoryInterface, domainType, methods);
    }

    @Override
    public String toString() {
        return "RepositoryProfile[beanName=" + beanName + ", repositoryInterface=" + repositoryInterface
                + ", domainType=" + domainType + ", methods=" + methods + "]";
    }
}
