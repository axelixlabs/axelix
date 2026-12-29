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
import { SectionLabel } from "../../SectionLabel";

import styles from "./styles.module.css";

export const InstallTopSection = () => {
    return (
        <div className={styles.MainWrapper}>
            <div>
                <SectionLabel index="04" label="Install" />
                <h2 className={styles.Title}>
                    Install Axelix
                    <span className={styles.Details}> Master. Add library & plugin - that&#39;s all you need</span>
                </h2>
            </div>
            <p className={styles.IntroText}>
                Pick how you run things - Docker Compose, Kubernetes or even on just VMs or bare metal. Install the
                Axelix Master, drop the starter and plugin into your app. The installation is intentionally very simple
                and requires very small amount of configuration.
            </p>
        </div>
    );
};
