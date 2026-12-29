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
import contract.ContractDocumentsValidator
import contract.ContractsExtension
import contract.invariants.stateful.ReleaseBaseline
import org.gradle.api.plugins.quality.Pmd
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

/**
 * Generates the wire classes of the Axelix Master <-> starter contracts from the OpenAPI
 * documents in :common, so that the yaml document stays the single source of truth of every
 * contract. Every document bundles related schemas; the generated classes are its models.
 */

plugins {
    java
    id("org.openapi.generator")
}

val contracts = extensions.create<ContractsExtension>("contracts")

val contractSources = fileTree("$rootDir/common/src/main/resources/contract") { include("**/*.yaml") }
    .sortedBy { it.absolutePath }
    .map { document ->
        // We re-define some local variables here, so that the doFirst closure below captures plain values instead of a
        // reference to the whole script object, which the configuration cache cannot serialize.
        val currentVersion = version.toString()
        val repoRoot = rootDir
        val featurePackage = document.parentFile.name.replace("-", "")
        val bundle = document.nameWithoutExtension
        val outputRoot = layout.buildDirectory.dir("generated/openapi/$bundle").get().asFile

        val generate = tasks.register<GenerateTask>(
            "openApiGenerate" + bundle.split('-').joinToString("") { part -> part.replaceFirstChar(Char::uppercase) }) {

            generatorName.set(if (featurePackage == "jwt") "contract.JwtJavaCodegen" else "java")
            library.set("resttemplate")
            inputSpec.set(document.absolutePath)
            outputDir.set(outputRoot.absolutePath)
            modelPackage.set(contracts.modelBasePackage.map { basePackage -> "$basePackage.$featurePackage" })

            if (featurePackage == "jwt") {
                schemaMappings.set(mapOf(
                    "JwtClaims" to "AxelixJwtToken",
                    "MasterJwtToken" to "AxelixJwtToken",
                ))
                forcedGenerateSchemas.set(listOf("JwtClaims"))
            }

            // These documents textually duplicate (parts of) metadata-feed.yaml's BasicRegistrationMetadata subtree
            // (GH-1666, see the yaml comments). Avoid duplicate classes: only generate the one model
            // the document actually adds; map everything else to metadata-feed's classes.
            val ownModel = mapOf(
                "heartbeat" to "HeartBeatMetadata",
                "heartbeatv2" to "HeartBeatMetadataV2",
                "initialregistrationrequest" to "InitialSelfRegistrationRequest",
                "masterping" to "MasterPing",
            )[featurePackage]
            if (ownModel != null) {
                globalProperties.set(mapOf("models" to ownModel, "modelDocs" to "false", "modelTests" to "false"))
                importMappings.set(contracts.modelBasePackage.map { basePackage ->
                    listOf(
                        "BasicRegistrationMetadata", "SoftwareVersions", "MemoryDetails", "HealthStatus", "InstanceFeature", "GarbageCollector",
                        "Insights", "HotSpotInsights", "InsightFeature", "ScheduledTaskExecution", "ScheduledTaskLaunchType", "PersistenceInsights",
                        "TransactionAggregatedProfile", "TransactionOrigin", "TransactionalKey", "ExecutionStats",
                        "CountedLazyLoadingTarget", "LazyLoadingTarget", "ExternalCallInsight", "TypeExternalCall",
                        "JpaEntities", "MappedEntity", "FlaggedAssociation", "Association", "AssociationProblem", "QuartzJobExecutionResult", "QuartzJobExecutionType",
                        "BatchJobExecution", "BatchJobExecutionType", "BatchStepExecution",
                    ).associateWith { schema -> "$basePackage.metadata.$schema" }
                })
            } else {
                globalProperties.set(mapOf("models" to "", "modelDocs" to "false", "modelTests" to "false"))
            }

            configOptions.set(mapOf(
                "hideGenerationTimestamp" to "true",
                "openApiNullable" to "false",
                "serializationLibrary" to "jackson",
                "useBeanValidation" to "false",
                "annotationLibrary" to "none",
                "useJspecify" to "true",
            ))

            doFirst {
                val baseline = ReleaseBaseline.find(repoRoot)
                if (baseline == null) {
                    logger.warn(
                        "No release tag (vX.Y.Z) is reachable in $repoRoot: the stateful "
                            + "contract checks of ${document.name} are skipped")
                }
                ContractDocumentsValidator.validate(document, currentVersion, baseline)
            }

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

        // builtBy carries the task dependency to every consumer of the source set, including sourcesJar.
        files(outputRoot.resolve("src/main/java")).builtBy(generate)
    }

sourceSets {
    main {
        java {
            // we have to add OpenApi generate POJOs into the source-set, since
            // POJOs are simple java classes that need to be compiled
            contractSources.forEach { srcDir(it) }
        }
    }
}

tasks.withType<Pmd>().configureEach {
    exclude("**/contract/**")
}
