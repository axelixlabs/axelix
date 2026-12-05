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

interface IOption<T extends string> {
    value: T;
    label: ReactNode;
    danger?: boolean;
}

interface IProps<T extends string> {
    options: IOption<T>[];
    value: T;
    onChange: (value: T) => void;
}

export const ExecutionsFilter = <T extends string>({ options, value, onChange }: IProps<T>) => {
    return (
        <div className={styles.Filter}>
            {options.map((option) => (
                <button
                    key={option.value}
                    type="button"
                    onClick={() => onChange(option.value)}
                    className={`${styles.FilterOption} ${option.danger ? styles.FilterFailed : ""} ${option.value === value ? styles.FilterActive : ""}`}
                >
                    {option.label}
                </button>
            ))}
        </div>
    );
};
