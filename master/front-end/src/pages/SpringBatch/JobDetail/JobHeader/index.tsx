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
import { useTranslation } from "react-i18next";

import { Copy, StyledTag } from "@/components";
import { getSimpleClassName } from "@/helpers";
import type { ISpringBatchJob } from "@/models";

import { BeanName } from "../../BeanName";

import { JobBehaviorPopover } from "./JobBehaviorPopover";
import { LaunchJobButton } from "./LaunchJobButton";
import { StopJobButton } from "./StopJobButton";
import styles from "./styles.module.css";

interface IProps {
    job: ISpringBatchJob;
    onChange: () => Promise<void>;
}

export const JobHeader = ({ job, onChange }: IProps) => {
    const { t } = useTranslation();

    return (
        <div className={styles.Header}>
            <div className={styles.TitleBlock}>
                <div className={styles.Title}>
                    <h1 className={styles.JobName}>{job.name}</h1>
                    <StyledTag className={styles.JobClass}>{getSimpleClassName(job.className)}</StyledTag>
                </div>
                <div className={styles.Bean}>
                    <span className={styles.BeanLabel}>{t("SpringBatch.beanName")}:</span>
                    <BeanName beanName={job.beanName} />
                    <Copy text={job.beanName} />
                </div>
            </div>
            <div className={styles.Controls}>
                <Space.Compact>
                    <JobBehaviorPopover job={job} />
                    <StopJobButton job={job} onChange={onChange} />
                </Space.Compact>
                <LaunchJobButton job={job} onChange={onChange} />
            </div>
        </div>
    );
};
