import java.io.File
import net.ltgt.gradle.errorprone.errorprone

plugins {
    id("common")
    id("contracts")
    id("java-test-fixtures")
}

val jsonUnitAssertJVersion = "2.40.1"

dependencies {
    testFixturesImplementation("com.github.erosb:json-sKema:0.25.0")
    testFixturesImplementation("com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:2.18.3")

    // Compile: the generated contract classes carry Jackson annotations, which is the only piece
    // of Jackson we allow for these models: the annotations are honored by both Jackson 2 (Spring
    // Boot 2/3 starters) and Jackson 3 (Spring Boot 4 starter), and the compileOnly scope leaks
    // nothing onto the user's classpath.
    compileOnly("com.fasterxml.jackson.core:jackson-annotations:2.13.5")

    testImplementation("net.javacrumbs.json-unit:json-unit-assertj:${jsonUnitAssertJVersion}")

    // Test
    // Required for `testImplementation` dependencies to pick a version from.
    testImplementation("org.junit.jupiter:junit-jupiter-engine")
    testImplementation("org.junit.jupiter:junit-jupiter-params")
    testImplementation("org.assertj:assertj-core")
    testImplementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}

contracts {
    modelBasePackage.set("com.axelixlabs.axelix.common.contract")
}

// The generated contract classes cannot pass NullAway: a required property is non-null under
// JSpecify, yet the generator emits a Jackson-friendly no-arg constructor that leaves its field
// uninitialized.
tasks.named<JavaCompile>("compileJava") {
    options.errorprone {
        option("NullAway:UnannotatedSubPackages", "com.axelixlabs.axelix.common.contract(\\..*)?")
    }
}

// Test the shipped bytecode in isolation: source-set tests cannot detect broken relocation.
val repackagedTest = sourceSets.create("repackagedTest")
dependencies {
    add(repackagedTest.implementationConfigurationName, "org.junit.jupiter:junit-jupiter:5.11.4")
    add(repackagedTest.runtimeOnlyConfigurationName, "org.junit.platform:junit-platform-launcher:1.11.4")
    // Deliberately older application dependencies must coexist with the private JWT stack.
    add(repackagedTest.implementationConfigurationName, enforcedPlatform("com.fasterxml.jackson:jackson-bom:2.13.5"))
    add(repackagedTest.implementationConfigurationName, "com.fasterxml.jackson.core:jackson-databind")
    add(repackagedTest.implementationConfigurationName, "io.jsonwebtoken:jjwt-api:0.11.5")
    add(repackagedTest.runtimeOnlyConfigurationName, "io.jsonwebtoken:jjwt-impl:0.11.5")
    add(repackagedTest.runtimeOnlyConfigurationName, "io.jsonwebtoken:jjwt-jackson:0.11.5")
}
val starterJars = (2..4).map {
    project(":sbs:axelix-spring-boot-$it-starter").tasks.named<Jar>("jar")
}
tasks.register<Test>("repackagedTest") {
    description = "Verifies JWT isolation and interoperability in the repackaged starter JARs."
    group = "verification"
    dependsOn(starterJars)
    inputs.files(starterJars)
    testClassesDirs = repackagedTest.output.classesDirs
    classpath = repackagedTest.runtimeClasspath
    systemProperty("axelix.starter.jars", starterJars.joinToString(File.pathSeparator) {
        it.get().archiveFile.get().asFile.absolutePath
    })
    useJUnitPlatform()
}
