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
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.TimeZone;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

import static org.assertj.core.api.Assertions.assertThat;

class ShedLockServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:12:00Z");
    private static final String ACQUIRED = "2026-01-01T10:00:00.123456Z";
    private static final String EXPIRY = "2026-01-01T10:30:00Z";
    private static final Runnable TASK = () -> {};
    private static final Runnable PENDING = () -> {};
    private static final Map<String, Runnable> TASKS = Map.of("task", TASK);

    private Connection connection;
    private ShedLockService locks;

    @BeforeEach
    void setUp() throws SQLException {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID());
        connection = source.getConnection();
        try (var statement = connection.createStatement()) {
            statement.execute(
                    "CREATE TABLE locks (id VARCHAR PRIMARY KEY, holder VARCHAR, acquired TIMESTAMP(6), expires TIMESTAMP(6))");
        }
        JdbcShedLock store = new JdbcShedLock(
                source, TimeZone.getTimeZone("UTC"), () -> NOW, "locks", "id", "holder", "acquired", "expires");
        Map<Runnable, String> names = Map.of(TASK, "billing.reconcile", PENDING, "pending");
        locks = new ShedLockService(task -> Optional.ofNullable(names.get(task)), store);
    }

    @AfterEach
    void close() throws SQLException {
        connection.close();
    }

    private void insert(String expiry) throws SQLException {
        try (var statement =
                connection.prepareStatement("INSERT INTO locks VALUES ('billing.reconcile', 'api-02', ?, ?)")) {
            statement.setObject(1, LocalDateTime.ofInstant(Instant.parse(ACQUIRED), ZoneOffset.UTC));
            statement.setObject(2, LocalDateTime.ofInstant(Instant.parse(expiry), ZoneOffset.UTC));
            statement.executeUpdate();
        }
    }

    @Nested
    class Read {

        @Test
        void unsupportedProviderLeavesLeaseStateUnknown() {
            // given.
            ShedLockService unsupported = new ShedLockService(task -> Optional.of("billing.reconcile"), null);

            // when.
            var states = unsupported.read(TASKS);

            // then.
            assertThat(states)
                    .containsEntry(
                            "task",
                            new ShedLockState().name("billing.reconcile").releaseSupported(false));
        }

        @Test
        void availableBeforeFirstAcquisition() {
            // given.
            ShedLockState expected = new ShedLockState()
                    .name("billing.reconcile")
                    .releaseSupported(true)
                    .held(false);

            // when.
            var states = locks.read(TASKS);

            // then.
            assertThat(states).containsEntry("task", expected);
        }

        @Test
        void noStateWithoutSchedulerLock() throws SQLException {
            // given.
            insert(EXPIRY);

            // when.
            var states = locks.read(Map.of("plain", () -> {}));

            // then.
            assertThat(states).isEmpty();
        }

        @Test
        void readsSharedAndUnacquiredLocksAlongsideUnguardedTasks() throws SQLException {
            // given.
            insert(EXPIRY);
            Map<String, Runnable> tasks = Map.of("first", TASK, "second", TASK, "plain", () -> {}, "pending", PENDING);

            // when.
            var states = locks.read(tasks);

            // then.
            assertThat(states).containsOnlyKeys("first", "second", "pending");
            assertThat(states.get("first").getHeld()).isTrue();
            assertThat(states.get("second")).isEqualTo(states.get("first"));
            assertThat(states.get("pending").getHeld()).isFalse();
        }

        @Test
        void unresolvedLockNameDoesNotHideOtherTasks() {
            // given.
            ShedLockService service = new ShedLockService(
                    task -> {
                        if (task == TASK) {
                            throw new IllegalArgumentException();
                        }
                        return Optional.of("pending");
                    },
                    null);

            // when.
            var states = service.read(Map.of("unresolved", TASK, "pending", PENDING));

            // then.
            assertThat(states).containsOnlyKeys("pending");
        }

        @Test
        void preservesTheLockNameWhenTheStoreIsUnavailable() throws SQLException {
            // given.
            try (var statement = connection.createStatement()) {
                statement.execute("DROP TABLE locks");
            }

            // when.
            var states = locks.read(TASKS);

            // then.
            assertThat(states.get("task").getName()).isEqualTo("billing.reconcile");
            assertThat(states.get("task").getHeld()).isNull();
        }

        @Test
        void availableAtExpiryWithLastOwnerAndFullPrecision() throws SQLException {
            // given.
            insert(NOW.toString());

            // when.
            ShedLockState state = locks.read(TASKS).get("task");

            // then.
            assertThat(state)
                    .isEqualTo(new ShedLockState()
                            .name("billing.reconcile")
                            .releaseSupported(true)
                            .held(false)
                            .lockedBy("api-02")
                            .lockedAt(ACQUIRED)
                            .lockUntil(NOW.toString()));
        }
    }

    @Nested
    class Release {

        @Test
        void refusesAnUnknownLock() throws SQLException {
            // given.
            insert(EXPIRY);

            // when.
            boolean released = locks.release("another.lock");

            // then.
            assertThat(released).isFalse();
            assertThat(locks.read(TASKS).get("task").getLockUntil()).isEqualTo(EXPIRY);
        }

        @Test
        void refusesReleaseForUnsupportedProvider() throws SQLException {
            // given.
            ShedLockService unsupported = new ShedLockService(task -> Optional.of("billing.reconcile"), null);

            // when.
            boolean released = unsupported.release("billing.reconcile");

            // then.
            assertThat(released).isFalse();
        }

        @Test
        void refusesAnAlreadyExpiredLease() throws SQLException {
            // given.
            insert(NOW.toString());

            // when.
            boolean released = locks.release("billing.reconcile");

            // then.
            assertThat(released).isFalse();
        }

        @Test
        void releasesCurrentOwnerEvenWhenTheLeaseChangedSinceDisplay() throws SQLException {
            // given.
            insert(EXPIRY);
            ShedLockState displayed = locks.read(TASKS).get("task");
            try (var statement = connection.createStatement()) {
                statement.executeUpdate(
                        "UPDATE locks SET holder = 'api-03', acquired = TIMESTAMP '2026-01-01 10:11:00', "
                                + "expires = TIMESTAMP '2026-01-01 11:00:00' WHERE id = 'billing.reconcile'");
            }

            // when.
            boolean released = locks.release(displayed.getName());

            // then.
            assertThat(released).isTrue();
            ShedLockState available = locks.read(TASKS).get("task");
            assertThat(available.getHeld()).isFalse();
            assertThat(available.getLockedBy()).isEqualTo("api-03");
            assertThat(available.getLockedAt()).isEqualTo("2026-01-01T10:11:00Z");
            assertThat(available.getLockUntil()).isEqualTo(NOW.toString());
        }
    }
}
