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

export const PluginMini = ({ buildTool, setBuildTool }: IBuildToolProps) => {
    const { version } = useAxelixVersion();
    const axelixActualVersion = version ?? FALLBACK_VERSION;

    const blocks: { label: string; code: string }[] = [
        {
            label: "Gradle Kotlin DSL",
            code: `plugins {
    id("com.axelixlabs.axelix") version "${axelixActualVersion}"
}`,
        },
        {
            label: "Gradle Groovy DSL",
            code: `plugins {
    id 'com.axelixlabs.axelix' version '${axelixActualVersion}'
}`,
        },
        {
            label: "Maven",
            code: `<plugin>
    <groupId>com.axelixlabs</groupId>
    <artifactId>axelix-maven-plugin</artifactId>
    <version>${axelixActualVersion}</version>
    <executions>
        <execution>
            <goals>
                <goal>axelix-generate-project-info</goal>
            </goals>
        </execution>
    </executions>
</plugin>`,
        },
    ];

    return <BuildSnippets blocks={blocks} buildTool={buildTool} setBuildTool={setBuildTool} />;
};
