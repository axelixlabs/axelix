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

interface IDetailField {
    label: ReactNode;
    value: ReactNode;
    highlighted?: boolean;
}

interface IProps {
    title: string;
    fields: IDetailField[];
    emptyText?: string;
}

export const DetailFields = ({ title, fields, emptyText }: IProps) => {
    return (
        <section>
            <h4 className={styles.Title}>{title}</h4>
            {fields.length > 0 ? (
                <dl className={styles.Fields}>
                    {fields.map(({ label, value, highlighted }, index) => (
                        <div key={index} className={styles.Field}>
                            <dt className={`TextCaps ${styles.Label}`}>{label}</dt>
                            <dd className={`${styles.Value} ${highlighted ? styles.Highlighted : ""}`}>{value}</dd>
                        </div>
                    ))}
                </dl>
            ) : (
                emptyText
            )}
        </section>
    );
};
