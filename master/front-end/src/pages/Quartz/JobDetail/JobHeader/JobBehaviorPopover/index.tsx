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
import { DatabaseOutlined, InfoCircleOutlined, LockOutlined, PushpinOutlined, ReloadOutlined } from "@ant-design/icons";

import { Button, Popover, Tooltip } from "antd";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

import type { IQuartzJob } from "@/models";

import { BooleanTag } from "../../../BooleanTag";

import styles from "./styles.module.css";

interface IProps {
    job: IQuartzJob;
}

type TJobBehavior = "concurrentExecutionDisallowed" | "requestsRecovery" | "persistJobDataAfterExecution" | "durable";

const BEHAVIORS: { behavior: TJobBehavior; icon: ReactNode; source: string }[] = [
    { behavior: "concurrentExecutionDisallowed", icon: <LockOutlined />, source: "@DisallowConcurrentExecution" },
    { behavior: "requestsRecovery", icon: <ReloadOutlined />, source: "requestsRecovery" },
    { behavior: "persistJobDataAfterExecution", icon: <DatabaseOutlined />, source: "@PersistJobDataAfterExecution" },
    { behavior: "durable", icon: <PushpinOutlined />, source: "storeDurably" },
];

export const JobBehaviorPopover = ({ job }: IProps) => {
    const { t } = useTranslation();

    const label = t("Quartz.details");

    return (
        <Popover
            trigger="click"
            placement="bottomRight"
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
                                        <span className={styles.BehaviorTitle}>{t(`Quartz.${behavior}.title`)}</span>
                                        <span className={styles.BehaviorDescription}>
                                            {t(`Quartz.${behavior}.description`)}
                                        </span>
                                        <span className={styles.Source}>{source}</span>
                                    </span>
                                    <BooleanTag value={enabled} />
                                </li>
                            );
                        })}
                    </ul>

                    <span className={styles.Legend}>{t("Quartz.differsFromDefault")}</span>
                </div>
            }
        >
            <Tooltip title={label}>
                <Button icon={<InfoCircleOutlined />} aria-label={label} />
            </Tooltip>
        </Popover>
    );
};
