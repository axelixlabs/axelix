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

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.axelixlabs.axelix.master.domain.QuartzExecutionResult;

/**
 * Repository for Quartz job execution history.
 *
 * @author Nikita Kirillov
 */
@Repository
public interface QuartzExecutionResultRepository extends ListCrudRepository<QuartzExecutionResult, String> {

    /**
     * @return the ids from the given collection that are already stored.
     */
    @Query("SELECT id FROM quartz_execution_results WHERE id IN (:ids)")
    Set<String> findStoredIds(Collection<String> ids);

    /**
     * @return the executions of the job, ordered from the most recent to the oldest.
     */
    @Query("""
        SELECT * FROM quartz_execution_results
        WHERE group_id = :groupId AND artifact_id = :artifactId
          AND scheduler_name = :schedulerName AND job_name = :jobName AND job_group = :jobGroup
        ORDER BY started_at DESC, id DESC
        """)
    List<QuartzExecutionResult> findHistory(
            @Param("groupId") String groupId,
            @Param("artifactId") String artifactId,
            @Param("schedulerName") String schedulerName,
            @Param("jobName") String jobName,
            @Param("jobGroup") String jobGroup);

    /**
     * Deletes the history of the job across all instances of the application.
     *
     * @return the number of deleted executions.
     */
    @Modifying
    @Query("""
        DELETE FROM quartz_execution_results
        WHERE group_id = :groupId AND artifact_id = :artifactId
          AND scheduler_name = :schedulerName AND job_name = :jobName AND job_group = :jobGroup
        """)
    int deleteHistory(
            @Param("groupId") String groupId,
            @Param("artifactId") String artifactId,
            @Param("schedulerName") String schedulerName,
            @Param("jobName") String jobName,
            @Param("jobGroup") String jobGroup);

    /**
     * @return the number of deleted executions.
     */
    @Modifying
    @Query("DELETE FROM quartz_execution_results WHERE started_at < :threshold")
    int deleteStartedBefore(@Param("threshold") Instant threshold);

    /**
     * Deletes all executions except the latest ones for each job of each scheduler and application.
     *
     * @param maxExecutionsPerJob the number of latest executions to keep for each job.
     * @return the number of deleted executions.
     */
    @Modifying
    @Query("""
        DELETE FROM quartz_execution_results
        WHERE id IN (
            SELECT id FROM (
                SELECT id,
                       ROW_NUMBER() OVER (
                           PARTITION BY group_id, artifact_id, scheduler_name, job_name, job_group
                           ORDER BY started_at DESC, id DESC) AS position
                FROM quartz_execution_results
            ) ranked
            WHERE position > :maxExecutionsPerJob
        )
        """)
    int deleteAllButLatest(@Param("maxExecutionsPerJob") int maxExecutionsPerJob);

    /**
     * @return the execution counts by job name and group across the application's instances.
     */
    @Query("""
        SELECT job_name, job_group, COUNT(*) AS total,
               COALESCE(SUM(CASE WHEN success THEN 1 ELSE 0 END), 0) AS successful
        FROM quartz_execution_results
        WHERE group_id = :groupId AND artifact_id = :artifactId
          AND scheduler_name = :schedulerName AND job_name IN (:jobNames)
        GROUP BY job_name, job_group
        """)
    List<QuartzJobExecutionStats> getExecutionStats(
            @Param("groupId") String groupId,
            @Param("artifactId") String artifactId,
            @Param("schedulerName") String schedulerName,
            @Param("jobNames") Collection<String> jobNames);

    record QuartzJobExecutionStats(String jobName, String jobGroup, long total, long successful) {}
}
