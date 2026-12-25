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
package com.axelixlabs.axelix.master.repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;

/**
 * Repository for Spring Batch job execution history.
 *
 * @author Nikita Kirillov
 */
@Repository
public interface SpringBatchExecutionResultRepository extends ListCrudRepository<SpringBatchExecutionResult, String> {

    /**
     * @return the observation IDs from the given collection that are already stored.
     */
    @Query("SELECT observation_id FROM spring_batch_execution_results WHERE observation_id IN (:ids)")
    Set<String> findStoredIds(Collection<String> ids);

    /**
     * @return the observation IDs of the job's executions, ordered from the most recent to the oldest. New reports
     *     contain UTC start timestamps; legacy timestamps without a time zone retain their original ordering.
     */
    @Query("""
        SELECT observation_id FROM spring_batch_execution_results
        WHERE group_id = :groupId AND artifact_id = :artifactId
          AND bean_name = :beanName AND job_name = :jobName
        ORDER BY COALESCE(started_at, created_at) DESC,
                 received_at_millis DESC, observation_id DESC
        """)
    List<String> findHistoryIds(
            @Param("groupId") String groupId,
            @Param("artifactId") String artifactId,
            @Param("beanName") String beanName,
            @Param("jobName") String jobName);

    /**
     * @return the number of job executions received before the threshold that were deleted.
     */
    @Modifying
    @Query("DELETE FROM spring_batch_execution_results WHERE received_at_millis < :threshold")
    int deleteReceivedBefore(@Param("threshold") long threshold);

    /**
     * Deletes all executions except the latest ones for each job and application.
     * @param maxExecutionsPerJob the number of latest executions to keep for each job.
     * @return the number of deleted job executions.
     */
    @Modifying
    @Query("""
        DELETE FROM spring_batch_execution_results
        WHERE observation_id IN (
            SELECT observation_id FROM (
                SELECT observation_id,
                       ROW_NUMBER() OVER (
                           PARTITION BY group_id, artifact_id, bean_name, job_name
                           ORDER BY COALESCE(started_at, created_at) DESC,
                                    received_at_millis DESC, observation_id DESC
                       ) AS position
                FROM spring_batch_execution_results
            ) ranked
            WHERE position > :maxExecutionsPerJob
        )
        """)
    int deleteAllButLatest(@Param("maxExecutionsPerJob") int maxExecutionsPerJob);
}
