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
import { ClockCircleOutlined, DeleteOutlined } from "@ant-design/icons";

import { App, Button } from "antd";
import type { AxiosError } from "axios";
import { useState } from "react";
import { Trans, useTranslation } from "react-i18next";

import { NoRequiredAuthorityTooltip } from "@/components";
import { extractErrorCode } from "@/helpers";
import { useAuthority, useConfirmableAction } from "@/hooks";
import { EAuthorities, type IErrorResponse, StatelessRequest } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    retentionDays: number;
    onDelete: () => Promise<unknown>;
    onDeleted: () => Promise<unknown>;
}

export const HistoryFooter = ({ retentionDays, onDelete, onDeleted }: IProps) => {
    const quartzAccess = useAuthority(EAuthorities.QUARTZ_MODIFY);

    const { t } = useTranslation();
    const { message } = App.useApp();
    const confirmAction = useConfirmableAction();

    const [deleteRequest, setDeleteRequest] = useState(StatelessRequest.inactive());

    const deleteHistory = (): void => {
        confirmAction({
            title: t("Quartz.deleteHistoryTitle"),
            content: t("Quartz.deleteHistoryDescription"),
            onOk() {
                setDeleteRequest(StatelessRequest.loading());

                onDelete()
                    .then(() => {
                        message.success(t("Quartz.historyDeleted"));

                        return onDeleted();
                    })
                    .then(() => setDeleteRequest(StatelessRequest.success()))
                    .catch((error: AxiosError<IErrorResponse>) => {
                        setDeleteRequest(StatelessRequest.error(extractErrorCode(error?.response?.data)));
                    });
            },
        });
    };

    return (
        <div className={styles.Footer}>
            <ClockCircleOutlined />
            <span className={styles.Retention}>
                <Trans
                    t={t}
                    i18nKey="Quartz.historyRetention"
                    count={retentionDays}
                    components={[<b key="0" className={styles.Days} />]}
                />
            </span>
            <NoRequiredAuthorityTooltip disabled={!quartzAccess}>
                <Button
                    type="text"
                    size="small"
                    danger
                    icon={<DeleteOutlined />}
                    loading={deleteRequest.loading}
                    disabled={!quartzAccess}
                    onClick={deleteHistory}
                >
                    {t("Quartz.deleteHistory")}
                </Button>
            </NoRequiredAuthorityTooltip>
        </div>
    );
};
