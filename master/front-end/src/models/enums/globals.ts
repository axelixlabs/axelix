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

/**
 * Possible statuses of the instances
 */
export enum EInstanceStatus {
    /**
     * Instance is UP and running
     */
    UP = "UP",

    /**
     * Instance is not healthy
     */
    DOWN = "DOWN",

    /**
     * We're not sure about the instance's status
     */
    UNKNOWN = "UNKNOWN",
}

export enum EMimeTypes {
    TEXT_PLAIN = "text/plain",
    ZIP = "application/zip",
}

export enum EIgnoredErrors {
    INVALID_JWT_EXCEPTION = "INVALID_JWT_EXCEPTION",
    INVALID_CREDENTIALS = "INVALID_CREDENTIALS",
    LICENSE_ALREADY_ACTIVE = "LICENSE_ALREADY_ACTIVE",
    LICENSE_EXPIRED = "LICENSE_EXPIRED",
    LICENSE_SIGNATURE_INVALID = "LICENSE_SIGNATURE_INVALID",
}

/**
 * Mirrors the {@code EPlatformName} enum on the Master backend. Jackson serializes
 * the enum by its constant name, so the wire values are the upper-cased constants.
 */
export enum EPlatformName {
    SPRING_BOOT = "SPRING_BOOT",
    SPRING_FRAMEWORK = "SPRING_FRAMEWORK",
}

export enum EAuthorities {
    HEAP_DUMP_READ = "heap-dump:read",
    SCHEDULED_TASKS_MODIFY = "scheduled-tasks:write",
    QUARTZ_MODIFY = "quartz:write",
    CACHES_CLEAR = "caches:clear",
    CACHES_TOGGLE = "caches:toggle",
    GARBAGE_COLLECTOR = "gc:manage",
    USERS_VIEW = "users:read",
    LICENSE_ENTER = "license:enter",
    ACCESS_TAGS_MANAGE = "access-tags:manage",
}
