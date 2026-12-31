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
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { ExecutionsTable } from "@/components";
import type { ISpringBatchStepExecution } from "@/models";

import { StepCells } from "./StepCells";
import { StepDetails } from "./StepDetails";
import styles from "./styles.module.css";

interface IProps {
    stepExecutions: ISpringBatchStepExecution[];
}

const STEPS_PAGE_SIZE = 5;

export const StepExecutions = ({ stepExecutions }: IProps) => {
    const { t } = useTranslation();

    const [page, setPage] = useState(1);

    return (
        <div className={styles.MainWrapper}>
            <ExecutionsTable
                executions={stepExecutions}
                page={page}
                onPageChange={setPage}
                pageSize={STEPS_PAGE_SIZE}
                recordsName="steps"
                columns={[
                    t("SpringBatch.step"),
                    t("ExecutionHistory.duration"),
                    t("SpringBatch.readWriteSkip"),
                    t("SpringBatch.exitStatus"),
                    t("SpringBatch.status"),
                ]}
                gridClassName={styles.Grid}
                renderCells={(stepExecution) => <StepCells stepExecution={stepExecution} />}
                detailsClassName={styles.Details}
                renderDetails={(stepExecution) => <StepDetails stepExecution={stepExecution} />}
            />
        </div>
    );
};
