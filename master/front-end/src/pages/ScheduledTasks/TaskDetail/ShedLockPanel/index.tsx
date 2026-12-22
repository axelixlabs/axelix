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

import { Button, Modal, Tooltip } from "antd";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { useAuthority } from "@/hooks";
import { EAuthorities, type IShedLockState } from "@/models";
import { getScheduledTaskShedLock, releaseShedLock } from "@/services";

import shared from "../../shared.module.css";

import styles from "./styles.module.css";

interface IProps {
    taskId: string;
}

const LockTime = ({ value }: { value?: string | null }) => {
    if (!value) {
        return "—";
    }

    return (
        <time dateTime={value} title={value}>
            {new Date(value).toISOString().slice(11, 19)} UTC
        </time>
    );
};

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
                <dl className={styles.Fields}>
                    <div>
                        <dt>{t("ShedLock.name")}</dt>
                        <dd>{lock.name}</dd>
                    </div>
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
                {lock.held !== false && (
                    <ReleaseButton lock={lock} releasing={releasing} onReleasingChange={setReleasing} />
                )}
            </div>
        </details>
    );
};

interface IReleaseButtonProps {
    lock: IShedLockState;
    releasing: boolean;
    onReleasingChange: (releasing: boolean) => void;
}

const ReleaseButton = ({ lock, releasing, onReleasingChange }: IReleaseButtonProps) => {
    const { t } = useTranslation();
    const { instanceId } = useParams();
    const canModify = useAuthority(EAuthorities.SCHEDULED_TASKS_MODIFY);
    const [confirming, setConfirming] = useState(false);

    const label = `${t("ShedLock.release")}…`;
    const supported = lock.releaseSupported && lock.held;
    if (!supported || !canModify) {
        const reason = !supported ? t("ShedLock.unsupported") : t("notEnoughAuthorities");
        return (
            <Tooltip title={reason} trigger={["hover", "focus"]}>
                <span tabIndex={0}>
                    <Button disabled>{label}</Button>
                </span>
            </Tooltip>
        );
    }

    const release = async () => {
        onReleasingChange(true);
        try {
            await releaseShedLock(instanceId!, lock.name);
        } catch {
            // The API interceptor reports the error. Refresh even if the lease already expired.
        } finally {
            setConfirming(false);
            onReleasingChange(false);
        }
    };

    return (
        <>
            <Button onClick={() => setConfirming(true)} className={styles.Release}>
                {label}
            </Button>
            <Modal
                open={confirming}
                centered
                width={410}
                closable={false}
                title={t("ShedLock.confirmRelease")}
                okText={t("ShedLock.release")}
                okButtonProps={{ danger: true }}
                cancelText={t("cancel")}
                cancelButtonProps={{ autoFocus: true, disabled: releasing }}
                confirmLoading={releasing}
                onCancel={() => setConfirming(false)}
                onOk={release}
            >
                <div className={styles.Identity}>
                    <span className={shared.Mono}>{lock.name}</span>
                    {lock.lockedBy && ` · ${lock.lockedBy}`}
                </div>
                <p>{t("ShedLock.warning")}</p>
            </Modal>
        </>
    );
};
