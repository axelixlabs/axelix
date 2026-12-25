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
import { Popover } from "antd";
import { Fragment } from "react";

import { BurgerIcon } from "@/assets";
import { StyledTag } from "@/components";
import { type McpToolAnnotations } from "@/models";

import styles from "./styles.module.css";

interface IProps {
    /**
     * MCP tool annotations
     */
    annotations: McpToolAnnotations;
}

export const MCPCardFooter = ({ annotations }: IProps) => {
    const { readOnlyHint, idempotentHint, destructiveHint, openWorldHint } = annotations;

    const annotationItems = [
        { label: "Read-only", value: readOnlyHint },
        { label: "Idempotent", value: idempotentHint },
        { label: "Destructive", value: destructiveHint },
        { label: "Open-world", value: openWorldHint },
    ];

    const getTagClass = (value: boolean | null): string => {
        return value ? styles.GreenTag : styles.OrangeTag;
    };

    return (
        <div className={styles.Footer}>
            <div className={styles.FooterDisplayedAnnotations}>
                <StyledTag className={`TextUltraSmall ${getTagClass(readOnlyHint)}`}>Read-only</StyledTag>
                <StyledTag className={`TextUltraSmall ${getTagClass(idempotentHint)}`}>Idempotent</StyledTag>
            </div>

            <Popover
                title="Annotations"
                trigger="click"
                content={
                    <div className={styles.HiddenAnnotationWrapper}>
                        {annotationItems.map(({ label, value }) => (
                            <Fragment key={label}>
                                <div>{label}</div>
                                <div className={styles.HiddenAnnotationValue}>
                                    <StyledTag
                                        className={`TextUltraSmall ${getTagClass(value)} ${styles.AnnotationTag}`}
                                    >
                                        {String(value)}
                                    </StyledTag>
                                </div>
                            </Fragment>
                        ))}
                    </div>
                }
            >
                <BurgerIcon className={styles.BurgerIcon} />
            </Popover>
        </div>
    );
};
