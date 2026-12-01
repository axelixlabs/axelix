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
import { MinusOutlined, PlusOutlined } from "@ant-design/icons";

import { Button, Input } from "antd";
import { useRef } from "react";
import { useTranslation } from "react-i18next";

import styles from "./styles.module.css";

export interface IParameterRow {
    id: number;
    key: string;
    value: string;
}

interface IProps {
    rows: IParameterRow[];
    onChange: (rows: IParameterRow[]) => void;
}

export const ParametersEditor = ({ rows, onChange }: IProps) => {
    const { t } = useTranslation();

    const nextId = useRef(0);

    const updateRow = (id: number, field: "key" | "value", value: string): void =>
        onChange(rows.map((row) => (row.id === id ? { ...row, [field]: value } : row)));

    return (
        <div className={styles.Editor}>
            <div className={styles.Row}>
                <span className={`TextCaps ${styles.Caption}`}>{t("Quartz.key")}</span>
                <span className={`TextCaps ${styles.Caption}`}>{t("Quartz.value")}</span>
            </div>

            {rows.map(({ id, key, value }) => (
                <div key={id} className={styles.Row}>
                    <Input
                        className={styles.Mono}
                        aria-label={t("Quartz.key")}
                        value={key}
                        onChange={(event) => updateRow(id, "key", event.target.value)}
                    />
                    <Input
                        className={styles.Mono}
                        aria-label={t("Quartz.value")}
                        value={value}
                        onChange={(event) => updateRow(id, "value", event.target.value)}
                    />
                    <Button
                        icon={<MinusOutlined />}
                        aria-label={t("Quartz.removeParameter", { key: key })}
                        onClick={() => onChange(rows.filter((row) => row.id !== id))}
                    />
                </div>
            ))}

            <Button
                type="link"
                icon={<PlusOutlined />}
                className={styles.AddButton}
                onClick={() => onChange([...rows, { id: nextId.current++, key: "", value: "" }])}
            >
                {t("Quartz.addParameter")}
            </Button>
        </div>
    );
};
