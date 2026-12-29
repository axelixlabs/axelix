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
import { CheckIcon, ChevronDownIcon, ComposeIcon, DockerIcon, K8sIcon, ServerIcon } from "@/assets";
import { EInstallMethod, IInstallMethods } from "@/models";

import { useEffect, useRef } from "react";

import { AiInstallPrompt } from "../../../AiInstallPrompt";
import { INSTALLATION_METHODS } from "../installationMethods";

import styles from "./styles.module.css";

const METHODS: IInstallMethods[] = [
    {
        key: EInstallMethod.DOCKER,
        label: "Docker",
        icon: <DockerIcon width="22" height="22" />,
    },
    {
        key: EInstallMethod.COMPOSE,
        label: "Docker Compose",
        icon: <ComposeIcon width="22" height="22" />,
    },
    {
        key: EInstallMethod.K8S,
        label: "Kubernetes",
        icon: <K8sIcon width="22" height="22" />,
    },
    {
        key: EInstallMethod.BARE,
        label: "Bare Metal / VMs",
        icon: <ServerIcon width="22" height="22" />,
    },
];

interface IProps {
    installMethod: EInstallMethod;
    setInstallMethod: (method: EInstallMethod, restart?: boolean) => void;
}

export const InstallerMethods = ({ installMethod, setInstallMethod }: IProps) => {
    const picker = useRef<HTMLDetailsElement>(null);
    const trigger = useRef<HTMLElement>(null);
    const selected = METHODS.find(({ key }) => key === installMethod)!;

    useEffect(() => {
        const closeOutside = (event: Event) => {
            const menu = picker.current;
            if (menu?.open && !menu.contains(event.target as Node)) {
                menu.open = false;
            }
        };
        document.addEventListener("pointerdown", closeOutside);
        document.addEventListener("focusin", closeOutside);
        return () => {
            document.removeEventListener("pointerdown", closeOutside);
            document.removeEventListener("focusin", closeOutside);
        };
    }, []);

    const closePicker = () => {
        if (picker.current) {
            picker.current.open = false;
        }
        trigger.current?.focus({ preventScroll: true });
    };

    return (
        <aside className={styles.MainWrapper}>
            <details
                ref={picker}
                className={styles.MethodPicker}
                onKeyDown={(event) => {
                    if (event.key === "Escape") {
                        closePicker();
                    }
                }}
            >
                <summary ref={trigger} aria-label={`Installation method: ${selected.label}`}>
                    {selected.label}
                    <ChevronDownIcon aria-hidden="true" />
                </summary>
                <div className={styles.MethodList}>
                    {METHODS.map(({ key, label, icon }) => (
                        <button
                            key={key}
                            type="button"
                            aria-pressed={key === installMethod}
                            onClick={() => {
                                if (key !== installMethod) {
                                    setInstallMethod(key, true);
                                }
                                closePicker();
                            }}
                        >
                            <span aria-hidden="true">{icon}</span>
                            {label}
                            {key === installMethod && <CheckIcon className={styles.Check} aria-hidden="true" />}
                        </button>
                    ))}
                </div>
            </details>

            {METHODS.map(({ key, icon, label }) => (
                <button
                    key={key}
                    className={`${styles.MethodButton} ${installMethod === key ? styles.ActiveButton : ""}`}
                    type="button"
                    onClick={() => setInstallMethod(key)}
                >
                    <span className={styles.Icon}>{icon}</span>
                    {label}
                </button>
            ))}

            <AiInstallPrompt compact />

            <div className={styles.MethodFooter}>
                <p className={styles.Description}>{INSTALLATION_METHODS[installMethod].description}</p>
                <a
                    className={styles.Documentations}
                    href={INSTALLATION_METHODS[installMethod].href}
                    target="_blank"
                    rel="noopener noreferrer"
                >
                    Read Documentation <span className={styles.Arrow}>→</span>
                </a>
            </div>
        </aside>
    );
};
