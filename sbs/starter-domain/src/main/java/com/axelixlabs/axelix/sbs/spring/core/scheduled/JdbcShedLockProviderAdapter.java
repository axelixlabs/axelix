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
package com.axelixlabs.axelix.sbs.spring.core.scheduled;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.TimeZone;
import java.util.function.Supplier;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;

/**
 * Reads a JdbcTemplateLockProvider's configuration once, without linking the starter to a particular
 * ShedLock API. In ShedLock 7 the return type of getColumnNames() moved to SqlConfiguration.
 */
public final class JdbcShedLockProviderAdapter {

    private JdbcShedLockProviderAdapter() {}

    /**
     * @param provider the application's single JdbcTemplateLockProvider
     * @param clock ShedLock's application clock
     * @return the configured store, or null if the provider configuration cannot be read safely
     */
    public static @Nullable JdbcShedLock fromProvider(Object provider, Supplier<Instant> clock) {
        try {
            // ShedLock exposes neither field publicly. Never guess the data source or table.
            Object accessor = field(provider, "storageAccessor");
            Object config = accessor == null ? null : field(accessor, "configuration");
            if (config == null) {
                return null;
            }
            Object jdbcTemplate = required(config, "getJdbcTemplate");
            Object columns = required(config, "getColumnNames");
            return new JdbcShedLock(
                    (DataSource) required(jdbcTemplate, "getDataSource"),
                    (TimeZone) config.getClass().getMethod("getTimeZone").invoke(config),
                    (boolean) required(config, "getUseDbTime") ? null : clock,
                    (String) required(config, "getTableName"),
                    (String) required(columns, "getName"),
                    (String) required(columns, "getLockedBy"),
                    (String) required(columns, "getLockedAt"),
                    (String) required(columns, "getLockUntil"));
        } catch (ReflectiveOperationException | ClassCastException | SecurityException | LinkageError incompatible) {
            return null;
        }
    }

    private static @Nullable Object field(Object target, String name) throws IllegalAccessException {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                return field.trySetAccessible() ? field.get(target) : null;
            } catch (NoSuchFieldException ignored) {
                // The provider inherits storageAccessor from StorageBasedLockProvider.
            }
        }
        return null;
    }

    private static Object required(Object target, String getter) throws ReflectiveOperationException {
        Object value = target.getClass().getMethod(getter).invoke(target);
        if (value == null || (value instanceof String && ((String) value).isBlank())) {
            throw new ReflectiveOperationException(getter);
        }
        return value;
    }
}
