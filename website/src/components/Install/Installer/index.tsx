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
import { useAxelixVersion } from "@/hooks/useAxelixVersion";
import { EInstallConfigurationVariant, EInstallMethod, EInstallOpenSelect, ESpringBootVariant } from "@/models";
import { installSpringBootArtifact } from "@/utils";

import { BareMetal } from "./Snippets/BareMetal";
import { ComposeSnippet } from "./Snippets/ComposeSnippet";
import { DockerSnippet } from "./Snippets/DockerSnippet";
import { K8sSnippet } from "./Snippets/K8sSnippet";
import { useEffect, useRef, useState } from "react";

import { CopySnippet } from "./CopySnippet";
import { InstallThirdStep } from "./InstallThirdStep";
import { InstallerBoardFooter } from "./InstallerBoardFooter";
import { InstallerBoardHeader } from "./InstallerBoardHeader";
import { InstallerFooter } from "./InstallerFooter";
import { InstallerMethods } from "./InstallerMethods";
import { PluginMini } from "./PluginMini";
import { StarterMini } from "./StarterMini";
import styles from "./styles.module.css";

const STEP_TITLES = ["Run Axelix Master", "Add the Spring Boot starter", "Add the build plugin", "Configure your app"];

export const Installer = () => {
    const [installMethod, setInstallMethod] = useState<EInstallMethod>(EInstallMethod.DOCKER);

    const [installStep, setInstallStep] = useState<1 | 2 | 3 | 4>(1);
    const [springBootVariant, setSpringBootVariant] = useState<ESpringBootVariant>(ESpringBootVariant.SPRING_BOOT_2);
    const [installConfiguration, setInstallConfiguration] = useState<EInstallConfigurationVariant>(
        EInstallConfigurationVariant.YAML,
    );
    const [buildTool, setBuildTool] = useState("Gradle Kotlin DSL");
    const installer = useRef<HTMLDivElement>(null);
    const stepHeading = useRef<HTMLHeadingElement>(null);
    const activeSnippetRef = useRef<HTMLElement>(null);

    const [openSelect, setOpenSelect] = useState<EInstallOpenSelect>(EInstallOpenSelect.NULL);
    const axelixVersionData = useAxelixVersion();

    const selectRef = useRef<HTMLDivElement>(null);

    // On Kubernetes Master discovers the services on its own, so there is no "Configure" step.
    const installStepsCount = installMethod === EInstallMethod.K8S ? 3 : 4;

    const changeInstallMethod = (method: EInstallMethod, restart = false) => {
        setInstallMethod(method);

        if (restart) {
            setInstallStep(1);
        } else if (method === EInstallMethod.K8S && installStep === 4) {
            setInstallStep(3);
        }
    };

    useEffect(() => {
        function onClick(e: MouseEvent) {
            if (!selectRef.current) {
                return;
            }

            if (!selectRef.current.contains(e.target as Node)) {
                setOpenSelect(EInstallOpenSelect.NULL);
            }
        }
        document.addEventListener("click", onClick);
        return () => document.removeEventListener("click", onClick);
    }, []);

    const renderRunCommand = () => {
        switch (installMethod) {
            case EInstallMethod.DOCKER:
                return <DockerSnippet refEl={activeSnippetRef} axelixVersionData={axelixVersionData} />;
            case EInstallMethod.COMPOSE:
                return <ComposeSnippet refEl={activeSnippetRef} axelixVersionData={axelixVersionData} />;
            case EInstallMethod.K8S:
                return <K8sSnippet refEl={activeSnippetRef} />;
            case EInstallMethod.BARE:
                return <BareMetal refEl={activeSnippetRef} axelixVersionData={axelixVersionData} />;
        }
    };

    return (
        <>
            <div className={styles.InstallerWrapper} ref={installer}>
                <InstallerMethods installMethod={installMethod} setInstallMethod={changeInstallMethod} />

                <div className={styles.InstallerBoardWrapper}>
                    <h3 className={styles.StepHeading} ref={stepHeading} tabIndex={-1}>
                        <span>
                            Step {installStep} of {installStepsCount}
                        </span>
                        {STEP_TITLES[installStep - 1]}
                    </h3>
                    <div className={styles.InstallerBoardInnerWrapper}>
                        <InstallerBoardHeader
                            installStep={installStep}
                            setInstallStep={setInstallStep}
                            installStepsCount={installStepsCount}
                            selectRef={selectRef}
                            fileLabel={installMethod === EInstallMethod.COMPOSE ? "Compose YAML" : "Shell"}
                            openSelect={openSelect}
                            setOpenSelect={setOpenSelect}
                            setInstallConfiguration={setInstallConfiguration}
                            setSpringBootVariant={setSpringBootVariant}
                            springBootVariant={springBootVariant}
                            installConfiguration={installConfiguration}
                        >
                            {installStep !== 2 && installStep !== 3 && (
                                <CopySnippet activeSnippetRef={activeSnippetRef} />
                            )}
                        </InstallerBoardHeader>

                        <div className={styles.InstallerBoard}>
                            {installStep === 1 && renderRunCommand()}

                            {installStep === 2 && (
                                <StarterMini
                                    artifact={installSpringBootArtifact[springBootVariant]}
                                    buildTool={buildTool}
                                    setBuildTool={setBuildTool}
                                />
                            )}

                            {installStep === 3 && <PluginMini buildTool={buildTool} setBuildTool={setBuildTool} />}

                            {installStep === 4 && (
                                <InstallThirdStep
                                    installConfiguration={installConfiguration}
                                    activeSnippetRef={activeSnippetRef}
                                />
                            )}
                        </div>
                    </div>
                    {installStep === 1 && (
                        <p className={styles.TrialNote}>
                            For a trial, use the built-in JWT key. Set your own before deploying to production.
                        </p>
                    )}
                    <InstallerBoardFooter
                        installStep={installStep}
                        setInstallStep={(step) => {
                            setInstallStep(step);
                            requestAnimationFrame(() => {
                                const heading = stepHeading.current;
                                if (heading && heading.offsetWidth) {
                                    heading.focus({ preventScroll: true });
                                    const panel = installer.current;
                                    if (panel && panel.getBoundingClientRect().top < 80) {
                                        panel.scrollIntoView({ behavior: "instant" });
                                    }
                                }
                            });
                        }}
                        installStepsCount={installStepsCount}
                    />
                </div>
                <a
                    className={styles.Guide}
                    href="https://axelix.io/docs/start/getting-started"
                    target="_blank"
                    rel="noopener noreferrer"
                >
                    Read installation guide ↗
                </a>
            </div>
            <InstallerFooter />
        </>
    );
};
