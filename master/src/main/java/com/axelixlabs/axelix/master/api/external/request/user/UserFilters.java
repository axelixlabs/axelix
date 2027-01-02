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
package com.axelixlabs.axelix.master.api.external.request.user;

import java.util.Set;

import org.springframework.web.bind.annotation.BindParam;

/**
 * Query parameters for the users feed. Omitted filters match all users.
 *
 * @param page zero-based page number, defaults to 0
 * @param size number of users per page, from 1 to 100, defaults to 10
 */
public record UserFilters(
        String search,
        @BindParam("status") Set<String> statuses,
        @BindParam("role") Set<String> roleIds,
        @BindParam("origin") Set<String> origins,
        Integer page,
        Integer size) {

    public UserFilters {
        search = search == null ? "" : search;
        statuses = statuses == null ? Set.of() : statuses;
        roleIds = roleIds == null ? Set.of() : roleIds;
        origins = origins == null ? Set.of() : origins;
        page = page == null ? 0 : page;
        size = size == null ? 10 : size;
    }
}
