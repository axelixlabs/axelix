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

import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.data.annotation.Id;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

/**
 * An execution of a Spring Batch job reported by a managed instance.
 *
 * @author Nikita Kirillov
 */
@Table("spring_batch_execution_results")
public record SpringBatchExecutionResult(
        @Id @Column("observation_id") String observationId,
        @Column("group_id") String groupId,
        @Column("artifact_id") String artifactId,
        @Column("instance_id") String instanceId,
        @Column("instance_name") String instanceName,
        @Column("bean_name") String beanName,
        @Column("job_name") String jobName,
        @Column("execution_id") long executionId,
        @Column("job_instance_id") long jobInstanceId,
        @Column("status") String status,
        @Column("exit_code") String exitCode,
        @Column("exit_description") String exitDescription,
        @Column("created_at") String createdAt,
        @Column("started_at") @Nullable String startedAt,
        @Column("duration_millis") @Nullable Long durationMillis,
        @Column("received_at_millis") long receivedAtMillis,
        @Column("step_execution_count") int stepExecutionCount,

        // TODO to fix
        @MappedCollection(idColumn = "observation_id", keyColumn = "step_index")
        List<StepExecution> steps)
        implements Persistable<String> {

    @Override
    public String getId() {
        return observationId;
    }

    @Override
    public boolean isNew() {
        return true;
    }

    /**
     * An execution of a step within the reported job execution.
     */
    @Table("spring_batch_step_execution_results")
    public record StepExecution(
            @Column("execution_id") long executionId,
            @Column("step_name") String name,
            @Column("status") String status,
            @Column("exit_code") String exitCode,
            @Column("exit_description") String exitDescription,
            @Column("started_at") @Nullable String startedAt,
            @Column("ended_at") @Nullable String endedAt,
            @Column("read_count") long readCount,
            @Column("write_count") long writeCount,
            @Column("filter_count") long filterCount,
            @Column("read_skip_count") long readSkipCount,
            @Column("process_skip_count") long processSkipCount,
            @Column("write_skip_count") long writeSkipCount,
            @Column("commit_count") long commitCount,
            @Column("rollback_count") long rollbackCount) {}
}
