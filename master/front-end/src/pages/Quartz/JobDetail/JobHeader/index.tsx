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
import { Space } from "antd";

import type { IQuartzJob } from "@/models";

import { JobHeaderLayout } from "../../JobHeaderLayout";

import { JobActionButton } from "./JobActionButton";
import { JobBehaviorPopover } from "./JobBehaviorPopover";
import { RunJobButton } from "./RunJobButton";

interface IProps {
    schedulerName: string;
    job: IQuartzJob;
    jobData: Record<string, string | null>;
    clustered: boolean;
    onChange: () => Promise<void>;
    onRun: () => void;
    jobRun: boolean;
    onReload: () => void;
}

export const JobHeader = ({ schedulerName, job, jobData, clustered, onChange, onRun, jobRun, onReload }: IProps) => {
    return (
        <JobHeaderLayout
            name={job.name}
            nameExtra={<JobBehaviorPopover job={job} jobData={jobData} />}
            jobClassName={job.className}
            description={job.description}
            reloadHighlighted={jobRun}
            onReload={onReload}
        >
            <Space.Compact>
                <JobActionButton action="pause" schedulerName={schedulerName} job={job} onChange={onChange} />
                <JobActionButton action="resume" schedulerName={schedulerName} job={job} onChange={onChange} />
            </Space.Compact>
            <RunJobButton
                schedulerName={schedulerName}
                job={job}
                jobData={jobData}
                clustered={clustered}
                onChange={onChange}
                onRun={onRun}
            />
        </JobHeaderLayout>
    );
};
