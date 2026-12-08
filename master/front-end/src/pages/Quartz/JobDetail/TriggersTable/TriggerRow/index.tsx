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
    CheckCircleOutlined,
    ClockCircleOutlined,
    ExclamationCircleOutlined,
    MinusCircleOutlined,
    PauseCircleOutlined,
    PlayCircleOutlined,
    RightOutlined,
} from "@ant-design/icons";

import type { ReactNode } from "react";
import { useId, useState } from "react";
import { useTranslation } from "react-i18next";

import { StyledTag } from "@/components";
import { formatQuartzFireTime, getMisfireInstructionName, getQuartzTriggerSchedule } from "@/helpers";
import { EQuartzTriggerState, EQuartzTriggerType, type IQuartzJob, type IQuartzTrigger } from "@/models";

import shared from "../../../shared.module.css";
import { EditQuartzTriggerPopover } from "../EditQuartzTriggerPopover";
import { RunTriggerButton } from "../RunTriggerButton";
import { TriggerStatusSwitch } from "../TriggerStatusSwitch";
import styles from "../styles.module.css";

interface IProps {
    schedulerName: string;
    trigger: IQuartzTrigger;
    job: IQuartzJob;
    clustered: boolean;
    onChange: () => Promise<void>;
}

const TYPE_TAG_COLORS: Record<EQuartzTriggerType, string> = {
    [EQuartzTriggerType.CRON]: "blue",
    [EQuartzTriggerType.SIMPLE]: "magenta",
    [EQuartzTriggerType.CALENDAR_INTERVAL]: "default",
    [EQuartzTriggerType.DAILY_TIME_INTERVAL]: "default",
    [EQuartzTriggerType.CUSTOM]: "default",
};

const STATE_VIEWS: Record<EQuartzTriggerState, { icon: ReactNode; className: string }> = {
    [EQuartzTriggerState.NORMAL]: { icon: <PlayCircleOutlined />, className: styles.StateNormal },
    [EQuartzTriggerState.PAUSED]: { icon: <PauseCircleOutlined />, className: styles.StatePaused },
    [EQuartzTriggerState.BLOCKED]: { icon: <ClockCircleOutlined />, className: styles.StateBlocked },
    [EQuartzTriggerState.ERROR]: { icon: <ExclamationCircleOutlined />, className: styles.StateError },
    [EQuartzTriggerState.COMPLETE]: { icon: <CheckCircleOutlined />, className: styles.StateComplete },
    [EQuartzTriggerState.NONE]: { icon: <MinusCircleOutlined />, className: styles.StatePaused },
};

export const TriggerRow = ({ schedulerName, trigger, job, clustered, onChange }: IProps) => {
    const { t, i18n } = useTranslation();

    const detailsId = useId();
    const [expanded, setExpanded] = useState(false);

    const stateView = STATE_VIEWS[trigger.state];
    const typeTag = (
        <StyledTag color={TYPE_TAG_COLORS[trigger.type]} className={shared.Chip}>
            {t(`Quartz.triggerType.${trigger.type}`)}
        </StyledTag>
    );
    const misfireInstruction = getMisfireInstructionName(trigger.misfirePolicy);
    const triggerDetails = [
        {
            label: t("Quartz.state"),
            value: (
                <span
                    className={`${styles.State} ${stateView.className}`}
                    title={t(`Quartz.triggerStateHint.${trigger.state}`)}
                >
                    {stateView.icon}
                    {t(`Quartz.triggerState.${trigger.state}`)}
                </span>
            ),
        },
        { label: t("Quartz.previousFire"), value: formatQuartzFireTime(trigger.previousFireTime, i18n.language) },
        { label: t("Quartz.nextFire"), value: formatQuartzFireTime(trigger.nextFireTime, i18n.language) },
        { label: t("Quartz.misfireInstruction"), value: misfireInstruction },
    ];

    return (
        <>
            <tr
                className={styles.TriggerHeader}
                onClick={(event) => {
                    const target = event.target;
                    if (
                        target instanceof Element &&
                        event.currentTarget.contains(target) &&
                        !target.closest(`.${styles.Controls} > *`)
                    ) {
                        setExpanded((open) => !open);
                    }
                }}
            >
                <td className={styles.NameCell}>
                    <button
                        type="button"
                        className={styles.Chevron}
                        aria-expanded={expanded}
                        aria-label={t("Quartz.triggerDetails", { trigger: trigger.name })}
                        aria-controls={detailsId}
                    >
                        <RightOutlined />
                    </button>
                    <span className={shared.TriggerTitle}>
                        <span className={styles.TriggerName} title={trigger.name}>
                            {trigger.name}
                        </span>
                        <span className={shared.TriggerGroup}>{trigger.group}</span>
                    </span>
                </td>
                <td>{typeTag}</td>
                <td>
                    <div className={styles.Schedule}>
                        {trigger.cronExpression && <span className={styles.Expression}>{trigger.cronExpression}</span>}
                        <span
                            className={styles.ScheduleDescription}
                            title={trigger.timeZone && t("Quartz.timeZone", { timeZone: trigger.timeZone })}
                        >
                            {getQuartzTriggerSchedule(trigger, i18n.language, t)}
                        </span>
                    </div>
                </td>
                <td>
                    <div className={styles.Controls}>
                        <RunTriggerButton
                            schedulerName={schedulerName}
                            job={job}
                            trigger={trigger}
                            clustered={clustered}
                            onChange={onChange}
                        />
                        <TriggerStatusSwitch schedulerName={schedulerName} trigger={trigger} onChange={onChange} />
                        <EditQuartzTriggerPopover
                            schedulerName={schedulerName}
                            trigger={trigger}
                            typeBadge={typeTag}
                            onChange={onChange}
                        />
                    </div>
                </td>
            </tr>

            <tr className={styles.DetailsRow} aria-hidden={!expanded}>
                <td colSpan={4}>
                    <div id={detailsId} className={styles.DetailsPanel}>
                        <div className={styles.DetailsInner}>
                            <dl className={styles.FireDetails}>
                                {triggerDetails.map(({ label, value }) => (
                                    <div key={label} className={styles.FireDetail}>
                                        <dt>{label}</dt>
                                        <dd className={styles.FireDetailValue}>{value}</dd>
                                    </div>
                                ))}
                            </dl>
                        </div>
                    </div>
                </td>
            </tr>
        </>
    );
};
