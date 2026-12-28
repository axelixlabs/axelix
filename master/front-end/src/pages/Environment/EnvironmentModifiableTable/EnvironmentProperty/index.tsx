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
import { Copy, RiskChip } from "@/components";
import { propertyRisks } from "@/helpers";
import type { IEnvProperty } from "@/models";

import { EnvironmentPropertyValue } from "../../EnvironmentPropertyValue";

import styles from "./styles.module.css";

interface IProps {
    /**
     * Single property
     */
    property: IEnvProperty;
}

export const EnvironmentProperty = ({ property }: IProps) => {
    const { name } = property;
    const risks = propertyRisks(property);

    return (
        <>
            <div className={styles.MainWrapper}>
                <div />

                <div className={styles.KeyChunk}>
                    <span className={`TextUltraSmall ${styles.Key}`}>{name}</span>
                    <Copy text={name} />
                    {risks.map((risk) => (
                        <RiskChip risk={risk} key={risk.kind} />
                    ))}
                </div>

                <EnvironmentPropertyValue property={property} />
            </div>
        </>
    );
};
