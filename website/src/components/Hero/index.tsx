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
import { AiInstallPrompt } from "../AiInstallPrompt";

import { HeroActions } from "./HeroActions";
import { HeroBackground } from "./HeroBackground";
import { HeroHeadline } from "./HeroHeadline";
import { HeroRotator } from "./HeroRotator";
import { HeroVideo } from "./HeroVideo";
import styles from "./styles.module.css";

export const Hero = () => {
    return (
        <header className={styles.MainWrapper}>
            <HeroBackground />

            <div className={`MainContainer ${styles.InnerWrapper}`}>
                <div className={styles.ContentWrapper}>
                    <HeroHeadline />

                    <HeroRotator />

                    <div className={styles.ActionsGroup}>
                        <HeroActions />

                        <AiInstallPrompt />
                    </div>
                </div>

                <HeroVideo youtubeId="qlq7HRxeEDg" posterSrc="/hero-video-poster.jpg" />
            </div>
        </header>
    );
};
