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
import type { ReactNode } from "react";

import styles from "./styles.module.css";

export type TSelectableListItemStatus = "ok" | "bad" | "off" | "empty" | "removed";

interface IProps {
    status: TSelectableListItemStatus;
    label: ReactNode;
    description: ReactNode;
    aside?: ReactNode;
    tooltip?: string;
    selected: boolean;
    onSelect: () => void;
}

const DOT_CLASSES: Record<TSelectableListItemStatus, string> = {
    ok: styles.DotOk,
    bad: styles.DotBad,
    off: styles.DotOff,
    empty: styles.DotEmpty,
    removed: styles.DotRemoved,
};

export const SelectableListItem = ({ status, label, description, aside, tooltip, selected, onSelect }: IProps) => {
    return (
        <button type="button" title={tooltip} onClick={onSelect} className={styles.Row} aria-pressed={selected}>
            <span className={`${styles.Dot} ${DOT_CLASSES[status]}`} />
            <span className={styles.Labels}>
                <span className={styles.Label}>{label}</span>
                <span className={styles.Description}>{description}</span>
            </span>
            {aside}
        </button>
    );
};
