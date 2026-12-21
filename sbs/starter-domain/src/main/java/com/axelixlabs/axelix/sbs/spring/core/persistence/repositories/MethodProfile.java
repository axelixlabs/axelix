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
 * A repository method identified by its name and parameter types, with its query source and findings.
 *
 * @author Mikhail Polivakha
 */
public final class MethodProfile {

    public enum Source {

        /**
         * Derived from the method name like "findBySomething"
         */
        DERIVED,

        /**
         * JQPL
         */
        JPQL,

        /**
         * Native queries
         */
        NATIVE,

        /**
         * Named Queries. Rare thing but sometimes people use.
         */
        NAMED,

        /**
         * Custom method like default methods and stuff
         */
        CUSTOM,

        /**
         * Defined in Spring Data's own Repository interface
         */
        BUILT_IN
    }

    private final String name;
    private final List<String> parameterTypes;
    private final String returnType;
    private final Source source;
    private final List<Finding> findings;

    public MethodProfile(
            String name, List<String> parameterTypes, String returnType, Source source, List<Finding> findings) {
        this.name = name;
        this.parameterTypes = List.copyOf(parameterTypes);
        this.returnType = returnType;
        this.source = source;
        this.findings = List.copyOf(findings);
    }

    public String name() {
        return name;
    }

    public List<String> parameterTypes() {
        return parameterTypes;
    }

    public String returnType() {
        return returnType;
    }

    public Source source() {
        return source;
    }

    public List<Finding> findings() {
        return findings;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MethodProfile)) {
            return false;
        }
        MethodProfile that = (MethodProfile) other;
        return Objects.equals(name, that.name)
                && Objects.equals(parameterTypes, that.parameterTypes)
                && Objects.equals(returnType, that.returnType)
                && source == that.source
                && Objects.equals(findings, that.findings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, parameterTypes, returnType, source, findings);
    }

    @Override
    public String toString() {
        return "MethodProfile[name=" + name + ", parameterTypes=" + parameterTypes + ", returnType=" + returnType
                + ", source=" + source + ", findings=" + findings + "]";
    }
}
