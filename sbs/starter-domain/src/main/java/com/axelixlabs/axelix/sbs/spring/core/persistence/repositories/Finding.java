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
 * A potential repository problem and any affected collection paths.
 *
 * @author Mikhail Polivakha
 */
public final class Finding {

    public enum Check {
        PARALLEL_ENTITY_GRAPH_COLLECTIONS,
        PARALLEL_FETCH_JOINS,
        PAGINATION_WITH_COLLECTION_FETCH,
        DERIVED_DELETE
    }

    private final Check check;
    private final List<String> paths;

    public Finding(Check check, List<String> paths) {
        this.check = check;
        this.paths = List.copyOf(paths);
    }

    public Check check() {
        return check;
    }

    public List<String> paths() {
        return paths;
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
        return check == that.check && Objects.equals(paths, that.paths);
    }

    @Override
    public int hashCode() {
        return Objects.hash(check, paths);
    }

    @Override
    public String toString() {
        return "Finding[check=" + check + ", paths=" + paths + "]";
    }
}
