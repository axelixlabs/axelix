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
import { Tag, type TagProps } from "antd";
import type { ReactNode } from "react";

import styles from "./styles.module.css";

interface IProps {
    children: ReactNode;
    color?: TagProps["color"];
    className?: string;
    closeIcon?: boolean;
    variant?: TagProps["variant"];
    onClose?: () => void;
}

// TODO: Add size="small" and remove the Chip class from the shared.module.css of Quartz and Spring Batch
export const StyledTag = ({ children, color, className, closeIcon, variant = "outlined", onClose }: IProps) => {
    return (
        <>
            <Tag
                variant={variant}
                closeIcon={closeIcon}
                color={color}
                onClose={onClose}
                className={`TextSmall ${styles.Tag} ${className ?? ""}`}
            >
                {children}
            </Tag>
        </>
    );
};
