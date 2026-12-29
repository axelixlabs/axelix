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
"use client";
import Image from "next/image";
import { useRef } from "react";

import styles from "./styles.module.css";

export const ExamplePreview = () => {
    const dialog = useRef<HTMLDialogElement>(null);
    const screenshot = (
        <Image
            src="/solutions/quartz-orders.png"
            width={2380}
            height={2130}
            unoptimized
            alt="Quartz execution history showing a missing orders.csv file and a successful manual rerun"
        />
    );

    return (
        <>
            <button
                type="button"
                className={styles.Preview}
                aria-label="Enlarge the execution history screenshot"
                aria-haspopup="dialog"
                onClick={() => dialog.current?.showModal()}
            >
                {screenshot}
            </button>
            <dialog
                ref={dialog}
                className={styles.Lightbox}
                aria-label="Quartz execution history"
                onClick={(event) => {
                    if (event.target === event.currentTarget) {
                        event.currentTarget.close();
                    }
                }}
            >
                <button type="button" aria-label="Close preview" onClick={() => dialog.current?.close()}>
                    ×
                </button>
                {screenshot}
            </dialog>
        </>
    );
};
