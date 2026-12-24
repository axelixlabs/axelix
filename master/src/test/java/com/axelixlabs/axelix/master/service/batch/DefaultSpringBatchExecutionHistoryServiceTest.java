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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import com.axelixlabs.axelix.master.domain.SpringBatchExecutionResult;
import com.axelixlabs.axelix.master.repository.SpringBatchExecutionResultRepository;
import com.axelixlabs.axelix.master.utils.database.DatabaseMatrixTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link DefaultSpringBatchExecutionHistoryService}.
 *
 * @author Nikita Kirillov
 */
@DatabaseMatrixTest
class DefaultSpringBatchExecutionHistoryServiceTest {

    @Autowired
    private SpringBatchExecutionHistoryService subject;

    @Autowired
    private SpringBatchExecutionResultRepository repository;

    @AfterEach
    void cleanup() {
        repository.deleteAll();
    }

    @Test
    void appendHistory_shouldStoreOnlyNewObservations() {
        // given.
        SpringBatchExecutionResult stored = execution("stored");
        SpringBatchExecutionResult first = execution("first");
        SpringBatchExecutionResult duplicate = execution("first");
        SpringBatchExecutionResult newExecution = execution("new");
        subject.appendHistory(List.of(stored));

        // when.
        subject.appendHistory(List.of(stored, first, duplicate, newExecution));

        // then.
        assertThat(repository.findAll())
                .extracting(SpringBatchExecutionResult::observationId)
                .containsExactlyInAnyOrder("stored", "first", "new");
    }

    private static SpringBatchExecutionResult execution(String observationId) {
        return new SpringBatchExecutionResult(
                observationId,
                "group",
                "app",
                "instance",
                "instance-name",
                "job",
                "job",
                1L,
                1L,
                "COMPLETED",
                "COMPLETED",
                "",
                "2026-09-27T10:00:00",
                null,
                null,
                1L,
                0,
                List.of());
    }
}
