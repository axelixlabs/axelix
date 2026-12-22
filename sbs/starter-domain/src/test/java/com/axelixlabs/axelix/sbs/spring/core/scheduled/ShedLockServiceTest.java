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
import java.util.Optional;
import java.util.TimeZone;
import java.util.UUID;
import java.util.stream.Stream;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockReleaseRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

import static org.assertj.core.api.Assertions.assertThat;

class ShedLockServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:12:00Z");
    private static final String ACQUIRED = "2026-01-01T10:00:00.123456Z";
    private static final String EXPIRY = "2026-01-01T10:30:00Z";
    private static final Runnable TASK = () -> {};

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
        locks = new ShedLockService(task -> task == TASK ? Optional.of("billing.reconcile") : Optional.empty(), store);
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
        void unsupportedProviderLeavesLeaseStateUnknown() throws SQLException {
            // given.
            ShedLockService unsupported = new ShedLockService(task -> Optional.of("billing.reconcile"), null);

            // when.
            Optional<ShedLockState> state = unsupported.read(TASK);

            // then.
            assertThat(state)
                    .contains(new ShedLockState().name("billing.reconcile").releaseSupported(false));
        }

        @Test
        void availableBeforeFirstAcquisition() throws SQLException {
            // given.
            ShedLockState expected = new ShedLockState()
                    .name("billing.reconcile")
                    .releaseSupported(true)
                    .held(false);

            // when.
            Optional<ShedLockState> state = locks.read(TASK);

            // then.
            assertThat(state).contains(expected);
        }

        @Test
        void noStateWithoutSchedulerLock() throws SQLException {
            // given.
            insert(EXPIRY);

            // when.
            Optional<ShedLockState> state = locks.read(() -> {});

            // then.
            assertThat(state).isEmpty();
        }

        @Test
        void availableAtExpiryWithLastOwnerAndFullPrecision() throws SQLException {
            // given.
            insert(NOW.toString());

            // when.
            ShedLockState state = locks.read(TASK).orElseThrow();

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

    private static ShedLockReleaseRequest confirmation() {
        return new ShedLockReleaseRequest()
                .taskId("Billing.run#cron0")
                .name("billing.reconcile")
                .lockedBy("api-02")
                .lockedAt(ACQUIRED)
                .lockUntil(EXPIRY);
    }

    static Stream<Arguments> invalidConfirmations() {
        return Stream.of(
                Arguments.of(confirmation().name("another.lock")),
                Arguments.of(confirmation().lockedBy("api-01")),
                Arguments.of(confirmation().lockedAt("2026-01-01T10:00:00.123455Z")),
                Arguments.of(confirmation().lockUntil("2026-01-01T10:29:00Z")),
                Arguments.of(confirmation().lockedAt("invalid")),
                Arguments.of(new ShedLockReleaseRequest().name("billing.reconcile")));
    }

    @Nested
    class Release {

        @ParameterizedTest
        @MethodSource("com.axelixlabs.axelix.sbs.spring.core.scheduled.ShedLockServiceTest#invalidConfirmations")
        void staleOrMalformedConfirmationLeavesTheLeaseIntact(ShedLockReleaseRequest request) throws SQLException {
            // given.
            insert(EXPIRY);

            // when.
            boolean released = locks.release(TASK, request);

            // then.
            assertThat(released).isFalse();
            assertThat(locks.read(TASK).orElseThrow().getLockUntil()).isEqualTo(EXPIRY);
        }

        @Test
        void refusesReleaseForUnsupportedProvider() throws SQLException {
            // given.
            ShedLockService unsupported = new ShedLockService(task -> Optional.of("billing.reconcile"), null);

            // when.
            boolean released = unsupported.release(TASK, confirmation());

            // then.
            assertThat(released).isFalse();
        }

        @Test
        void cannotReleaseAnotherTasksLock() throws SQLException {
            // given.
            insert(EXPIRY);

            // when.
            boolean released = locks.release(() -> {}, confirmation());

            // then.
            assertThat(released).isFalse();
            assertThat(locks.read(TASK).orElseThrow().getHeld()).isTrue();
        }

        @Test
        void refusesAnAlreadyExpiredLease() throws SQLException {
            // given.
            insert(NOW.toString());

            // when.
            boolean released = locks.release(TASK, confirmation().lockUntil(NOW.toString()));

            // then.
            assertThat(released).isFalse();
        }

        @Test
        void expiresAtProviderTime() throws SQLException {
            // given.
            insert(EXPIRY);

            // when.
            boolean released = locks.release(TASK, confirmation());

            // then.
            assertThat(released).isTrue();
            assertThat(locks.read(TASK).orElseThrow().getLockUntil()).isEqualTo(NOW.toString());
        }
    }
}
