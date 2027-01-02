import Dependencies.jspecifyVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    id("shared")
    id("com.axelixlabs.axelix-internal")
    id("com.axelixlabs.autoconfig")
    // What version of Kotlin are we going to use here...?
    kotlin("jvm") version "2.5.0"
}

val springBootVersion = "3.0.13"
val springCloudVersion = "2022.0.4"

val jsonUnitAssertJVersion = "2.40.1"
val lombokVersion = "1.18.48"
val shedLockVersion = "5.16.0"

dependencies {
    // Self
    compileOnly(project(":sbs:starter-domain"))

    // Impl
    implementation(platform("org.springframework.boot:spring-boot-dependencies:${springBootVersion}"))
    implementation(platform("org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"))
    implementation("org.slf4j:slf4j-api")

    // Compile
    compileOnly("org.springframework.boot:spring-boot-starter-actuator")
    compileOnly("org.springframework.boot:spring-boot-starter-web")
    compileOnly("org.springframework.boot:spring-boot-starter-webflux")
    compileOnly("org.springframework.cloud:spring-cloud-context")
    compileOnly("org.springframework.boot:spring-boot-starter-data-jpa")
    compileOnly("org.springframework.kafka:spring-kafka")
    compileOnly("com.github.ben-manes.caffeine:caffeine")
    compileOnly("io.micrometer:micrometer-core")
    compileOnly("org.springframework.boot:spring-boot-starter-log4j2")

    compileOnly("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")

    compileOnly("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:${shedLockVersion}") {
        exclude(group = "org.springframework")
    }
    compileOnly("org.quartz-scheduler:quartz")
    compileOnly("org.springframework.batch:spring-batch-core")

    // processor
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor:${springBootVersion}")

    // Test
    testImplementation(project(":sbs:starter-domain"))
    testImplementation(testFixtures(project(":sbs:starter-domain")))
    testImplementation("org.springframework.boot:spring-boot-starter-actuator")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-quartz")
    testImplementation("org.springframework.batch:spring-batch-core")
    testImplementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-webflux")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa")
    testImplementation("org.springframework.cloud:spring-cloud-starter")
    testImplementation("org.springframework.kafka:spring-kafka")
    testImplementation("org.springframework.kafka:spring-kafka-test")
    testImplementation("com.h2database:h2")
    testImplementation("com.github.ben-manes.caffeine:caffeine")
    testImplementation("com.squareup.okhttp3:mockwebserver")
    testImplementation("com.squareup.okhttp3:okhttp")
    testImplementation("digital.pragmatech.testing:spring-test-profiler:0.5.2")
    testImplementation("com.tngtech.archunit:archunit:1.5.1")
    testImplementation("net.javacrumbs.json-unit:json-unit-assertj:${jsonUnitAssertJVersion}")
    testCompileOnly("org.projectlombok:lombok:${lombokVersion}")
    testAnnotationProcessor("org.projectlombok:lombok:${lombokVersion}")
    testImplementation("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:${shedLockVersion}") {
        exclude(group = "org.springframework")
    }
    testImplementation("net.javacrumbs.shedlock:shedlock-spring:${shedLockVersion}") {
        exclude(group = "org.springframework")
    }
    testImplementation("org.awaitility:awaitility")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
    options.release = 17
}

testing {
    suites {
        val test by getting(JvmTestSuite::class) {}

        val concurrencyTestsSuite = "concurrencyTest"

        register<JvmTestSuite>(concurrencyTestsSuite) {

            sources {
                kotlin {
                    setSrcDirs(listOf("src/$concurrencyTestsSuite/kotlin"))
                }
            }

            dependencies {
                implementation("org.jetbrains.lincheck:lincheck:3.7")
                implementation("org.jetbrains.kotlin:kotlin-stdlib")
                implementation("org.jspecify:jspecify:${jspecifyVersion}")

                // This is the dependency for the compiled production. Additional Test Suites do not have them
                // in any of their Gradle configurations.
                implementation(project(":sbs:axelix-spring-boot-3-starter"))
                implementation(platform("org.springframework.boot:spring-boot-dependencies:${springBootVersion}"))
                implementation("org.springframework:spring-context")
            }

            targets {
                all {
                    testTask.configure {

                        // Soft-dependency on the default Test Suite (like basic junit unit/integration tests)
                        shouldRunAfter(test)
                    }
                }
            }
        }
    }
}

tasks {
    withType(KotlinJvmCompile::class).configureEach {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Benchmarks have their own classpath and are not included in published artifacts or check.
val jmh = sourceSets.create("jmh") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

val jmhVersion = "1.37"
dependencies {
    add(jmh.implementationConfigurationName, "org.openjdk.jmh:jmh-core:$jmhVersion")
    add(jmh.annotationProcessorConfigurationName, "org.openjdk.jmh:jmh-generator-annprocess:$jmhVersion")
    add(
        jmh.implementationConfigurationName,
        platform("org.springframework.boot:spring-boot-dependencies:${springBootVersion}")
    )
    add(jmh.implementationConfigurationName, project(":sbs:starter-domain"))
    add(jmh.implementationConfigurationName, "org.springframework:spring-context-support")
    add(jmh.implementationConfigurationName, "com.github.ben-manes.caffeine:caffeine")
    add(jmh.implementationConfigurationName, "io.micrometer:micrometer-core")
}

tasks.register<JavaExec>("jmh") {
    group = "verification"
    description = "Measures Spring cache lookup throughput with and without Axelix instrumentation."
    classpath = jmh.runtimeClasspath
    mainClass.set("org.openjdk.jmh.Main")
    args("-foe", "true", "-prof", "gc")
    args(providers.gradleProperty("jmhArgs").orElse("CacheLookupBenchmark").get().trim().split(Regex("\\s+")))
}

axelix {
    properties.put("version", rootProject.version.toString())
}
