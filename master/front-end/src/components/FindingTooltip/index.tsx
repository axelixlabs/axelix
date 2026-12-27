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
import { type ReactElement, useEffect, useState } from "react";
import { useTranslation } from "react-i18next";

import type { IFinding } from "@/models";
import { palette } from "@/theme/tokens";

import styles from "./styles.module.css";

interface IProps {
    finding: IFinding;
    children: ReactElement;
}

const SEVERITY_COLORS = {
    1: palette.blue[200],
    2: palette.blue[400],
    3: palette.yellow[200],
    4: palette.orange[400],
    5: palette.red[300],
};

export const FindingTooltip = ({ finding, children }: IProps) => {
    const { t } = useTranslation();
    const [open, setOpen] = useState(false);
    const { findingId, title, rationale, category, concern, severity } = finding;

    useEffect(() => {
        if (!open) {
            return;
        }

        const dismiss = (event: KeyboardEvent) => {
            if (event.key === "Escape") {
                setOpen(false);
            }
        };

        document.addEventListener("keydown", dismiss);
        return () => document.removeEventListener("keydown", dismiss);
    }, [open]);

    return (
        <Tooltip
            trigger={["hover", "focus"]}
            open={open}
            onOpenChange={setOpen}
            color={palette.grey[900]}
            classNames={{ root: styles.Tooltip, container: styles.Content }}
            title={
                <>
                    <div className={styles.Code}>
                        <svg
                            width="16"
                            height="16"
                            viewBox="0 0 24 24"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth="2"
                            strokeLinecap="round"
                            aria-hidden="true"
                        >
                            <path d="M3 7V5a2 2 0 0 1 2-2h2m10 0h2a2 2 0 0 1 2 2v2m0 10v2a2 2 0 0 1-2 2h-2M7 21H5a2 2 0 0 1-2-2v-2m11-3 3 3" />
                            <circle cx="11" cy="11" r="4" />
                        </svg>
                        {findingId}
                    </div>
                    <h3>{title}</h3>
                    <p>{rationale}</p>
                    <dl>
                        <div>
                            <dt>{t("FindingTooltip.category")}</dt>
                            <dd>{t(`FindingTooltip.categories.${category}`)}</dd>
                        </div>
                        <div>
                            <dt>{t("FindingTooltip.concern")}</dt>
                            <dd>{t(`FindingTooltip.concerns.${concern}`)}</dd>
                        </div>
                        <div>
                            <dt>{t("FindingTooltip.severity")}</dt>
                            <dd className={styles.Score}>
                                <span
                                    className={styles.Meter}
                                    aria-hidden="true"
                                    style={{ color: SEVERITY_COLORS[severity] }}
                                >
                                    {[1, 2, 3, 4, 5].map((level) => (
                                        <span key={level} className={level <= severity ? styles.Filled : undefined} />
                                    ))}
                                </span>
                                <span>
                                    {severity}
                                    <span className={styles.Denominator}>/5</span>
                                </span>
                            </dd>
                        </div>
                    </dl>
                </>
            }
        >
            {children}
        </Tooltip>
    );
};
