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
import type { ISpringBatchJob } from "@/models";

import { JobHeader } from "./JobHeader";
import { JobHistory } from "./JobHistory";
import { RunningExecutions } from "./RunningExecutions";
import { StepsTable } from "./StepsTable";
import styles from "./styles.module.css";

interface IProps {
    job: ISpringBatchJob;
    onChange: () => Promise<void>;
}

export const JobDetail = ({ job, onChange }: IProps) => {
    return (
        <div className={styles.MainWrapper}>
            <JobHeader job={job} onChange={onChange} />
            {job.runningExecutions.length > 0 && <RunningExecutions job={job} />}
            <StepsTable steps={job.steps} />
            <JobHistory job={job} onChange={onChange} />
        </div>
    );
};
