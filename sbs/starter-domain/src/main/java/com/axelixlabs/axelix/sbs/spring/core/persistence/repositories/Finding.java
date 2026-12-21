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

import org.jspecify.annotations.Nullable;

/**
 * A potential repository problem with the affected collection paths or the caller that triggered the check.
 *
 * @author Mikhail Polivakha
 */
public final class Finding {

    public enum Check {
        PARALLEL_ENTITY_GRAPH_COLLECTIONS,
        PARALLEL_FETCH_JOINS,
        PAGINATION_WITH_COLLECTION_FETCH,
        DERIVED_DELETE,
        UNUSED_PAGE_TOTALS
    }

    private final Check check;
    private final List<String> paths;
    private final @Nullable Caller caller;

    public Finding(Check check, List<String> paths, @Nullable Caller caller) {
        this.check = check;
        this.paths = List.copyOf(paths);
        this.caller = caller;
    }

    public Check check() {
        return check;
    }

    public List<String> paths() {
        return paths;
    }

    public @Nullable Caller caller() {
        return caller;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Finding)) {
            return false;
        }
        Finding that = (Finding) other;
        return check == that.check && Objects.equals(paths, that.paths) && Objects.equals(caller, that.caller);
    }

    @Override
    public int hashCode() {
        return Objects.hash(check, paths, caller);
    }

    @Override
    public String toString() {
        return "Finding[check=" + check + ", paths=" + paths + ", caller=" + caller + "]";
    }
}
