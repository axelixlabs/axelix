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
package com.axelixlabs.axelix.master.domain;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import org.springframework.data.annotation.Id;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionType;

/** An execution of a Quartz job reported by a managed instance.
 *
 * @author Nikita Kirillov
 */
@Table("quartz_execution_results")
public record QuartzExecutionResult(
        @Id String id,
        @Column("group_id") String groupId,
        @Column("artifact_id") String artifactId,
        @Column("instance_id") String instanceId,
        @Column("instance_name") String instanceName,
        @Column("scheduler_name") String schedulerName,
        @Column("job_name") String jobName,
        @Column("job_group") String jobGroup,
        @Column("trigger_name") String triggerName,
        @Column("trigger_group") String triggerGroup,
        @Column("started_at") Instant startedAt,
        @Column("duration_millis") long durationMillis,
        boolean success,
        @Column("error_type") @Nullable String errorType,
        @Column("error_message") @Nullable String errorMessage,
        @Column("execution_type") QuartzJobExecutionType type)
        implements Persistable<String> {

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return true;
    }
}
