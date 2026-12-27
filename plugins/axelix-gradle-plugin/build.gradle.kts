import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    `java-gradle-plugin`
}

repositories {
    mavenCentral()
}

// The plugin must run in Gradle 6.x daemons on Java 11.
tasks.compileJava {
    options.release = 11
}

// The functional tests only ever run on JVMs this build pins itself (see the test tasks below), so
// unlike the plugin they can use newer language features - most notably text blocks for the inline
// Gradle scripts. Java 17 is the ceiling, not the build JDK: TestKit runs the Gradle-under-test
// daemon on the same JVM as the tests, and Gradle 7.6.4 (legacyGradleTest) supports Java 19 at most.
tasks.compileTestJava {
    options.release = 17
}

gradlePlugin {
    plugins {
        create("axelix") {
            id = "com.axelixlabs.axelix"
            implementationClass = "com.axelixlabs.axelix.gradle.plugin.AxelixGradlePlugin"
        }
    }
}

// pinned to the 6.x line since 7.x requires Java 17+, above this plugin's Java 11 floor.
val jgitVersion = "6.10.1.202505221210-r"
val junitBomVersion = "5.14.4"
val assertjVersion = "3.27.7"
val jsonUnitVersion = "4.1.1"
val jacksonVersion = "2.18.2"
val cyclonedxVersion = "13.5.0"
dependencies {
    implementation("org.eclipse.jgit:org.eclipse.jgit:${jgitVersion}")
    // Compile-time only: at runtime CycloneDX is resolved into the isolated SBOM worker classpath
    // (see DependencySbomGenerator) so it stays off the shared plugin classpath (GH-2227).
    compileOnly("org.cyclonedx:cyclonedx-core-java:${cyclonedxVersion}")

    testImplementation(platform("org.junit:junit-bom:${junitBomVersion}"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:${assertjVersion}")
    testImplementation("net.javacrumbs.json-unit:json-unit-assertj:${jsonUnitVersion}")
    // json-unit needs a JSON backend at runtime; the plugin used to get Jackson from cyclonedx-core-java.
    testImplementation("com.fasterxml.jackson.core:jackson-databind:${jacksonVersion}")
    testImplementation(gradleTestKit())
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val currentJvmGradleVersions = listOf("9.5.1")
val gradle810Versions = listOf("8.10.2")
// The plugin supports Gradle 6.0+, but the test suite uses Java 17 or later.
val legacyGradleVersions = listOf("7.6.4")

// No single JVM can launch the whole supported Gradle range: Gradle 7.6 requires Java <= 19,
// Gradle 8.10.2 bundles a Groovy that can't compile build scripts on JDKs newer than it was
// released for (e.g. fails with "Unsupported class file major version" on JDK 25), and Gradle 9
// requires Java >= 17. The matrix is therefore split across test tasks bucketed by the JDK each Gradle version
// can run on, each pinned via a toolchain so results don't depend on whatever JDK happens to be on
// PATH/JAVA_HOME wherever the outer build is invoked from (console, CI, an IDE's own Gradle JVM,
// etc.) - the Gradle versions themselves are the behavioural axis.
tasks.test {
    useJUnitPlatform()
    javaLauncher = javaToolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(21)
    }
    systemProperty("axelix.test.gradle.versions", currentJvmGradleVersions.joinToString(separator = ","))
}

val gradle810Test by tasks.registering(Test::class) {
    description = "Runs the functional tests against Gradle 8.10.2 on a JDK it actually supports."
    group = "verification"
    useJUnitPlatform()

    val testSourceSet = sourceSets.test.get()
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath

    javaLauncher = javaToolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(21)
    }
    systemProperty("axelix.test.gradle.versions", gradle810Versions.joinToString(separator = ","))
    shouldRunAfter(tasks.test)
}

val legacyGradleTest by tasks.registering(Test::class) {
    description = "Runs the functional tests against legacy Gradle versions on a Java 17 toolchain."
    group = "verification"
    useJUnitPlatform()

    val testSourceSet = sourceSets.test.get()
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath

    // 17, not the build JDK: Gradle 7.6.4 supports Java 19 at most, and 17 is the highest LTS
    // below that (it also matches the test classes' bytecode level).
    javaLauncher = javaToolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(17)
    }
    systemProperty("axelix.test.gradle.versions", legacyGradleVersions.joinToString(separator = ","))
    shouldRunAfter(tasks.test)
}

tasks.check {
    dependsOn(tasks.test, gradle810Test)
}

// GH-2227 needs published metadata for Gradle's version conflict resolution.
val testRepository = layout.buildDirectory.dir("test-repository").get().asFile
publishing.repositories.maven {
    name = "functionalTest"
    url = testRepository.toURI()
}

// Start with an empty repository so earlier snapshots cannot affect this build.
val cleanTestRepository = tasks.register<Delete>("cleanTestRepository") {
    delete(testRepository)
}
tasks.withType<PublishToMavenRepository>().configureEach {
    if (name.endsWith("ToFunctionalTestRepository")) {
        dependsOn(cleanTestRepository)
    }
}

tasks.withType<Test>().configureEach {
    // legacyGradleTest runs on Gradle 7.x, where the CycloneDX plugin itself does not run.
    if (name != "legacyGradleTest") {
        dependsOn("publishAllPublicationsToFunctionalTestRepository")
        environment("AXELIX_TEST_PLUGIN_REPOSITORY", testRepository)
        systemProperty("axelix.test.plugin.version", version.toString())
    }
}