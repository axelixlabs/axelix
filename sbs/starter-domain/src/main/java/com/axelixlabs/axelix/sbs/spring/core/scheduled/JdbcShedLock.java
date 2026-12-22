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
import java.time.format.DateTimeParseException;
import java.util.Calendar;
import java.util.TimeZone;
import java.util.function.Supplier;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockReleaseRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

/**
 * Inspects the shared ShedLock table without acquiring locks. Identifiers come exclusively from the
 * application's provider configuration. Task names and lease details are bound as statement parameters.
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
        this.select = "SELECT " + lockedBy + ", " + lockedAt + ", " + lockUntil + ", CASE WHEN " + lockUntil
                + " > %s THEN 1 ELSE 0 END FROM " + table
                + " WHERE " + name + " = ?";
        this.update = "UPDATE " + table + " SET " + lockUntil + " = %s WHERE " + name + " = ? AND " + lockedBy
                + " = ? AND " + lockedAt + " = ? AND " + lockUntil + " = ? AND " + lockUntil + " > %s";
    }

    ShedLockState read(String name) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            String product = clock == null ? connection.getMetaData().getDatabaseProductName() : null;
            String now = product == null ? "?" : databaseTime(product);
            Calendar calendar = calendar(product);
            try (PreparedStatement query = connection.prepareStatement(String.format(select, now))) {
                int index = 1;
                if (clock != null) {
                    query.setTimestamp(index++, Timestamp.from(clock.get()), calendar);
                }
                query.setString(index, name);
                ShedLockState state =
                        new ShedLockState().name(name).releaseSupported(true).held(false);
                try (ResultSet row = query.executeQuery()) {
                    if (row.next()) {
                        state.lockedBy(row.getString(1))
                                .lockedAt(row.getTimestamp(2, calendar)
                                        .toInstant()
                                        .toString())
                                .lockUntil(row.getTimestamp(3, calendar)
                                        .toInstant()
                                        .toString())
                                .held(row.getInt(4) == 1);
                    }
                }
                return state;
            }
        }
    }

    /**
     * Expire only the confirmed lease. A concurrent acquisition, extension or release makes the update
     * a no-op. Keep the row because ShedLock caches the names of records it has already inserted.
     */
    boolean release(ShedLockReleaseRequest request) throws SQLException {
        if (request.getLockedBy() == null || request.getLockedAt() == null || request.getLockUntil() == null) {
            return false;
        }
        try (Connection connection = dataSource.getConnection()) {
            String product = clock == null ? connection.getMetaData().getDatabaseProductName() : null;
            String now = product == null ? "?" : databaseTime(product);
            Calendar calendar = calendar(product);
            try (PreparedStatement statement = connection.prepareStatement(String.format(update, now, now))) {
                int index = 1;
                Timestamp timestamp = clock == null ? null : Timestamp.from(clock.get());
                if (timestamp != null) {
                    statement.setTimestamp(index++, timestamp, calendar);
                }
                statement.setString(index++, request.getName());
                statement.setString(index++, request.getLockedBy());
                statement.setTimestamp(index++, Timestamp.from(Instant.parse(request.getLockedAt())), calendar);
                statement.setTimestamp(index++, Timestamp.from(Instant.parse(request.getLockUntil())), calendar);
                if (timestamp != null) {
                    statement.setTimestamp(index, timestamp, calendar);
                }
                boolean released = statement.executeUpdate() == 1;
                if (!connection.getAutoCommit()) {
                    connection.commit();
                }
                return released;
            }
        } catch (DateTimeParseException e) {
            return false;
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
