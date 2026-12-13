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
import { WarningOutlined } from "@ant-design/icons";

import { useTranslation } from "react-i18next";

import { HintTooltip } from "@/components";
import { getCronDescription } from "@/helpers";
import type { TScheduledTaskItem } from "@/models";

import shared from "../../shared.module.css";
import { EditTriggerPopover } from "../EditTriggerPopover";
import { TriggerTypeBadge } from "../TriggerTypeBadge";
import { getIntervalDescription } from "../getIntervalDescription";

import { RunTaskButton } from "./RunTaskButton";
import { TaskStatusSwitch } from "./TaskStatusSwitch";
import styles from "./styles.module.css";

interface IProps {
    item: TScheduledTaskItem;
    onChange: () => Promise<void>;
}

export const TaskHeader = ({ item, onChange }: IProps) => {
    const { t, i18n } = useTranslation();

    const nextRun = typeof item.task.nextExecutionTime === "number" ? new Date(item.task.nextExecutionTime) : undefined;

    return (
        <header className={styles.Header}>
            <div className={styles.TopRow}>
                <div className={styles.TitleBlock}>
                    <span className={`${shared.Mono} ${styles.Method}`}>{item.task.methodName}</span>
                    <span className={`${shared.Mono} ${styles.ClassName}`}>{item.task.className}</span>
                </div>
                <div className={styles.Controls}>
                    <TaskStatusSwitch task={item.task} onChange={onChange} />
                    <EditTriggerPopover item={item} onChange={onChange} />
                    <RunTaskButton trigger={item.task.taskId} />
                </div>
            </div>

            <dl className={styles.Details}>
                <div className={styles.Schedule}>
                    <dt>{t("ScheduledTasks.schedule")}</dt>
                    <dd className={styles.TriggerLine}>
                        <TriggerTypeBadge type={item.type} />
                        {item.type === "cron"
                            ? getCronDescription(item.task.expression, i18n.language, t)
                            : getIntervalDescription(item.type, item.task.interval, i18n.language, t)}
                        {item.type === "cron" && (
                            <span className={`${shared.Mono} ${shared.TypeBadge} ${styles.Expression}`}>
                                {item.task.expression}
                            </span>
                        )}
                    </dd>
                </div>
                {item.type === "cron" && (
                    <div>
                        <dt>{t("ScheduledTasks.timeZone")}</dt>
                        <dd>
                            {item.task.timeZone && item.task.timeZoneExplicit === false ? (
                                <HintTooltip
                                    content={
                                        <>
                                            <strong>{t("ScheduledTasks.noZoneSet")}</strong>
                                            <span>{t("ScheduledTasks.defaultZoneHint")}</span>
                                        </>
                                    }
                                >
                                    <span>
                                        <span className={styles.DefaultZone}>
                                            <WarningOutlined
                                                aria-hidden="true"
                                                style={{ transform: "translateY(1.5px)" }}
                                            />
                                            {t("ScheduledTasks.schedulerDefault", { zone: item.task.timeZone })}
                                        </span>
                                        <span className={styles.Caption}>{t("ScheduledTasks.noZoneSet")}</span>
                                    </span>
                                </HintTooltip>
                            ) : (
                                <span className={shared.Mono}>{item.task.timeZone || "—"}</span>
                            )}
                        </dd>
                    </div>
                )}
                {nextRun && (
                    <div>
                        <dt>{t("ScheduledTasks.nextRun")}</dt>
                        <dd>
                            <time dateTime={nextRun.toISOString()}>
                                {nextRun.toLocaleDateString(i18n.language, { dateStyle: "medium" })}
                                <span className={styles.Caption}>
                                    {nextRun.toLocaleTimeString(i18n.language, { timeZoneName: "shortOffset" })}
                                </span>
                            </time>
                        </dd>
                    </div>
                )}
            </dl>
        </header>
    );
};
