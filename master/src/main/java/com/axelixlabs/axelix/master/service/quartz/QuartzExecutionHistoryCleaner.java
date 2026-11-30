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
package com.axelixlabs.axelix.master.service.quartz;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.master.repository.QuartzExecutionResultRepository;

/**
 * Deletes Quartz executions outside the configured retention period and per-job limit.
 *
 * @author Nikita Kirillov
 */
@Service
public class QuartzExecutionHistoryCleaner {

    private final QuartzExecutionResultRepository executionResultRepository;

    @SuppressWarnings("NullAway.Init")
    @Value("${axelix.master.quartz.history.retention:30d}")
    private Duration retention;

    @Value("${axelix.master.quartz.history.max-executions-per-job:50}")
    private int maxExecutionsPerJob;

    public QuartzExecutionHistoryCleaner(QuartzExecutionResultRepository executionResultRepository) {
        this.executionResultRepository = executionResultRepository;
    }

    @Scheduled(cron = "${axelix.master.quartz.history.cleanup.schedule:0 */10 * * * *}")
    public void deleteExpiredExecutions() {
        executionResultRepository.deleteStartedBefore(Instant.now().minus(retention));
        executionResultRepository.deleteAllButLatest(maxExecutionsPerJob);
    }
}
