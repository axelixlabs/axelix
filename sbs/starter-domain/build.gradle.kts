import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    id("shared")
    id("java-test-fixtures")
    kotlin("jvm") version "2.4.10"
}

val springBootTestPlatformVersion = "2.7.18"

val jsonUnitAssertJVersion = "2.40.1"

dependencies {
    // Self
    api(project(":common"))

    // Test
    testImplementation(platform("org.springframework.boot:spring-boot-dependencies:$springBootTestPlatformVersion"))
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-actuator")
    testImplementation("org.springframework:spring-web")
    testImplementation("com.h2database:h2")
    testImplementation("com.squareup.okhttp3:mockwebserver")
    testImplementation("digital.pragmatech.testing:spring-test-profiler:0.2.3")
    testImplementation("net.javacrumbs.json-unit:json-unit-assertj:${jsonUnitAssertJVersion}")

    // Gradle needs it to launch the Junit tests, and, unfortunately, spring-boot-starter-test in 2.x
    // does NOT include the launcher, however, it includes the Junit engine, so, we need the launcher only
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    if (name == "compileJava") {
        options.release = 11
    } else {
        options.release = 17
    }

    options.compilerArgs.add("-parameters")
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

                // Additional Test Suites do not inherit production dependencies automatically.
                implementation(project(":sbs:starter-domain"))
            }

            targets {
                all {
                    testTask.configure {
                        shouldRunAfter(test)
                    }
                }
            }
        }
    }
}

tasks {
    withType(KotlinJvmCompile::class).configureEach {
        if (name == "compileKotlin") {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_11)
        } else {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        }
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
}

tasks.register<JavaExec>("jmh") {
    group = "verification"
    description = "Measures SlidingWindow latency and allocations with JMH."
    classpath = jmh.runtimeClasspath
    mainClass.set("org.openjdk.jmh.Main")
    args("-foe", "true", "-prof", "gc")
    args(providers.gradleProperty("jmhArgs").orElse("SlidingWindowBenchmark").get().trim().split(Regex("\\s+")))
}
