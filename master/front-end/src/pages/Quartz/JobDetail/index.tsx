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
import { RunningExecutionBanners } from "@/components";
import { isQuartzJobFullyPaused } from "@/helpers";
import type { IQuartzJob, IQuartzJobExecution } from "@/models";

import { JobHeader } from "./JobHeader";
import { JobHistory } from "./JobHistory";
import { TriggersTable } from "./TriggersTable";
import styles from "./styles.module.css";

interface IProps {
    schedulerName: string;
    job: IQuartzJob;
    clustered: boolean;
    executions: IQuartzJobExecution[];
    onChange: () => Promise<void>;
}

export const JobDetail = ({ schedulerName, job, clustered, executions, onChange }: IProps) => {
    return (
        <div className={styles.MainWrapper}>
            <JobHeader schedulerName={schedulerName} job={job} clustered={clustered} onChange={onChange} />
            <RunningExecutionBanners
                executions={executions.map(({ executionId, triggerName, startedAt }) => ({
                    id: executionId,
                    tag: triggerName,
                    startedAt: startedAt,
                }))}
            />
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
