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
package nullability

import com.fasterxml.jackson.databind.JsonNode
import contract.CompatibilityWindow
import contract.ContractSchema
import contract.Version
import java.nio.file.Path

/**
 * Checks the nullable properties of the external Axelix Master API that are marked with `x-axelix-required-since`
 * against the backward-compatibility window.
 *
 * The Master proxies the fields of Axelix Starter to its UI. A field that was introduced in the starter later
 * than the schema was born has to be nullable in the Master for as long as the starters older than the
 * `x-axelix-required-since` version are within the [CompatibilityWindow]. Once the window has passed for the version
 * being built, every supported starter sends the field, so it has to become required and non-null, and the marker
 * has to be removed. This check fails for a nullable property that outlived the window, and for a marker that cannot
 * be understood as an Axelix version.
 *
 * It is the nullability counterpart of the `DeprecationWindowCheck`.
 *
 * @author Chandra Sekhar Reddy
 */
object NullabilityWindowCheck {

    private const val REQUIRED_SINCE = "x-axelix-required-since"

    fun check(documents: List<Path>, root: Path, currentVersion: Version): List<String> =
        documents.flatMap { document ->
            val fileName = document.toFile().relativeToOrSelf(root.toFile()).invariantSeparatorsPath
            ContractSchema.parse(document.toFile().readBytes(), currentVersion)
                .flatMap { schema -> schema.properties }
                .mapNotNull { property -> problem(property, currentVersion) }
                .map { problem -> "$fileName: $problem" }
        }

    private fun problem(property: ContractSchema.Property, currentVersion: Version): String? {
        val since = property.node.get(REQUIRED_SINCE) ?: return null
        // Nothing to reconsider when the property is always present, so the marker is not even looked at
        if (property.required && !acceptsNull(property.node)) return null

        val name = "${property.schemaName}.${property.name}"
        // YAML reads an unquoted 1.10 as the number 1.1
        if (!since.isTextual) {
            return "$REQUIRED_SINCE of '$name' is not a string: the version has to be quoted"
        }
        val sinceVersion = CompatibilityWindow.parseSince(since.asText())
            ?: return "$REQUIRED_SINCE value '${since.asText()}' of '$name' is not a valid Axelix " +
                "version: expected 'major.minor' or 'major.minor.patch', for example '1.3'"

        return if (CompatibilityWindow.hasPassed(currentVersion, sinceVersion)) {
            "'$name' is required since ${since.asText()} and the compatibility window has passed " +
                "for the version being built ($currentVersion): make it required and non-null, " +
                "then remove $REQUIRED_SINCE"
        } else null
    }

    private fun acceptsNull(node: JsonNode): Boolean {
        val type = node.path("type")
        return type.asText() == "null"
            || type.any { it.asText() == "null" }
            || (node.path("oneOf") + node.path("anyOf")).any(::acceptsNull)
    }
}
