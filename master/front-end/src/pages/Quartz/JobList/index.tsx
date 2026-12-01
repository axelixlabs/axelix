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
import { getQuartzJobExecutions, getQuartzJobKey, groupQuartzJobs, isQuartzRemovedJob } from "@/helpers";
import type {
    IQuartzJob,
    IQuartzJobExecution,
    IQuartzJobsSuccessRatesResponseBody,
    IQuartzRemovedJob,
    IQuartzScheduler,
    TQuartzJobListFilter,
} from "@/models";

import { JobListItem } from "./JobListItem";
import { RemovedJobListItem } from "./RemovedJobListItem";
import { SchedulerSection } from "./SchedulerSection";
import styles from "./styles.module.css";

interface IProps {
    jobs: IQuartzJob[];
    removedJobs: IQuartzRemovedJob[];
    executions: IQuartzJobExecution[];
    successRates: IQuartzJobsSuccessRatesResponseBody | null;
    filter: TQuartzJobListFilter;
    onFilterChange: (filter: TQuartzJobListFilter) => void;
    schedulers: IQuartzScheduler[];
    selectedScheduler: IQuartzScheduler;
    onSchedulerChange: (schedulerName: string) => void;
    selectedJobKey?: string;
    onSelect: (jobKey: string) => void;
    search: string;
    onSearchChange: (search: string) => void;
}

export const JobList = ({
    jobs,
    removedJobs,
    executions,
    successRates,
    filter,
    onFilterChange,
    schedulers,
    selectedScheduler,
    onSchedulerChange,
    selectedJobKey,
    onSelect,
    search,
    onSearchChange,
}: IProps) => {
    const { t } = useTranslation();

    const runningJobs = jobs.filter((job) => getQuartzJobExecutions(executions, job).length > 0);
    const listedJobs: Record<TQuartzJobListFilter, (IQuartzJob | IQuartzRemovedJob)[]> = {
        all: [...jobs, ...removedJobs],
        running: runningJobs,
        removed: removedJobs,
    };
    const visibleJobs = listedJobs[filter];

    return (
        <SelectableList
            title={t("Sider.quartz")}
            search={search}
            onSearchChange={onSearchChange}
            searchPlaceholder={t("Quartz.searchJobs")}
            isEmpty={visibleJobs.length === 0}
            headerExtra={
                <>
                    <SchedulerSection
                        schedulers={schedulers}
                        selectedScheduler={selectedScheduler}
                        onSchedulerChange={onSchedulerChange}
                    />
                    <div className={styles.ListFilter}>
                        <ExecutionsFilter<TQuartzJobListFilter>
                            value={filter}
                            onChange={onFilterChange}
                            options={[
                                { value: "all", label: `${t("Quartz.allJobs")} ${listedJobs.all.length}` },
                                { value: "running", label: `${t("Quartz.runningJobs")} ${runningJobs.length}` },
                                { value: "removed", label: `${t("Quartz.removedJobs")} ${removedJobs.length}` },
                            ]}
                        />
                    </div>
                </>
            }
        >
            {Object.entries(groupQuartzJobs(visibleJobs)).map(([group, groupJobs]) => (
                <SelectableListGroup key={group} title={group} count={groupJobs.length}>
                    {groupJobs.map((job) => {
                        const jobKey = getQuartzJobKey(job);
                        const selected = jobKey === selectedJobKey;

                        return isQuartzRemovedJob(job) ? (
                            <RemovedJobListItem
                                key={jobKey}
                                job={job}
                                selected={selected}
                                onSelect={() => onSelect(jobKey)}
                            />
                        ) : (
                            <JobListItem
                                key={jobKey}
                                job={job}
                                successRates={successRates}
                                execution={
                                    filter === "running" ? getQuartzJobExecutions(executions, job)[0] : undefined
                                }
                                selected={selected}
                                onSelect={() => onSelect(jobKey)}
                            />
                        );
                    })}
                </SelectableListGroup>
            ))}
        </SelectableList>
    );
};
