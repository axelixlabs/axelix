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

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Calendar;
import java.util.Collections;
import java.util.Map;
import java.util.TimeZone;
import java.util.function.Supplier;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

/**
 * Inspects the shared ShedLock table without acquiring locks. Identifiers come exclusively from the
 * application's provider configuration. Lock names are bound as statement parameters.
 */
public final class JdbcShedLock {

    private final DataSource dataSource;
    private final @Nullable TimeZone timeZone;
    private final @Nullable Supplier<Instant> clock;
    private final String select;
    private final String update;

    /**
     * @param clock the provider's application clock, or null when the provider uses database time.
     */
    public JdbcShedLock(
            DataSource dataSource,
            @Nullable TimeZone timeZone,
            @Nullable Supplier<Instant> clock,
            String table,
            String name,
            String lockedBy,
            String lockedAt,
            String lockUntil) {
        this.dataSource = dataSource;
        this.timeZone = timeZone;
        this.clock = clock;
        this.select = "SELECT " + name + ", " + lockedBy + ", " + lockedAt + ", " + lockUntil
                + ", CASE WHEN " + lockUntil + " > %s THEN 1 ELSE 0 END FROM " + table
                + " WHERE " + name + " IN (%s)";
        this.update =
                "UPDATE " + table + " SET " + lockUntil + " = %s WHERE " + name + " = ? AND " + lockUntil + " > %s";
    }

    void populate(Map<String, ShedLockState> locks) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            String product = clock == null ? connection.getMetaData().getDatabaseProductName() : null;
            String now = product == null ? "?" : databaseTime(product);
            Calendar calendar = calendar(product);
            String placeholders = String.join(", ", Collections.nCopies(locks.size(), "?"));
            try (PreparedStatement query = connection.prepareStatement(String.format(select, now, placeholders))) {
                int index = 1;
                if (clock != null) {
                    query.setTimestamp(index++, Timestamp.from(clock.get()), calendar);
                }
                for (String name : locks.keySet()) {
                    query.setString(index++, name);
                }
                try (ResultSet rows = query.executeQuery()) {
                    while (rows.next()) {
                        ShedLockState state = locks.get(rows.getString(1));
                        if (state == null) {
                            continue;
                        }
                        state.lockedBy(rows.getString(2))
                                .lockedAt(rows.getTimestamp(3, calendar)
                                        .toInstant()
                                        .toString())
                                .lockUntil(rows.getTimestamp(4, calendar)
                                        .toInstant()
                                        .toString())
                                .held(rows.getInt(5) == 1);
                    }
                }
                // A configured lock has no row until its first acquisition.
                locks.values().stream().filter(state -> state.getHeld() == null).forEach(state -> state.held(false));
            }
        }
    }

    // Keep the row because ShedLock caches the names of records it has already inserted.
    boolean release(String name) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            String now = clock == null ? databaseTime(connection.getMetaData().getDatabaseProductName()) : "?";
            try (PreparedStatement statement = connection.prepareStatement(String.format(update, now, now))) {
                if (clock == null) {
                    statement.setString(1, name);
                } else {
                    Timestamp timestamp = Timestamp.from(clock.get());
                    Calendar calendar = calendar(null);
                    statement.setTimestamp(1, timestamp, calendar);
                    statement.setString(2, name);
                    statement.setTimestamp(3, timestamp, calendar);
                }
                boolean released = statement.executeUpdate() == 1;
                if (!connection.getAutoCommit()) {
                    connection.commit();
                }
                return released;
            }
        }
    }

    private Calendar calendar(@Nullable String product) {
        if (timeZone != null) {
            return Calendar.getInstance(timeZone);
        }
        if (product == null || "H2".equals(product) || "HSQL Database Engine".equals(product)) {
            return Calendar.getInstance();
        }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC"));
    }

    // Match the UTC expressions used by ShedLock's usingDbTime() providers.
    private static String databaseTime(String product) {
        switch (product) {
            case "PostgreSQL":
            case "CockroachDB":
                return "timezone('utc', CURRENT_TIMESTAMP)";
            case "MySQL":
            case "MariaDB":
                return "UTC_TIMESTAMP(3)";
            case "Microsoft SQL Server":
                return "SYSUTCDATETIME()";
            case "Oracle":
                return "SYS_EXTRACT_UTC(SYSTIMESTAMP)";
            default:
                return product.startsWith("DB2") ? "(CURRENT TIMESTAMP - CURRENT TIMEZONE)" : "CURRENT_TIMESTAMP(3)";
        }
    }
}
