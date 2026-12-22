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
import java.time.Duration;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.endpoint.web.annotation.RestControllerEndpoint;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskCronExpressionModifyRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskDisableRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskEnableRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskExecuteRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ScheduledTaskIntervalModifyRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ServiceScheduledTasks;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockReleaseRequest;
import com.axelixlabs.axelix.common.contract.scheduledtask.ShedLockState;

/**
 * Custom actuator endpoint that provides information about {@link Scheduled @Scheduled} tasks.
 *
 * @since 14.10.2025
 * @author Nikita Kirillov
 * @author Mikhail Polivakha
 * @author Sergey Cherkasov
 */
@RestControllerEndpoint(id = "axelix-scheduled-tasks")
public class AxelixScheduledTasksEndpoint {

    private final ScheduledTaskService taskService;
    private final ScheduledTasksAssembler scheduledTasksAssembler;
    private final ObjectProvider<ShedLockService> shedLock;

    public AxelixScheduledTasksEndpoint(
            ScheduledTaskService taskService,
            ScheduledTasksAssembler scheduledTasksAssembler,
            ObjectProvider<ShedLockService> shedLock) {
        this.taskService = taskService;
        this.scheduledTasksAssembler = scheduledTasksAssembler;
        this.shedLock = shedLock;
    }

    @GetMapping
    public ServiceScheduledTasks getScheduledTasks() {
        return scheduledTasksAssembler.assemble();
    }

    @GetMapping("/shedlock")
    public ResponseEntity<ShedLockState> getShedLock(@RequestParam("taskId") String taskId) throws SQLException {
        Optional<ScheduledAnnotationRunnable> task = taskService.find(taskId);
        if (task.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        ShedLockService locks = shedLock.getIfAvailable();
        if (locks == null) {
            return ResponseEntity.noContent().build();
        }
        return locks.read(task.get().schedulable())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/shedlock/release")
    public ResponseEntity<Void> releaseShedLock(@RequestBody ShedLockReleaseRequest request) throws SQLException {
        ShedLockService locks = shedLock.getIfAvailable();
        String name = request.getName();
        if (locks == null || !locks.isReleaseSupported() || name == null || name.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        // The lock table may be shared with other applications.
        boolean managed = taskService.getAll().stream()
                .map(ScheduledAnnotationRunnable::schedulable)
                .map(locks::lockName)
                .flatMap(Optional::stream)
                .anyMatch(name::equals);
        if (!managed || !locks.release(name)) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/enable")
    public ResponseEntity<Void> enableTask(@RequestBody ScheduledTaskEnableRequest request) {
        try {
            taskService.enableTask(request.getTrigger());
            return ResponseEntity.noContent().build();
            // TODO: We need to revisit exception handling here
        } catch (ScheduledTaskNotFoundException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/disable")
    public ResponseEntity<Void> disableTask(
            @RequestBody ScheduledTaskDisableRequest request,
            @RequestParam(value = "force", defaultValue = "false") boolean force) {
        try {
            taskService.disableTask(request.getTrigger(), force);
            return ResponseEntity.noContent().build();
            // TODO: We need to revisit exception handling here
        } catch (ScheduledTaskNotFoundException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/modify/cron-expression")
    public ResponseEntity<Void> modifyCronExpression(@RequestBody ScheduledTaskCronExpressionModifyRequest request) {
        try {
            taskService.modifyCronExpression(request.getTrigger(), request.getCronExpression());
            return ResponseEntity.noContent().build();
            // TODO: We need to revisit exception handling here
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/modify/interval")
    public ResponseEntity<Void> modifyInterval(@RequestBody ScheduledTaskIntervalModifyRequest request) {
        try {
            taskService.modifyInterval(request.getTrigger(), Duration.ofMillis(request.getInterval()));
            return ResponseEntity.noContent().build();
            // TODO: We need to revisit exception handling here
        } catch (ScheduledTaskNotFoundException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/execute")
    public ResponseEntity<Void> executeScheduledTask(@RequestBody ScheduledTaskExecuteRequest request) {
        try {
            taskService.executeScheduledTask(request.getTrigger());
            return ResponseEntity.noContent().build();
            // TODO: We need to revisit exception handling here
        } catch (ScheduledTaskNotFoundException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
