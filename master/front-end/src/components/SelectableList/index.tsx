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
import { SearchOutlined } from "@ant-design/icons";

import { Input } from "antd";
import type { PropsWithChildren, ReactNode } from "react";

import { EmptyHandler } from "../EmptyHandler";

import styles from "./styles.module.css";

interface IProps {
    title: string;
    search: string;
    onSearchChange: (search: string) => void;
    searchPlaceholder: string;
    isEmpty: boolean;
    headerExtra?: ReactNode;
}

export const SelectableList = ({
    title,
    search,
    onSearchChange,
    searchPlaceholder,
    isEmpty,
    headerExtra,
    children,
}: PropsWithChildren<IProps>) => {
    return (
        <div className={styles.MainWrapper}>
            <div className={styles.Header}>
                <h2 className={styles.Title}>{title}</h2>
                <Input
                    className={styles.Search}
                    prefix={<SearchOutlined />}
                    allowClear
                    value={search}
                    onChange={(event) => onSearchChange(event.target.value)}
                    aria-label={searchPlaceholder}
                    placeholder={searchPlaceholder}
                />
                {headerExtra}
            </div>

            <EmptyHandler isEmpty={isEmpty}>
                <div className={`ThinScrollbar ${styles.Groups}`} key={search.trim() ? "search" : "browse"}>
                    {children}
                </div>
            </EmptyHandler>
        </div>
    );
};

export { SelectableListGroup } from "./SelectableListGroup";
export { SelectableListItem } from "./SelectableListItem";
export type { TSelectableListItemStatus } from "./SelectableListItem";
