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
    type IQuartzJobsSuccessRatesResponseBody,
    type IQuartzRemovedJobsResponseBody,
    type IQuartzScheduler,
    StatefulRequest,
    type TQuartzJobListFilter,
} from "@/models";
import { getQuartzJobs, getQuartzJobsSuccessRates, getQuartzRemovedJobs } from "@/services";

import { JobDetail } from "../JobDetail";
import { JobList } from "../JobList";
import { RemovedJobDetail } from "../RemovedJobDetail";

import styles from "./styles.module.css";

interface IProps {
    schedulers: IQuartzScheduler[];
    selectedScheduler: IQuartzScheduler;
    onSchedulerChange: (schedulerName: string) => void;
}

export const SchedulerJobs = ({ schedulers, selectedScheduler, onSchedulerChange }: IProps) => {
    const { instanceId } = useParams();

    const [jobs, setJobs] = useState(StatefulRequest.loading<IQuartzJobsResponseBody>());
    const [successRates, setSuccessRates] = useState(StatefulRequest.loading<IQuartzJobsSuccessRatesResponseBody>());
    const [removedJobs, setRemovedJobs] = useState(StatefulRequest.loading<IQuartzRemovedJobsResponseBody>());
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
        fetchData(setRemovedJobs, () => getQuartzRemovedJobs(instanceId!, selectedScheduler.schedulerName));
    }, []);

    useEffect(() => {
        if (jobs.response) {
            fetchData(setSuccessRates, () =>
                getQuartzJobsSuccessRates(instanceId!, selectedScheduler.schedulerName, jobs.response!.jobs),
            );
        }
    }, [jobs.response]);

    if (jobs.loading) {
        return <Loader />;
    }

    if (jobs.error) {
        return <EmptyHandler isEmpty />;
    }

    const { jobs: jobsList, executions } = jobs.response!;
    const removedJobsList = removedJobs.response?.jobs ?? [];
    const { job: selectedJob, removedJob: selectedRemovedJob } = selectQuartzJob(
        jobsList,
        removedJobsList,
        selectedJobKey,
    );
    const selectedListJob = selectedRemovedJob ?? selectedJob;

    return (
        <div className={styles.Layout}>
            <JobList
                jobs={filterQuartzJobs(jobsList, search)}
                removedJobs={filterQuartzJobs(removedJobsList, search)}
                executions={executions}
                successRates={successRates.response}
                filter={filter}
                onFilterChange={setFilter}
                schedulers={schedulers}
                selectedScheduler={selectedScheduler}
                onSchedulerChange={onSchedulerChange}
                selectedJobKey={selectedListJob && getQuartzJobKey(selectedListJob)}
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

            {selectedRemovedJob && (
                <RemovedJobDetail
                    key={`${getQuartzJobKey(selectedRemovedJob)}-${reloadCount}`}
                    schedulerName={selectedScheduler.schedulerName}
                    job={selectedRemovedJob}
                />
            )}
        </div>
    );
};
