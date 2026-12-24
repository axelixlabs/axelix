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
import {
    HEALTHY_SUCCESS_RATE,
    SelectableListItem,
    type TSelectableListItemStatus,
    getSuccessRateClass,
} from "@/components";
import type { ISpringBatchJob } from "@/models";

import { BeanName } from "../../BeanName";
import styles from "../styles.module.css";

interface IProps {
    job: ISpringBatchJob;
    selected: boolean;
    onSelect: () => void;
}

const getDotStatus = (successRate: number | null): TSelectableListItemStatus => {
    if (successRate === null) {
        return "empty";
    }

    return successRate >= HEALTHY_SUCCESS_RATE ? "ok" : "bad";
};

export const JobListItem = ({ job, selected, onSelect }: IProps) => {
    const successRate = job.successRate === null ? null : Math.floor(job.successRate);

    return (
        <SelectableListItem
            status={getDotStatus(successRate)}
            label={<span className={styles.Mono}>{job.name}</span>}
            description={<BeanName beanName={job.beanName} />}
            aside={
                <span className={`${styles.Mono} ${styles.Rate} ${getSuccessRateClass(successRate, true)}`}>
                    {successRate === null ? "—" : `${successRate}%`}
                </span>
            }
            selected={selected}
            onSelect={onSelect}
        />
    );
};
