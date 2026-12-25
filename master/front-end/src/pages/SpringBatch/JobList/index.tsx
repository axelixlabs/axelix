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
import { useTranslation } from "react-i18next";

import { ExecutionsFilter, SelectableList, SelectableListGroup } from "@/components";
import { ESpringBatchJobType, type ISpringBatchJob, type TSpringBatchJobListFilter } from "@/models";

import { JobListItem } from "./JobListItem";
import styles from "./styles.module.css";

interface IProps {
    jobs: ISpringBatchJob[];
    filter: TSpringBatchJobListFilter;
    onFilterChange: (filter: TSpringBatchJobListFilter) => void;
    selectedBeanName?: string;
    onSelect: (beanName: string) => void;
    search: string;
    onSearchChange: (search: string) => void;
}

export const JobList = ({
    jobs,
    filter,
    onFilterChange,
    selectedBeanName,
    onSelect,
    search,
    onSearchChange,
}: IProps) => {
    const { t } = useTranslation();

    const runningJobs = jobs.filter(({ runningExecutions }) => runningExecutions.length > 0);
    const visibleJobs = filter === "running" ? runningJobs : jobs;

    return (
        <SelectableList
            title={t("Sider.springBatch")}
            search={search}
            onSearchChange={onSearchChange}
            searchPlaceholder={t("SpringBatch.searchJobs")}
            isEmpty={visibleJobs.length === 0}
            headerExtra={
                <div className={styles.ListFilter}>
                    <ExecutionsFilter<TSpringBatchJobListFilter>
                        value={filter}
                        onChange={onFilterChange}
                        options={[
                            { value: "all", label: `${t("SpringBatch.allJobs")} ${jobs.length}` },
                            { value: "running", label: `${t("SpringBatch.runningJobs")} ${runningJobs.length}` },
                        ]}
                    />
                </div>
            }
        >
            {Object.values(ESpringBatchJobType).map((jobType) => {
                const groupJobs = visibleJobs.filter(({ type }) => type === jobType);

                return (
                    <SelectableListGroup
                        key={jobType}
                        title={t(`SpringBatch.jobType.${jobType}`)}
                        count={groupJobs.length}
                    >
                        <div className={styles.GroupJobs}>
                            {groupJobs.map((job) => (
                                <JobListItem
                                    key={job.beanName}
                                    job={job}
                                    selected={job.beanName === selectedBeanName}
                                    onSelect={() => onSelect(job.beanName)}
                                />
                            ))}
                        </div>
                    </SelectableListGroup>
                );
            })}
        </SelectableList>
    );
};
