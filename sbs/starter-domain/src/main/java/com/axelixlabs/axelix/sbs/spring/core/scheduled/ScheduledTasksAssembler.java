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

import java.util.List;
import java.util.Map;

import com.axelixlabs.axelix.common.contract.scheduledtask.ServiceScheduledTasks;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

/**
 * Assembles detailed information about scheduled tasks.
 *
 * @param <T> the scheduled task type of the starter.
 * @author Sergey Cherkasov
 */
public interface ScheduledTasksAssembler<T> {

    /**
     * @param tasks the annotated scheduled tasks.
     * @param locksByTaskId lock states for tasks with a resolved ShedLock name.
     * @return assembled {@link ServiceScheduledTasks}.
     */
    ServiceScheduledTasks assemble(List<T> tasks, Map<String, ShedLockState> locksByTaskId);
}
