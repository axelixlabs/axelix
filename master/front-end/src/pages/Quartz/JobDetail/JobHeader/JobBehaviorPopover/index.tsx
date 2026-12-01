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
import { DatabaseOutlined, DownOutlined, LockOutlined, PushpinOutlined, ReloadOutlined } from "@ant-design/icons";

import { Button, Popover } from "antd";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

import type { IQuartzJob } from "@/models";

import { BooleanTag } from "../../../BooleanTag";

import styles from "./styles.module.css";

interface IProps {
    job: IQuartzJob;
    jobData: Record<string, string | null>;
}

type TJobBehavior = "concurrentExecutionDisallowed" | "requestsRecovery" | "persistJobDataAfterExecution" | "durable";

const BEHAVIORS: { behavior: TJobBehavior; icon: ReactNode; source: string }[] = [
    { behavior: "concurrentExecutionDisallowed", icon: <LockOutlined />, source: "@DisallowConcurrentExecution" },
    { behavior: "requestsRecovery", icon: <ReloadOutlined />, source: "requestsRecovery" },
    { behavior: "persistJobDataAfterExecution", icon: <DatabaseOutlined />, source: "@PersistJobDataAfterExecution" },
    { behavior: "durable", icon: <PushpinOutlined />, source: "storeDurably" },
];

export const JobBehaviorPopover = ({ job, jobData }: IProps) => {
    const { t } = useTranslation();

    const jobDataEntries = Object.entries(jobData);

    return (
        <Popover
            trigger="click"
            placement="bottomLeft"
            arrow={false}
            content={
                <div className={styles.Content}>
                    <span className={`TextCaps ${styles.Title}`}>{t("Quartz.behavior")}</span>

                    <ul className={styles.Behaviors}>
                        {BEHAVIORS.map(({ behavior, icon, source }) => {
                            const enabled = job[behavior];

                            return (
                                <li key={behavior} className={styles.Behavior}>
                                    <span className={`${styles.Icon} ${enabled ? styles.IconChanged : ""}`}>
                                        {icon}
                                    </span>
                                    <span className={styles.BehaviorText}>
                                        <span className={styles.BehaviorTitle}>{t(`Quartz.${behavior}`)}</span>
                                        <span className={styles.BehaviorDescription}>
                                            {t(`Quartz.${behavior}Description`)}
                                        </span>
                                        <span className={styles.Source}>{source}</span>
                                    </span>
                                    <BooleanTag value={enabled} />
                                </li>
                            );
                        })}
                    </ul>

                    <span className={styles.Legend}>{t("Quartz.differsFromDefault")}</span>

                    <span className={`TextCaps ${styles.Title} ${styles.JobDataTitle}`}>
                        {t("Quartz.jobDataTitle", { count: jobDataEntries.length })}
                    </span>

                    {jobDataEntries.length > 0 ? (
                        <dl className={styles.JobData}>
                            {jobDataEntries.map(([key, value]) => (
                                <div key={key} className={styles.JobDataEntry}>
                                    <dt className={styles.JobDataKey}>{key}</dt>
                                    <dd className={value === null ? styles.JobDataUnset : styles.JobDataValue}>
                                        {value ?? t("Quartz.notSet")}
                                    </dd>
                                </div>
                            ))}
                        </dl>
                    ) : (
                        <span className={styles.JobDataEmpty}>{t("Quartz.noJobData")}</span>
                    )}

                    <span className={styles.JobDataNote}>{t("Quartz.jobDataOverrideNote")}</span>
                </div>
            }
        >
            <Button
                size="small"
                className={styles.Trigger}
                title={t("Quartz.detailsHint", { behaviors: BEHAVIORS.length, count: jobDataEntries.length })}
            >
                {t("Quartz.details")}
                <DownOutlined />
            </Button>
        </Popover>
    );
};
