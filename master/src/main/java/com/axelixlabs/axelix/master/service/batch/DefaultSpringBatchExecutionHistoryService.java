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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.repository.SpringBatchExecutionResultRepository;

/**
 * Default implementation of {@link SpringBatchExecutionHistoryService}.
 *
 * @author Nikita Kirillov
 */
@Service
public class DefaultSpringBatchExecutionHistoryService implements SpringBatchExecutionHistoryService {

    private final SpringBatchExecutionResultRepository executionResultRepository;

    public DefaultSpringBatchExecutionHistoryService(SpringBatchExecutionResultRepository executionResultRepository) {
        this.executionResultRepository = executionResultRepository;
    }

    @Override
    public void appendHistory(List<SpringBatchExecutionResult> executions) {
        if (executions.isEmpty()) {
            return;
        }

        List<String> ids = executions.stream()
                .map(SpringBatchExecutionResult::observationId)
                .toList();
        Set<String> seenIds = new HashSet<>(executionResultRepository.findStoredIds(ids));
        executionResultRepository.saveAll(executions.stream()
                .filter(execution -> seenIds.add(execution.observationId()))
                .toList());
    }
}
