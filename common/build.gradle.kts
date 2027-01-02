import java.io.File
import net.ltgt.gradle.errorprone.errorprone

plugins {
    id("shared")
    id("master-starter-contracts")
    id("java-test-fixtures")
}

val jacksonVersion = "2.23.1"
val springBootTestPlatformVersion = "2.7.18"
val jsonUnitAssertJVersion = "2.40.1"

dependencies {
    testFixturesImplementation("com.github.erosb:json-sKema:0.33.0")
    testFixturesImplementation("com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:2.23.1")

    // Keep the JWT serializer compatible with Jackson 2.13 on Spring Boot 2.7.
    compileOnly(platform("com.fasterxml.jackson:jackson-bom:${jacksonVersion}"))
    compileOnly("com.fasterxml.jackson.core:jackson-databind")

    // Compile: the generated contract classes carry Jackson annotations, which is the only piece
    // of Jackson we allow for these models: the annotations are honored by both Jackson 2 (Spring
    // Boot 2/3 starters) and Jackson 3 (Spring Boot 4 starter), and the compileOnly scope leaks
    // nothing onto the user's classpath.
    compileOnly("com.fasterxml.jackson.core:jackson-annotations")

    // Test
    testImplementation(platform("org.springframework.boot:spring-boot-dependencies:$springBootTestPlatformVersion"))
    testImplementation("net.javacrumbs.json-unit:json-unit-assertj:${jsonUnitAssertJVersion}")
    testImplementation("org.junit.jupiter:junit-jupiter-engine")
    testImplementation("org.junit.jupiter:junit-jupiter-params")
    testImplementation("org.assertj:assertj-core")
    testImplementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-test")

    // Spring Boot 2's test starter omits the JUnit launcher required by Gradle.
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 11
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
