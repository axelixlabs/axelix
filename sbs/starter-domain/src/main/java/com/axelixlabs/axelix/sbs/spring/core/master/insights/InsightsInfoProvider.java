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
package com.axelixlabs.axelix.sbs.spring.core.master.insights;

import java.util.List;

import com.axelixlabs.axelix.common.contract.metadata.BatchJobExecution;
import com.axelixlabs.axelix.common.contract.metadata.Insights;
import com.axelixlabs.axelix.common.contract.metadata.QuartzJobExecutionResult;
import com.axelixlabs.axelix.common.contract.metadata.ScheduledTaskExecution;
import com.axelixlabs.axelix.common.contract.metadata.TransactionAggregatedProfile;

/**
 * Provides insights discovered for the current service instance.
 *
 * @author Sergey Cherkasov
 * @author Mikhail Polivakha
 * @author Vyacheslav Yanin
 */
public interface InsightsInfoProvider {

    /**
     * @return the actual insight information.
     */
    Insights getInsight();

    /**
     * @return the aggregated information about the transactions inside the instance.
     */
    List<TransactionAggregatedProfile> getTransactions();

    /**
     * @return the latest scheduled task executions, at most the configured number per task.
     */
    List<ScheduledTaskExecution> getScheduledTaskExecutions();

    /**
     * @return the latest completed Quartz job executions observed by this starter instance.
     */
    List<QuartzJobExecutionResult> getQuartzExecutionHistory();

    /**
     * Returns the completed Spring Batch executions kept by this starter instance.
     */
    default List<BatchJobExecution> getSpringBatchExecutionHistory() {
        return List.of();
    }
}
