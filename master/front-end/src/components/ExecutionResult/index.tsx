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
import { useTranslation } from "react-i18next";

import { EllipsisTooltip } from "../EllipsisTooltip";

import styles from "./styles.module.css";

interface IProps {
    success: boolean;
    errorType: string | null;
    errorMessage: string | null;
}

export const ExecutionResult = ({ success, errorType, errorMessage }: IProps) => {
    const { t } = useTranslation();

    if (success) {
        return <span className={styles.ResultSucceeded}>✓ {t("ExecutionHistory.succeeded")}</span>;
    }

    const failure = errorType ?? t("ExecutionHistory.failed");

    return (
        <span className={styles.Result}>
            <EllipsisTooltip text={failure} className={`${styles.Mono} ${styles.ResultFailed}`}>
                ✕ {failure}
            </EllipsisTooltip>
            {errorMessage && <span className={styles.ResultMessage}>{errorMessage}</span>}
        </span>
    );
};
