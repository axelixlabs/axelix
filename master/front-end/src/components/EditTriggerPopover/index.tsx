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
import { EditOutlined } from "@ant-design/icons";

import { Button, Popover } from "antd";
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { NoRequiredAuthorityTooltip } from "../NoRequiredAuthorityTooltip";

import { type ITriggerFormConfig, TriggerForm } from "./TriggerForm";

interface IProps extends ITriggerFormConfig {
    accessible: boolean;
    disabled?: boolean;
}

export const EditTriggerPopover = ({ accessible, disabled, ...formConfig }: IProps) => {
    const { t } = useTranslation();

    const [open, setOpen] = useState(false);

    return (
        <Popover
            open={open}
            onOpenChange={setOpen}
            trigger="click"
            placement="bottomRight"
            destroyOnHidden
            title={t("EditTrigger.editTrigger")}
            content={<TriggerForm {...formConfig} onClose={() => setOpen(false)} />}
        >
            <NoRequiredAuthorityTooltip disabled={!accessible}>
                <Button icon={<EditOutlined />} disabled={!accessible || disabled}>
                    {t("EditTrigger.editTrigger")}
                </Button>
            </NoRequiredAuthorityTooltip>
        </Popover>
    );
};
