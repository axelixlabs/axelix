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
import { FALLBACK_VERSION, useAxelixVersion } from "@/hooks/useAxelixVersion";

import { BuildSnippets, IBuildToolProps } from "../Snippets/BuildSnippet";

export const StarterMini = ({ artifact, buildTool, setBuildTool }: IBuildToolProps & { artifact: string }) => {
    const { version } = useAxelixVersion();
    const axelixActualVersion = version ?? FALLBACK_VERSION;

    const blocks: { label: string; code: string }[] = [
        {
            label: "Gradle Kotlin DSL",
            code: `implementation("com.axelixlabs:${artifact}:${axelixActualVersion}")`,
        },
        {
            label: "Gradle Groovy DSL",
            code: `implementation 'com.axelixlabs:${artifact}:${axelixActualVersion}'`,
        },
        {
            label: "Maven",
            code: `<dependency>
    <groupId>com.axelixlabs</groupId>
    <artifactId>${artifact}</artifactId>
    <version>${axelixActualVersion}</version>
</dependency>`,
        },
    ];

    return <BuildSnippets blocks={blocks} buildTool={buildTool} setBuildTool={setBuildTool} />;
};
