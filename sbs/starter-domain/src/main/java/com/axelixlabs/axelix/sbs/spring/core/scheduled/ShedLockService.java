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

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

/**
 * Resolves the lock configured for a scheduled task even when its provider cannot be managed.
 */
public final class ShedLockService {

    private final Function<Runnable, Optional<String>> lockName;
    private final @Nullable JdbcShedLock store;

    public ShedLockService(Function<Runnable, Optional<String>> lockName, @Nullable JdbcShedLock store) {
        this.lockName = lockName;
        this.store = store;
    }

    /**
     * Resolve the lock names once per task and read each shared lease only once.
     * Tasks without a lock are absent from the result.
     */
    public Map<String, ShedLockState> read(Map<String, Runnable> tasks) {
        Map<String, ShedLockState> byTask = new HashMap<>();
        Map<String, ShedLockState> byName = new HashMap<>();
        tasks.forEach((id, task) -> resolveName(task).ifPresent(name -> {
            ShedLockState state = byName.computeIfAbsent(
                    name, key -> new ShedLockState().name(key).releaseSupported(store != null));
            byTask.put(id, state);
        }));

        if (store != null && !byName.isEmpty()) {
            try {
                store.populate(byName);
            } catch (SQLException e) {
                // A failed inspection must not hide the scheduled tasks or imply that a lock is free.
                byName.values().forEach(state -> state.held(null));
            }
        }
        return byTask;
    }

    private Optional<String> resolveName(Runnable task) {
        try {
            return lockName.apply(task);
        } catch (RuntimeException e) {
            // A dynamic lock name may depend on context available only during execution.
            return Optional.empty();
        }
    }

    /**
     * Force release the current holder, even if ownership changed since the lock was displayed.
     *
     * @return true if an active lock was released.
     */
    public boolean release(String name) throws SQLException {
        return store != null && store.release(name);
    }
}
