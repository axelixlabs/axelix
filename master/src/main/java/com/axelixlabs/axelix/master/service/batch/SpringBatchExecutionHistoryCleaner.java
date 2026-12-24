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
package com.axelixlabs.axelix.master.service.batch;

import java.time.Duration;
import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.master.repository.SpringBatchExecutionResultRepository;

/**
 * Deletes Spring-Batch executions outside the configured retention period and per-job limit.
 *
 * @author Nikita Kirillov
 */
@Service
public class SpringBatchExecutionHistoryCleaner {

    private static final Duration RETENTION = Duration.ofDays(30);
    private static final int MAX_EXECUTIONS_PER_JOB = 50;

    private final SpringBatchExecutionResultRepository executionResultRepository;

    public SpringBatchExecutionHistoryCleaner(SpringBatchExecutionResultRepository executionResultRepository) {
        this.executionResultRepository = executionResultRepository;
    }

    @Scheduled(cron = "0 */10 * * * *")
    public void deleteExpiredExecutions() {
        executionResultRepository.deleteReceivedBefore(
                Instant.now().minus(RETENTION).toEpochMilli());
        executionResultRepository.deleteAllButLatest(MAX_EXECUTIONS_PER_JOB);
    }
}
