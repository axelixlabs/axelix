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
import java.util.Optional;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockReleaseRequest;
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
     * @return empty for an unguarded task, or the lock name and available provider details.
     */
    public Optional<ShedLockState> read(Runnable task) throws SQLException {
        Optional<String> name = lockName.apply(task);
        if (name.isEmpty()) {
            return Optional.empty();
        }
        if (store == null) {
            return Optional.of(new ShedLockState().name(name.get()).releaseSupported(false));
        }
        return Optional.of(store.read(name.get()));
    }

    /**
     * @return true only if the task's provider supports release and the confirmed lease was still held.
     */
    public boolean release(Runnable task, ShedLockReleaseRequest request) throws SQLException {
        return store != null
                && lockName.apply(task)
                        .filter(name -> name.equals(request.getName()))
                        .isPresent()
                && store.release(request);
    }
}
