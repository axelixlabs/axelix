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
import { Button, Modal, Tooltip } from "antd";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useParams } from "react-router";

import { useAuthority } from "@/hooks";
import { EAuthorities, type IShedLockState } from "@/models";
import { releaseShedLock } from "@/services";

import shared from "../../../shared.module.css";
import styles from "../styles.module.css";

interface IProps {
    lock: IShedLockState;
    releasing: boolean;
    onReleasingChange: (releasing: boolean) => void;
}

export const ReleaseButton = ({ lock, releasing, onReleasingChange }: IProps) => {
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
