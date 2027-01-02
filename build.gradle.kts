import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone
import org.gradle.api.publish.maven.tasks.PublishToMavenRepository
import org.gradle.jvm.toolchain.JavaLanguageVersion
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.nio.file.Paths
import java.util.Base64
import kotlin.io.path.exists
import kotlin.io.path.readText

plugins {
    id("java")
    id("maven-publish")
    id("com.diffplug.spotless") version "8.12.0"
    id("pmd")
    id("signing")
    id("net.ltgt.errorprone") version "4.4.0"
    id("test-report-aggregation")
    id("com.gradleup.shadow") version "9.6.1" apply false
}

val projectNamespace = "com.axelixlabs"

allprojects {
    group = projectNamespace
    version = project.findProperty("axelixVersion")!!

    repositories {
        mavenCentral()
    }
}

dependencies {
    subprojects.forEach {
        testReportAggregation(it)
    }
}

val aggregateTestProfilerReports by tasks.register<Copy>("aggregateTestProfilerReports") {
    group = "reporting"
    description = "Aggregates spring-test-profiler HTML reports from all subprojects."

    subprojects.forEach { sub ->
        dependsOn(sub.tasks.withType<Test>())
        from(sub.layout.buildDirectory.dir("spring-test-profiler")) {
            into(sub.name)
        }
    }
    into(layout.buildDirectory.dir("reports/spring-test-profiler"))
}

tasks {
    check {
        dependsOn(testAggregateTestReport)
        dependsOn(aggregateTestProfilerReports)
        dependsOn(":common:repackagedTest")
    }
}

subprojects {

    apply(plugin = "java")
    apply(plugin = "com.diffplug.spotless")
    apply(plugin = "pmd")
    apply(plugin = "net.ltgt.errorprone")
    apply(plugin = "deprecation-window")
    apply(plugin = "nullability-window")

    dependencies {
        errorprone("com.google.errorprone:error_prone_core:2.54.0")
        errorprone("com.uber.nullaway:nullaway:0.14.4")
    }

    val customLicenseHeader = projectDir.resolve("../LICENSE_HEADER").toPath()
    val licenseHeaderFile = if (customLicenseHeader.exists()) customLicenseHeader else Paths.get("${rootDir.path}/LICENSE_HEADER")
    val licenseHeaderText = licenseHeaderFile.readText(charset = StandardCharsets.UTF_8)

    spotless {
        java {
            // TODO: Replace with official palantir-java-format when Java 27 compatibility is added.
            palantirJavaFormat("21.0.2")
                .groupArtifact("dev.openjavaformat:open-java-format")
            target("src/**/*.java")
            importOrder(
                "java",
                "javax",
                "jakarta",
                "",
                "org.springframework",
                "com.axelixlabs",
                "\\#"
            )
            forbidWildcardImports()
            trimTrailingWhitespace()
//            TODO:
//             For some reason, toggling comments like spotless:off / spotless:on
//             stopped working, disabled it for now
//            toggleOffOn()
            // TODO: removeUnusedImports may not always work https://github.com/diffplug/spotless/issues/2850
            removeUnusedImports("cleanthat-javaparser-unnecessaryimport")

            licenseHeader(licenseHeaderText)
        }

        kotlin {
            target("src/**/*.kt")
            trimTrailingWhitespace()
            // TODO:
            //  I would like to integrate detekt into spotless
            //  but spotless does not support it as of now https://github.com/diffplug/spotless/issues/143

            licenseHeader(licenseHeaderText)
        }

        // The java {} license header step skips package-info.java, so it is handled by a separate generic format.
        // These files may start with a Javadoc that must not be swallowed as an old header, hence the '/**' delimiter
        format("javaPackageInfo") {
            target("src/**/package-info.java")
            licenseHeader(licenseHeaderText, "(/\\*\\*|@|package )")
        }
    }

    testing {
        suites {
            withType<JvmTestSuite>().configureEach {
                useJUnitJupiter()
            }
        }
    }

    pmd {
        isIgnoreFailures = false
        isConsoleOutput = true
        toolVersion = "7.31.0"
        ruleSetFiles = files("${rootDir}/pmd.ruleset.xml")
    }

    tasks {
        // Enable custom Javadoc tags
        withType(Javadoc::class.java).configureEach {
            val options = options as StandardJavadocDocletOptions
            options.tags(
                "apiNote:a:API Note:",
                "implNote:a:Implementation Note:"
            )
        }

        withType(JavaCompile::class.java).configureEach {
            options.errorprone {
                // TODO Consider enable compilation warnings on first milestone release
                disableAllChecks = true
            }
        }

        named<JavaCompile>("compileJava") {
            options.errorprone {
                check("NullAway", CheckSeverity.ERROR)
                option("NullAway:AnnotatedPackages", "com.axelixlabs.axelix")
                option("NullAway:JSpecifyMode", true)
                option("NullAway:CheckOptionalEmptiness", true)
            }
        }

        check {
            dependsOn(pmdMain, pmdTest)
        }
    }
}

// Release compatibility jobs that swap the JVM used to launch starter tests.
// This property is supposed be supplied only during release builds. If it is not there, then
// Spring Boot starters will just use the same java version as it is configured in their toolchain

val starterTestJavaVersionPropertyName = "axelix.starter.tests.java.version"
val starterTestJavaVersion = providers.gradleProperty(starterTestJavaVersionPropertyName).orNull?.toInt()

val starterModules = listOf(
    project(":sbs:axelix-spring-boot-2-starter"),
    project(":sbs:axelix-spring-boot-3-starter"),
    project(":sbs:axelix-spring-boot-4-starter")
)

val gradlePluginModule = project(":plugins:axelix-gradle-plugin")
val pluginModules = listOf(
    gradlePluginModule,
    project(":plugins:axelix-maven-plugin")
)

val shadedModules = listOf(
    project(":sbs:starter-domain"),
    project(":common")
)

// Only the JWT implementation uses this private Jackson. Spring integrations and contract
// annotations outside the JWT model must continue to refer to the application's Jackson.
val embeddedStarterJwt = configurations.create("embeddedStarterJwt") {
    isCanBeConsumed = false
}
dependencies {
    add(embeddedStarterJwt.name, "com.fasterxml.jackson.core:jackson-databind:${Dependencies.embeddedJwtJacksonDatabindVersion}")
    add(embeddedStarterJwt.name, "io.jsonwebtoken:jjwt-api:${Dependencies.jsonwebtokenVersion}")
    add(embeddedStarterJwt.name, "io.jsonwebtoken:jjwt-impl:${Dependencies.jsonwebtokenVersion}")
    add(embeddedStarterJwt.name, "io.jsonwebtoken:jjwt-jackson:${Dependencies.jsonwebtokenVersion}")
}

val embeddedJwtPaths = listOf(
    "com/axelixlabs/axelix/common/auth/**",
    "com/axelixlabs/axelix/common/contract/jwt/TechUserJwtToken.class"
)
val embeddedStarterJwtJar by tasks.registering(ShadowJar::class) {
    archiveClassifier.set("embedded-dependencies")
    configurations = listOf(embeddedStarterJwt)
    shadedModules.forEach { module ->
        from(module.sourceSets.main.get().output) {
            include(embeddedJwtPaths)
        }
    }
    relocate("io.jsonwebtoken", "com.axelixlabs.axelix.internal.shaded.jjwt")
    relocate("com.fasterxml.jackson", "com.axelixlabs.axelix.internal.shaded.jackson")
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()
    append("META-INF/LICENSE")
    append("META-INF/NOTICE")
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
    exclude("module-info.class", "META-INF/versions/**/module-info.class")
}

val publishableModules = starterModules + pluginModules

if (starterTestJavaVersion != null) {
    configure(starterModules) {
        tasks.withType<Test>().configureEach {
            javaLauncher = javaToolchains.launcherFor {
                languageVersion = JavaLanguageVersion.of(starterTestJavaVersion)
            }
        }
    }
}

// Apply publishing and signing plugins to all starter and plugin modules
val mavenCentral = "ossrh-staging-api"
// the main publication that handles all the modules in the Axelix monorepo
val mainPublication = "main"
// this publication is created by axelix-gradle-plugin
val pluginMavenPublication = "pluginMaven"

configure(publishableModules) {
    val isGradlePluginModule = path == gradlePluginModule.path

    apply(plugin = "maven-publish")
    apply(plugin = "signing")

    java {
        withJavadocJar()
        withSourcesJar()
    }

    // Pack shared submodule classes, sources, and javadocs into a single fat artifact
    if (this@configure in starterModules) {
        tasks {
            jar {
                duplicatesStrategy = DuplicatesStrategy.WARN
                shadedModules.forEach {
                    from(it.sourceSets.main.get().output) {
                        exclude(embeddedJwtPaths)
                    }
                }
                from(embeddedStarterJwtJar.map { zipTree(it.archiveFile) }) {
                    exclude("META-INF/MANIFEST.MF")
                }
                manifest.attributes["Multi-Release"] = "true"
            }
            named<Jar>("sourcesJar") {
                duplicatesStrategy = DuplicatesStrategy.WARN
                shadedModules.forEach { from(it.sourceSets.main.get().allSource) }
            }
            withType<Javadoc> {
                shadedModules.forEach { source(it.sourceSets.main.get().allJava) }
                classpath = project.configurations.compileClasspath.get()
            }
            named<Jar>("javadocJar") {
                dependsOn(javadoc)
                duplicatesStrategy = DuplicatesStrategy.WARN
                from(javadoc.get().destinationDir)
            }
        }
    }

    publishing {
        repositories {

            maven {
                name = mavenCentral
                url = uri("https://ossrh-staging-api.central.sonatype.com/service/local/staging/deploy/maven2/")
                credentials {
                    username = System.getenv("PRODUCTION_MAVEN_CENTRAL_USERNAME")
                    password = System.getenv("PRODUCTION_MAVEN_CENTRAL_PASSWORD")
                }
            }
        }

        publications {

            // The java-gradle-plugin creates pluginMaven and the plugin marker publication itself. So, the main
            // publication must not really be added for gradle plugin
            if (!isGradlePluginModule) {
                register<MavenPublication>(mainPublication) {
                    from(components["java"])
                }
            }

            withType<MavenPublication>().configureEach {
                pom {
                    name.set(project.name)
                    description = "An AI-native monitoring solution for Java Spring Boot deployments"
                    url = "https://github.com/axelixlabs/axelix"

                    organization {
                        name.set("Axelix Labs")
                        url.set("https://github.com/axelixlabs")
                    }

                    licenses {
                        license {
                            name.set("GNU Lesser General Public License, Version 3.0")
                            url.set("https://www.gnu.org/licenses/lgpl-3.0.en.html")
                            distribution.set("repo")
                        }
                    }

                    scm {
                        url.set("https://github.com/axelixlabs/axelix")
                    }

                    developers {
                        developer {
                            name.set("Axelix Team")
                            email.set("hello@axelix.io")
                            organization.set("Axelix Labs")
                            organizationUrl.set("https://github.com/axelixlabs")
                        }
                    }
                }
            }
        }
    }

    val gpgPassphraseEnvVariableName = "PRODUCTION_GPG_SECRET_KEY_PASSPHRASE"
    val gpgSigningKeyIdEnvVariableName = "PRODUCTION_GPG_SECRET_KEY"

    val signingKey = System.getenv(gpgSigningKeyIdEnvVariableName)
    val signingPassword = System.getenv(gpgPassphraseEnvVariableName)

    signing {
        if (signingKey != null && signingPassword != null) {
            useInMemoryPgpKeys(signingKey, signingPassword)
        }
        publishing.publications.configureEach {
            signing.sign(this)
        }
    }

    gradle.taskGraph.whenReady {
        // Gradle plugin tests publish to a local test repository and should run without release signing keys.
        signing.isRequired = allTasks.any {
            it is PublishToMavenRepository &&
                !(it.repository.name == "functionalTest" && it.repository.url.scheme == "file")
        }

        if (signing.isRequired && (signingKey == null || signingPassword == null)) {
            throw GradleException(
                """
                Signing requires:
                1. $gpgSigningKeyIdEnvVariableName env var.
                2. $gpgPassphraseEnvVariableName env var.
                """.trimIndent()
            )
        }
    }

    // We're doing that as a hack. The problem is that for now, there is no "good" or standard way of publishing maven-like
    // artifacts from gradle build system to maven central (surprise!). They're currently working on it being fixed, but in order
    // to make the standard maven-publish plugin work, we need to add one more HTTP query to the Maven OSSRH registry. That is what is
    // actually happening here
    tasks.withType<PublishToMavenRepository>().configureEach {
        val triggerPublication =
            if (isGradlePluginModule) pluginMavenPublication else mainPublication
        val triggerTaskName =
            "publish${triggerPublication.replaceFirstChar(Char::uppercase)}PublicationTo" +
                "${mavenCentral.replaceFirstChar(Char::uppercase)}Repository"
        if (name == triggerTaskName) {
            mustRunAfter(
                tasks.withType<PublishToMavenRepository>().matching { it.name != triggerTaskName }
            )
            doLast {
                val endpoint =
                    "https://ossrh-staging-api.central.sonatype.com/manual/upload/defaultRepository/$projectNamespace"
                val username = System.getenv("PRODUCTION_MAVEN_CENTRAL_USERNAME")
                val password = System.getenv("PRODUCTION_MAVEN_CENTRAL_PASSWORD")

                if (username.isNullOrBlank() || password.isNullOrBlank()) {
                    throw GradleException(
                        "Missing OSSRH credentials for manual upload request after publication."
                    )
                }

                val credentials = "$username:$password"
                val basicAuthValue = Base64.getEncoder().encodeToString(credentials.toByteArray(StandardCharsets.UTF_8))

                val request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .header("Authorization", "Bearer $basicAuthValue")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build()

                val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
                if (response.statusCode() !in 200..299) {
                    throw GradleException(
                        "Manual OSSRH upload trigger failed with status ${response.statusCode()}: ${response.body()}"
                    )
                }
            }
        }
    }
}
