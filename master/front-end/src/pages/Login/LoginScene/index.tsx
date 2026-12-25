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
import type { CSSProperties } from "react";

import {
    LoginGrid,
    LoginMaster,
    LoginSecurity,
    LoginServiceHighlight,
    LoginServices,
    LoginTileBatch,
    LoginTileCaches,
    LoginTileEnvironment,
    LoginTileLoggers,
    LoginTileQuartz,
    LoginTileScheduledTasks,
} from "@/assets";

import styles from "./styles.module.css";

// Top corners of the services that exchange signals with the layers above, in scene units
const SERVICES = [
    { x: 247, y: 504.5 },
    { x: 777, y: 569.5 },
    { x: 467, y: 614.5 },
    { x: 357, y: 559.5 },
    { x: 677, y: 619.5 },
    { x: 577, y: 669.5 },
];

// In the order in which the tiles follow each other along the orbit
const TILES = [
    { Icon: LoginTileBatch, label: "Batch" },
    { Icon: LoginTileEnvironment, label: "Environment" },
    { Icon: LoginTileLoggers, label: "Loggers" },
    { Icon: LoginTileCaches, label: "Caches" },
    { Icon: LoginTileScheduledTasks, label: "Scheduled tasks" },
    { Icon: LoginTileQuartz, label: "Quartz" },
];

// Offsets of the signals from the corner of their service, in scene units: a signal is centered above the service
// and stops at the surface of the service or of the Security layer
const SIGNAL_OFFSET_X = 75;
const SERVICE_SIGNAL_OFFSET_Y = 13;
const SECURITY_SIGNAL_OFFSET_Y = -193;

const SERVICE_INTERVAL_SECONDS = 1.5;
const TILE_INTERVAL_SECONDS = 9;
// How far the signals above the Security layer run ahead of the ones below it
const SECURITY_SIGNAL_LEAD_SECONDS = 0.72;

const sceneStyle = (x: number, y: number, delaySeconds: number): CSSProperties =>
    ({ "--x": x, "--y": y, "--delay": `${-delaySeconds}s` }) as CSSProperties;

/**
 * The purely decorative illustration of the Axelix architecture. The tiles are rendered twice, behind and in front
 * of the layers, and only one of the copies is visible at a time, which makes them circle around the layers.
 */
export const LoginScene = () => {
    const renderTiles = (className: string) =>
        TILES.map(({ Icon, label }, index) => (
            <div
                key={label}
                className={className}
                style={{ "--delay": `${-index * TILE_INTERVAL_SECONDS}s` } as CSSProperties}
            >
                <Icon />
                <span className={styles.TileLabel}>{label}</span>
            </div>
        ));

    return (
        <div className={styles.MainWrapper} aria-hidden="true">
            <div className={styles.Scene}>
                <LoginGrid className={`${styles.Layer} ${styles.Grid}`} />
                <LoginServices className={styles.Layer} />
                {SERVICES.map(({ x, y }, index) => (
                    <LoginServiceHighlight
                        key={x}
                        className={styles.ServiceHighlight}
                        style={sceneStyle(x, y, index * SERVICE_INTERVAL_SECONDS)}
                    />
                ))}
                {SERVICES.map(({ x, y }, index) => (
                    <span
                        key={x}
                        className={styles.ServiceSignal}
                        style={sceneStyle(
                            x + SIGNAL_OFFSET_X,
                            y + SERVICE_SIGNAL_OFFSET_Y,
                            index * SERVICE_INTERVAL_SECONDS,
                        )}
                    />
                ))}
                {renderTiles(`${styles.Tile} ${styles.TileBehind}`)}
                <LoginSecurity className={styles.Layer} />
                {SERVICES.map(({ x, y }, index) => (
                    <span
                        key={x}
                        className={`${styles.ServiceSignal} ${styles.SecuritySignal}`}
                        style={sceneStyle(
                            x + SIGNAL_OFFSET_X,
                            y + SECURITY_SIGNAL_OFFSET_Y,
                            index * SERVICE_INTERVAL_SECONDS + SECURITY_SIGNAL_LEAD_SECONDS,
                        )}
                    />
                ))}
                <LoginMaster className={styles.Layer} />
                {renderTiles(styles.Tile)}
            </div>
        </div>
    );
};
