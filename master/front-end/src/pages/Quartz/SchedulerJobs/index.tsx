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
import { useEffect, useState } from "react";
import { useParams } from "react-router";

import { EmptyHandler, Loader } from "@/components";
import { fetchData, filterQuartzJobs, getQuartzJobExecutions, getQuartzJobKey, selectQuartzJob } from "@/helpers";
import {
    type IQuartzJobsResponseBody,
    type IQuartzScheduler,
    StatefulRequest,
    type TQuartzJobListFilter,
} from "@/models";
import { getQuartzJobs } from "@/services";

import { JobDetail } from "../JobDetail";
import { JobList } from "../JobList";

import styles from "./styles.module.css";

interface IProps {
    schedulers: IQuartzScheduler[];
    selectedScheduler: IQuartzScheduler;
    onSchedulerChange: (schedulerName: string) => void;
}

export const SchedulerJobs = ({ schedulers, selectedScheduler, onSchedulerChange }: IProps) => {
    const { instanceId } = useParams();

    const [jobs, setJobs] = useState(StatefulRequest.loading<IQuartzJobsResponseBody>());
    const [filter, setFilter] = useState<TQuartzJobListFilter>("all");
    const [search, setSearch] = useState("");
    const [selectedJobKey, setSelectedJobKey] = useState<string>();
    const [reloadCount, setReloadCount] = useState(0);

    const loadJobs = (): Promise<void> =>
        fetchData(setJobs, () => getQuartzJobs(instanceId!, selectedScheduler.schedulerName));

    const reload = (): void => {
        loadJobs();
        setReloadCount((count) => count + 1);
    };

    useEffect(() => {
        loadJobs();
    }, []);

    if (jobs.loading) {
        return <Loader />;
    }

    if (jobs.error) {
        return <EmptyHandler isEmpty />;
    }

    const { jobs: jobsList, executions } = jobs.response!;
    const selectedJob = selectQuartzJob(jobsList, selectedJobKey);

    return (
        <div className={styles.Layout}>
            <JobList
                jobs={filterQuartzJobs(jobsList, search)}
                executions={executions}
                filter={filter}
                onFilterChange={setFilter}
                schedulers={schedulers}
                selectedScheduler={selectedScheduler}
                onSchedulerChange={onSchedulerChange}
                selectedJobKey={selectedJob && getQuartzJobKey(selectedJob)}
                onSelect={setSelectedJobKey}
                search={search}
                onSearchChange={setSearch}
            />

            {selectedJob && (
                <JobDetail
                    key={`${getQuartzJobKey(selectedJob)}-${reloadCount}`}
                    schedulerName={selectedScheduler.schedulerName}
                    job={selectedJob}
                    clustered={selectedScheduler.jobStoreClustered}
                    executions={getQuartzJobExecutions(executions, selectedJob)}
                    onChange={loadJobs}
                    onReload={reload}
                />
            )}
        </div>
    );
};
