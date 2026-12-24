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
import { DeleteOutlined } from "@ant-design/icons";

import { App, Button } from "antd";
import type { AxiosError } from "axios";
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { NoRequiredAuthorityTooltip } from "@/components";
import { extractErrorCode } from "@/helpers";
import { useConfirmableAction } from "@/hooks";
import { type IErrorResponse, StatelessRequest } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    disabled?: boolean;
    onDelete: () => Promise<unknown>;
    onDeleted: () => Promise<unknown>;
}

export const DeleteHistoryFooter = ({ disabled = false, onDelete, onDeleted }: IProps) => {
    const { t } = useTranslation();
    const { message } = App.useApp();
    const confirmAction = useConfirmableAction();

    const [deleteRequest, setDeleteRequest] = useState(StatelessRequest.inactive());

    const deleteHistory = (): void => {
        confirmAction({
            title: t("ExecutionHistory.deleteHistoryTitle"),
            content: t("ExecutionHistory.deleteHistoryDescription"),
            onOk() {
                setDeleteRequest(StatelessRequest.loading());

                onDelete()
                    .then(() => {
                        message.success(t("ExecutionHistory.historyDeleted"));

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
            <NoRequiredAuthorityTooltip disabled={disabled}>
                <Button
                    type="text"
                    size="small"
                    danger
                    icon={<DeleteOutlined />}
                    loading={deleteRequest.loading}
                    disabled={disabled}
                    onClick={deleteHistory}
                >
                    {t("ExecutionHistory.deleteHistory")}
                </Button>
            </NoRequiredAuthorityTooltip>
        </div>
    );
};
