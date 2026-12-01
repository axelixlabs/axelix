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

import { fetchData, isQuartzJobFullyPaused } from "@/helpers";
import { type IQuartzJob, type IQuartzJobDataResponseBody, type IQuartzJobExecution, StatefulRequest } from "@/models";
import { getQuartzJobData } from "@/services";

import { JobHeader } from "./JobHeader";
import { JobHistory } from "./JobHistory";
import { RunningExecution } from "./RunningExecution";
import { TriggersTable } from "./TriggersTable";
import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    job: IQuartzJob;
    clustered: boolean;
    executions: IQuartzJobExecution[];
    onChange: () => Promise<void>;
    onReload: () => void;
}

export const JobDetail = ({ schedulerName, job, clustered, executions, onChange, onReload }: IProps) => {
    const { instanceId } = useParams();

    const [jobData, setJobData] = useState(StatefulRequest.loading<IQuartzJobDataResponseBody>());
    const [jobRun, setJobRun] = useState(false);

    useEffect(() => {
        fetchData(setJobData, () => getQuartzJobData(instanceId!, schedulerName, job));
    }, []);

    return (
        <div className={styles.MainWrapper}>
            <JobHeader
                schedulerName={schedulerName}
                job={job}
                jobData={jobData.response?.jobData ?? {}}
                clustered={clustered}
                onChange={onChange}
                onRun={() => setJobRun(true)}
                jobRun={jobRun}
                onReload={onReload}
            />
            {executions.map((execution) => (
                <RunningExecution key={execution.executionId} execution={execution} />
            ))}
            <TriggersTable schedulerName={schedulerName} triggers={job.triggers} onChange={onChange} />
            <JobHistory
                schedulerName={schedulerName}
                job={job}
                enabled={!isQuartzJobFullyPaused(job)}
                onChange={onChange}
            />
        </div>
    );
};
