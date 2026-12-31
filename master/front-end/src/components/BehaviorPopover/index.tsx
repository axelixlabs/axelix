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
import { Button, Popover, Tooltip } from "antd";
import type { ReactNode } from "react";

import { InfoIcon } from "@/assets";
import { StyledTag } from "@/components";

import styles from "./styles.module.css";

interface IBehavior {
    key: string;
    icon: ReactNode;
    title: string;
    description: string;
    source: string;
    value: string;
    changed: boolean;
}

interface IProps {
    label: string;
    title: string;
    legend: string;
    behaviors: IBehavior[];
}

export const BehaviorPopover = ({ label, title, legend, behaviors }: IProps) => {
    return (
        <Popover
            trigger="click"
            placement="bottomRight"
            align={{ overflow: { shiftX: true, adjustY: true } }}
            arrow={false}
            content={
                <div className={styles.Content}>
                    <span className={`TextCaps ${styles.Title}`}>{title}</span>

                    <ul className={styles.Behaviors}>
                        {behaviors.map(({ key, icon, title, description, source, value, changed }) => (
                            <li key={key} className={styles.Behavior}>
                                <span className={`${styles.Icon} ${changed ? styles.IconChanged : ""}`}>{icon}</span>
                                <span className={styles.BehaviorText}>
                                    <span className={styles.BehaviorTitle}>{title}</span>
                                    <span className={styles.BehaviorDescription}>{description}</span>
                                    <span className={styles.Source}>{source}</span>
                                </span>
                                <StyledTag className={`${styles.Value} ${changed ? styles.ValueChanged : ""}`}>
                                    {value}
                                </StyledTag>
                            </li>
                        ))}
                    </ul>

                    <span className={styles.Legend}>{legend}</span>
                </div>
            }
        >
            <Tooltip title={label}>
                <Button icon={<InfoIcon />} aria-label={label} />
            </Tooltip>
        </Popover>
    );
};
