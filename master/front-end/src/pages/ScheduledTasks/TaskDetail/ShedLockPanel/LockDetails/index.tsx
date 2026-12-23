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
import { useTranslation } from "react-i18next";

import type { IShedLockState } from "@/models";

import styles from "../styles.module.css";

interface IProps {
    lock: IShedLockState;
}

const LockTime = ({ value }: { value?: string | null }) => {
    const { i18n } = useTranslation();
    if (!value) {
        return "—";
    }

    const date = new Date(value);
    return (
        <time dateTime={value}>
            {date.toISOString().slice(11, 19)} UTC
            <span className={styles.Date}>
                {date.toLocaleDateString(i18n.language, { dateStyle: "medium", timeZone: "UTC" })}
            </span>
        </time>
    );
};

export const LockDetails = ({ lock }: IProps) => {
    const { t } = useTranslation();

    if (!lock.releaseSupported) {
        return <p className={styles.Unsupported}>{t("ShedLock.unsupported")}</p>;
    }

    return (
        <dl className={styles.Fields}>
            <div>
                <dt>{lock.held === false ? t("ShedLock.lastLockedBy") : t("ShedLock.lockedBy")}</dt>
                <dd>{lock.lockedBy ?? "—"}</dd>
            </div>
            <div>
                <dt>{t("ShedLock.acquiredAt")}</dt>
                <dd>
                    <LockTime value={lock.lockedAt} />
                </dd>
            </div>
            <div>
                <dt>{t("ShedLock.lockUntil")}</dt>
                <dd>
                    <LockTime value={lock.lockUntil} />
                </dd>
            </div>
        </dl>
    );
};
