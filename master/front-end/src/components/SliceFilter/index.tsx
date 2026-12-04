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
import { FilterOutlined } from "@ant-design/icons";

import { Button, Popover, Tag } from "antd";
import { type MouseEvent, type ReactNode, useState } from "react";
import { useTranslation } from "react-i18next";

import styles from "./styles.module.css";

interface ISliceFilterTag {
    key: string;
    label: string;
    onClear: () => void;
}

interface IProps {
    label: string;
    tags: ISliceFilterTag[];
    renderForm: (close: () => void) => ReactNode;
}

export const SliceFilter = ({ label, tags, renderForm }: IProps) => {
    const { t } = useTranslation();

    const [open, setOpen] = useState<boolean>(false);

    const clearTag = (event: MouseEvent<HTMLElement>, onClear: () => void): void => {
        event.preventDefault();
        onClear();
    };

    return (
        <>
            <Popover
                trigger="click"
                placement="bottomLeft"
                autoAdjustOverflow={false}
                arrow={false}
                open={open}
                onOpenChange={setOpen}
                destroyOnHidden
                align={{ offset: [0, 10] }}
                styles={{
                    root: { paddingBottom: "var(--axelix-space-6)" },
                    container: { padding: 0, borderRadius: "var(--axelix-border-radius-large)", overflow: "hidden" },
                }}
                content={renderForm(() => setOpen(false))}
            >
                <Button
                    className={`${styles.Trigger} ${tags.length ? styles.Filtered : ""}`}
                    icon={<FilterOutlined />}
                    aria-expanded={open}
                >
                    {label}
                    <span className={styles.TriggerValue}>
                        {tags.length
                            ? t("MultiSelectFilter.selected", { count: tags.length })
                            : t("MultiSelectFilter.all")}
                    </span>
                    <span className={styles.Caret} aria-hidden="true">
                        ▾
                    </span>
                </Button>
            </Popover>

            {tags.map(({ key, label: tagLabel, onClear }) => (
                <Tag
                    key={key}
                    closable
                    onClose={(event) => clearTag(event, onClear)}
                    className={`TextUltraSmall ${styles.Selected}`}
                >
                    {tagLabel}
                </Tag>
            ))}
        </>
    );
};
