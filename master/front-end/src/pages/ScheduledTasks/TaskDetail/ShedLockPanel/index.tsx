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
import { DownOutlined, LockOutlined, UnlockOutlined } from "@ant-design/icons";

import { useId, useState } from "react";
import { useTranslation } from "react-i18next";

import type { IShedLockState } from "@/models";

import { LockDetails } from "./LockDetails";
import { ReleaseButton } from "./ReleaseButton";
import styles from "./styles.module.css";

interface IProps {
    lock: IShedLockState;
    onChange: () => Promise<void>;
}

export const ShedLockPanel = ({ lock, onChange }: IProps) => {
    const { t } = useTranslation();
    const [expanded, setExpanded] = useState(false);
    const detailsId = useId();
    const status = lock.held ? "held" : lock.held === false ? "available" : "unknown";

    return (
        <div className={styles.Panel}>
            <button
                type="button"
                className={styles.Summary}
                aria-expanded={expanded}
                aria-controls={detailsId}
                onClick={() => setExpanded(!expanded)}
            >
                {lock.held === false ? <UnlockOutlined /> : <LockOutlined />}
                <span>ShedLock</span>
                <span className={styles.Name} title={lock.name}>
                    <span className={styles.HiddenLabel}>{t("ShedLock.name")}</span>
                    {lock.name}
                </span>
                <span className={styles.Status} data-status={status}>
                    {t(`ShedLock.${status}`)}
                </span>
                <DownOutlined className={styles.Arrow} />
            </button>
            <div className={styles.Collapse} id={detailsId} inert={!expanded}>
                <div className={styles.Content}>
                    <div className={styles.Body}>
                        <LockDetails lock={lock} />
                        {lock.held !== false && <ReleaseButton lock={lock} onChange={onChange} />}
                    </div>
                </div>
            </div>
        </div>
    );
};
