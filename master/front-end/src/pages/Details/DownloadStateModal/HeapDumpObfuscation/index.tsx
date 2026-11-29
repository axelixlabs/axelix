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
import { Switch } from "antd";
import { useId } from "react";
import { useTranslation } from "react-i18next";

import { GoldCrownIcon } from "@/assets";

import styles from "./styles.module.css";

interface IProps {
    checked?: boolean;
    hint?: string;
    onChange?: (checked: boolean) => void;
}

export const HeapDumpObfuscation = ({ checked = false, hint, onChange }: IProps) => {
    const { t } = useTranslation();
    const id = useId();
    const locked = !onChange;

    return (
        <div className={styles.Options} data-locked={locked}>
            <div className={styles.Control}>
                <label htmlFor={id}>{t("Details.DownloadState.obfuscation.label")}</label>
                {locked && (
                    <span className={styles.Edition}>
                        <GoldCrownIcon aria-hidden="true" /> Enterprise
                    </span>
                )}
                <span className={styles.State} aria-hidden="true">
                    {t(checked ? "on" : "off")}
                </span>
                <Switch
                    id={id}
                    size="small"
                    checked={checked}
                    disabled={locked}
                    aria-describedby={id + "-hint"}
                    onChange={onChange}
                />
            </div>
            <span id={id + "-hint"} className={locked || checked ? styles.Hint : styles.Warning} aria-live="polite">
                {hint ?? t("Details.DownloadState.obfuscation.lockedHint")}
            </span>
        </div>
    );
};
