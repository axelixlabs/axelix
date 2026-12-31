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
import { fetchData, filterSpringBatchJobs } from "@/helpers";
import { type ISpringBatchJobsResponseBody, StatefulRequest, type TSpringBatchJobListFilter } from "@/models";
import { getSpringBatchJobs } from "@/services";

import { JobDetail } from "./JobDetail";
import { JobList } from "./JobList";
import styles from "./styles.module.css";

const SpringBatch = () => {
    const { instanceId } = useParams();

    const [jobs, setJobs] = useState(StatefulRequest.loading<ISpringBatchJobsResponseBody>());
    const [filter, setFilter] = useState<TSpringBatchJobListFilter>("all");
    const [search, setSearch] = useState("");
    const [selectedBeanName, setSelectedBeanName] = useState<string>();

    const loadJobs = (): Promise<void> => fetchData(setJobs, () => getSpringBatchJobs(instanceId!));

    useEffect(() => {
        loadJobs();
    }, []);

    if (jobs.loading) {
        return <Loader />;
    }

    if (jobs.error) {
        return <EmptyHandler isEmpty />;
    }

    const jobsList = jobs.response!.jobs;
    const selectedJob = jobsList.find(({ beanName }) => beanName === selectedBeanName) ?? jobsList[0];

    return (
        <div className={styles.Layout}>
            <JobList
                jobs={filterSpringBatchJobs(jobsList, search)}
                filter={filter}
                onFilterChange={setFilter}
                selectedBeanName={selectedJob?.beanName}
                onSelect={setSelectedBeanName}
                search={search}
                onSearchChange={setSearch}
            />

            {selectedJob && <JobDetail key={selectedJob.beanName} job={selectedJob} onChange={loadJobs} />}
        </div>
    );
};

export default SpringBatch;
