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
import { type PropsWithChildren, useRef, useState } from "react";

interface IProps {
    text: string;
    className: string;
    shortened?: boolean;
}

export const EllipsisTooltip = ({ text, className, shortened = false, children = text }: PropsWithChildren<IProps>) => {
    const textRef = useRef<HTMLSpanElement>(null);
    const [open, setOpen] = useState<boolean>(false);

    const isTruncated = (): boolean => {
        const element = textRef.current;

        return !!element && (element.scrollWidth > element.clientWidth || element.scrollHeight > element.clientHeight);
    };

    return (
        <Tooltip
            title={text}
            open={open}
            onOpenChange={(visible) => setOpen(visible && (shortened || isTruncated()))}
            styles={{ root: { maxWidth: "90vw" } }}
        >
            <span ref={textRef} className={className}>
                {children}
            </span>
        </Tooltip>
    );
};
