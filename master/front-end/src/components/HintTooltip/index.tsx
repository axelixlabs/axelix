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
import { Tooltip } from "antd";
import type { TooltipPlacement } from "antd/es/tooltip";
import type { PropsWithChildren, ReactNode } from "react";

import { palette } from "@/theme/tokens";

import styles from "./styles.module.css";

interface IProps {
    /**
     * The rich content shown inside the tooltip.
     */
    content: ReactNode;

    /**
     * Tooltip position relative to the trigger.
     */
    placement?: TooltipPlacement;

    /**
     * Text size inside the tooltip.
     */
    textSize?: "caption" | "body";
}

/**
 * A neutral, design-aligned tooltip: a dark surface with light text, distinct from the accented
 * {@link InfoTooltip}. The trigger is provided as children.
 */
export const HintTooltip = ({
    children,
    content,
    placement = "top",
    textSize = "caption",
}: PropsWithChildren<IProps>) => {
    return (
        <Tooltip
            title={
                <div className={`${textSize === "body" ? "TextSmall" : "TextUltraSmall"} ${styles.Content}`}>
                    {content}
                </div>
            }
            placement={placement}
            color={palette.grey[900]}
            styles={{ container: { padding: 0 } }}
        >
            {children}
        </Tooltip>
    );
};
