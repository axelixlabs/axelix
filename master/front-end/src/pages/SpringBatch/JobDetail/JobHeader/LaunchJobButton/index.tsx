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
import { Button, Popover } from "antd";
import { useState } from "react";
import { useTranslation } from "react-i18next";

import { RunIcon } from "@/assets";
import type { ISpringBatchJob } from "@/models";

import { LaunchJobForm } from "./LaunchJobForm";

interface IProps {
    job: ISpringBatchJob;
    onChange: () => Promise<void>;
}

export const LaunchJobButton = ({ job, onChange }: IProps) => {
    const { t } = useTranslation();

    const [open, setOpen] = useState(false);

    return (
        <Popover
            open={open}
            onOpenChange={setOpen}
            trigger="click"
            placement="bottomRight"
            align={{ overflow: { shiftX: true, adjustY: true } }}
            arrow={false}
            destroyOnHidden
            content={<LaunchJobForm job={job} onChange={onChange} onClose={() => setOpen(false)} />}
        >
            <Button icon={<RunIcon />} type="primary">
                {t("SpringBatch.launchJob")}
            </Button>
        </Popover>
    );
};
