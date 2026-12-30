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
import { Pagination } from "antd";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

import type { IExecutionHistoryRecord } from "@/models";

import { Accordion } from "../Accordion";
import { EmptyHandler } from "../EmptyHandler";

import styles from "./styles.module.css";

type TTableRecord = Pick<IExecutionHistoryRecord, "startedAt" | "success">;

interface IProps<T extends TTableRecord> {
    executions: T[];
    page: number;
    onPageChange: (page: number) => void;
    columns: string[];
    gridClassName: string;
    renderCells: (execution: T) => ReactNode;
    renderDetails?: (execution: T) => ReactNode;
    detailsClassName?: string;
    pageSize?: number;
    recordsName?: "executions" | "steps";
}

const DEFAULT_PAGE_SIZE = 7;

export const ExecutionsTable = <T extends TTableRecord>({
    executions,
    page,
    onPageChange,
    columns,
    gridClassName,
    renderCells,
    renderDetails,
    detailsClassName = "",
    pageSize = DEFAULT_PAGE_SIZE,
    recordsName = "executions",
}: IProps<T>) => {
    const { t } = useTranslation();

    const currentPage = Math.min(page, Math.max(1, Math.ceil(executions.length / pageSize)));
    const firstIndex = (currentPage - 1) * pageSize;
    const pageExecutions = executions.slice(firstIndex, firstIndex + pageSize);

    return (
        <>
            <div className={`${styles.ColumnHeader} ${gridClassName} ${renderDetails ? styles.WithArrow : ""}`}>
                {columns.map((column) => (
                    <span key={column}>{column}</span>
                ))}
            </div>
            <div className={styles.Rows}>
                <EmptyHandler isEmpty={executions.length === 0}>
                    {pageExecutions.map((execution, index) => {
                        const key = `${firstIndex + index}-${execution.startedAt}`;
                        const rowClassName = `${styles.Row} ${gridClassName}`;
                        const resultClassName = execution.success ? "" : styles.RowFailed;

                        return renderDetails ? (
                            <Accordion
                                key={key}
                                wrapperStyles={`${styles.ExpandableRow} ${resultClassName}`}
                                headerStyles={`${rowClassName} ${styles.ExpandableHeader}`}
                                contentStyles={`${styles.Details} ${styles.WithArrow} ${detailsClassName}`}
                                header={renderCells(execution)}
                            >
                                {renderDetails(execution)}
                            </Accordion>
                        ) : (
                            <div key={key} className={`${rowClassName} ${resultClassName}`}>
                                {renderCells(execution)}
                            </div>
                        );
                    })}
                </EmptyHandler>
            </div>
            <div className={styles.Footer}>
                <span>
                    {executions.length > 0
                        ? t(`ExecutionHistory.${recordsName}Shown`, {
                              from: firstIndex + 1,
                              to: firstIndex + pageExecutions.length,
                              total: executions.length,
                          })
                        : t(`ExecutionHistory.${recordsName}ShownEmpty`)}
                </span>
                <Pagination
                    className={styles.Pagination}
                    size="small"
                    current={currentPage}
                    pageSize={pageSize}
                    total={executions.length}
                    showSizeChanger={false}
                    hideOnSinglePage
                    onChange={onPageChange}
                />
            </div>
        </>
    );
};
