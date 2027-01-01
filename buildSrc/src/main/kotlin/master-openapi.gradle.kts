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
import nullability.NullabilityWindowCheckTask
import org.gradle.api.plugins.quality.Pmd
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
    java
    id("org.openapi.generator")
}

val generateTypescriptModels = tasks.register("generateTypescriptModels")
val typescriptOutput = layout.projectDirectory.dir("front-end/dist/generated")

tasks.named<Delete>("clean") {
    delete(typescriptOutput)
}

tasks.named("check") {
    dependsOn(generateTypescriptModels)
}

val openApiDir = layout.projectDirectory.dir("openapi").asFile
val specDocuments = openApiDir.listFiles()
    ?.filter { it.extension == "yaml" || it.extension == "yml" }
    ?.sortedBy { it.absolutePath }
    .orEmpty()

val checkNullabilityWindow = tasks.register<NullabilityWindowCheckTask>("checkNullabilityWindow") {
    group = "verification"
    description = "Fails when a nullable property of the external API outlived the backward-compatibility window"

    axelixVersion.set(project.version.toString())
    rootDirectory.set(rootProject.layout.projectDirectory)
    documents.from(specDocuments)
}

tasks.named("check") {
    dependsOn(checkNullabilityWindow)
}

specDocuments.forEach { document ->
    val bundle = document.nameWithoutExtension
    val pascal = bundle.split('-').joinToString("") { part -> part.replaceFirstChar(Char::uppercase) }
    val outputRoot = layout.buildDirectory.dir("generated/openapi/$bundle").get().asFile

    val generateJava = tasks.register<GenerateTask>("openApiGenerate$pascal") {
        generatorName.set("java")
        library.set("resttemplate")
        inputSpec.set(document.absolutePath)
        outputDir.set(outputRoot.absolutePath)
        cleanupOutput.set(true)
        modelPackage.set("com.axelixlabs.axelix.master.api.external.contract")

        globalProperties.set(mapOf("models" to "", "modelDocs" to "false", "modelTests" to "false"))

        // The code works with Instant, while the generator maps date-time to OffsetDateTime by default.
        typeMappings.set(mapOf("OffsetDateTime" to "Instant"))
        importMappings.set(mapOf("OffsetDateTime" to "java.time.Instant"))

        configOptions.set(mapOf(
            "hideGenerationTimestamp" to "true",
            "openApiNullable" to "false",
            "serializationLibrary" to "jackson",
            "useBeanValidation" to "false",
            "annotationLibrary" to "none",
            "useJspecify" to "true",
        ))

        // The generator offers no option to suppress the @Generated annotation, so it is
        // dropped right after the generation, freeing the module from a javax.annotation-api
        // dependency.
        val rewriteRoot = outputRoot.resolve("src/main/java")
        doLast {
            rewriteRoot.walkTopDown().filter { it.extension == "java" }.forEach { source ->
                source.writeText(source.readText()
                    .lineSequence().filterNot { it.startsWith("@javax.annotation.Generated") }.joinToString("\n"))
            }
        }
    }

    // builtBy carries the task dependency to every consumer of the source set.
    val javaSources = files(outputRoot.resolve("src/main/java")).builtBy(generateJava)
    extensions.configure<JavaPluginExtension> {
        sourceSets.named(SourceSet.MAIN_SOURCE_SET_NAME) {
            java.srcDir(javaSources)
        }
    }

    val generateTypescript = tasks.register<GenerateTask>("openApiGenerate${pascal}Typescript") {
        generatorName.set("typescript-axios")
        inputSpec.set(document.absolutePath)
        outputDir.set(typescriptOutput.dir(bundle).asFile.absolutePath)
        cleanupOutput.set(true)
        apiPackage.set("apis")
        modelPackage.set("models")
        globalProperties.set(mapOf("models" to "", "modelDocs" to "false", "modelTests" to "false"))
        configOptions.set(mapOf("withSeparateModelsAndApi" to "true"))
    }

    generateTypescriptModels.configure {
        dependsOn(generateTypescript)
    }
}

tasks.withType<Pmd>().configureEach {
    exclude("**/api/external/contract/**")
}
