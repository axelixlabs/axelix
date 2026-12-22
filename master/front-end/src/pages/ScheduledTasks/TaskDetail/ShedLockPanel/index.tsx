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
import { RightOutlined } from "@ant-design/icons";

import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import type { IShedLockState } from "@/models";
import { getScheduledTaskShedLock } from "@/services";

import shared from "../../shared.module.css";

import { LockDetails } from "./LockDetails";
import { ReleaseButton } from "./ReleaseButton";
import styles from "./styles.module.css";

interface IProps {
    taskId: string;
}

export const ShedLockPanel = ({ taskId }: IProps) => {
    const { instanceId } = useParams();
    const { t } = useTranslation();
    const [lock, setLock] = useState<IShedLockState | null>(null);
    const [releasing, setReleasing] = useState(false);

    useEffect(() => {
        if (releasing) {
            return;
        }

        let active = true;
        let timer: number;
        const refresh = async () => {
            const state = await getScheduledTaskShedLock(instanceId!, taskId).catch(() => null);
            if (active) {
                setLock(state);
                if (state?.releaseSupported) {
                    timer = window.setTimeout(refresh, 15000);
                }
            }
        };

        refresh();
        return () => {
            active = false;
            clearTimeout(timer);
        };
    }, [instanceId, taskId, releasing]);

    if (!lock) {
        return null;
    }

    const status = lock.held === false ? t("ShedLock.available") : t("ShedLock.unknown");

    return (
        <details className={styles.Panel}>
            <summary className={styles.Summary}>
                <RightOutlined aria-hidden="true" className={styles.Arrow} />
                ShedLock
                <span className={`${shared.TypeBadge} ${lock.held ? styles.Held : styles.Neutral}`}>
                    {lock.held ? t("ShedLock.held") : status}
                </span>
            </summary>
            <div className={styles.Body}>
                <LockDetails lock={lock} />
                {lock.held !== false && (
                    <ReleaseButton lock={lock} releasing={releasing} onReleasingChange={setReleasing} />
                )}
            </div>
        </details>
    );
};
