buildscript {
  repositories {
    mavenCentral()
  }
  dependencies {
    classpath("commons-io:commons-io:2.22.0")
    classpath("org.apache.commons:commons-lang3:3.20.0")
  }
}

plugins {
  java
  checkstyle
  id("org.springframework.boot") version "3.5.0"
  id("io.spring.dependency-management") version "1.1.7"
  id("org.graalvm.buildtools.native") version "0.10.6"
  id("org.cyclonedx.bom") version "3.4.1"
  id("com.diffplug.spotless") version "8.6.0"
  id("io.spring.nohttp") version "0.0.11"
  // Pinned to the released 1.1.0 (compatibility window playground): verifies the current master still
  // manages services built with an older Axelix starter/plugin.
  id("com.axelixlabs.axelix") version "1.1.0"
}

// Spring Boot AOT / GraalVM native (enabled by the org.graalvm.buildtools.native plugin) requires a
// non-empty 'group': its processAot/processTestAot tasks derive the generated-sources package from it.
group = "io.axelix.playground"
version = "3.5.0-SNAPSHOT"

java {
  toolchain {
    languageVersion.set(JavaLanguageVersion.of(17))
  }
}
val javaVersionString =
    JavaVersion
        .toVersion(
            java.toolchain.languageVersion
                .get()
                .asInt(),
        ).toString()

repositories {
  mavenLocal()
  mavenCentral()
}

val springJavaformatCheckstyleVersion by ext("0.0.46")
val webjarsLocatorLiteVersion by ext("1.1.0")
val webjarsFontawesomeVersion by ext("4.7.0")
val webjarsBootstrapVersion by ext("5.3.6")

configurations.all {
  resolutionStrategy.cacheChangingModulesFor(0, TimeUnit.SECONDS)
}

dependencies {
  // Pinned to the released 1.1.0 (compatibility window playground).
  implementation("com.axelixlabs:axelix-spring-boot-3-starter:1.1.0")
  implementation("org.springframework.boot:spring-boot-starter-cache")
  implementation("org.springframework.boot:spring-boot-starter-data-jpa")
  implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
  implementation("org.springframework.boot:spring-boot-starter-web")
  implementation("org.springframework.boot:spring-boot-starter-validation")
  implementation("javax.cache:cache-api")
  implementation("jakarta.xml.bind:jakarta.xml.bind-api")
  // Deliberately a discontinued dependency (demo): Janino's repository is archived, so Axelix reports it
  // as SUNSET. Note: the dependency health check needs Axelix 1.2.0+, so it only surfaces once this
  // playground moves off the 1.1.0 pin.
  implementation("org.codehaus.janino:janino")

  runtimeOnly("org.springframework.boot:spring-boot-starter-actuator")
  runtimeOnly("org.webjars:webjars-locator-lite:$webjarsLocatorLiteVersion")
  runtimeOnly("org.webjars.npm:bootstrap:$webjarsBootstrapVersion")
  runtimeOnly("org.webjars.npm:font-awesome:$webjarsFontawesomeVersion")
  runtimeOnly("com.github.ben-manes.caffeine:caffeine")
  runtimeOnly("com.h2database:h2")
  runtimeOnly("com.mysql:mysql-connector-j")
  runtimeOnly("org.postgresql:postgresql")

  developmentOnly("org.springframework.boot:spring-boot-devtools")

  testImplementation("org.springframework.boot:spring-boot-starter-test")
  testImplementation("org.springframework.boot:spring-boot-testcontainers")
  testImplementation("org.springframework.boot:spring-boot-docker-compose")
  testImplementation("org.testcontainers:junit-jupiter")
  testImplementation("org.testcontainers:mysql")
}

tasks.named<Test>("test") {
  useJUnitPlatform()
}

checkstyle {
  configDirectory.set(project.file("src/checkstyle"))
  configFile = file("src/checkstyle/nohttp-checkstyle.xml")
}

tasks.named<Checkstyle>("checkstyleNohttp") {
  configDirectory.set(project.file("src/checkstyle"))
  configFile = file("src/checkstyle/nohttp-checkstyle.xml")
  notCompatibleWithConfigurationCache("The NoHTTP Checkstyle task captures the project model.")
}

tasks.wrapper {
  gradleVersion = "8.14.3"
  distributionType = Wrapper.DistributionType.ALL
}

spotless {
  java {
    palantirJavaFormat("2.90.0")
    target("src/**/*.java")
    forbidWildcardImports()
    trimTrailingWhitespace()
    removeUnusedImports("cleanthat-javaparser-unnecessaryimport")
  }

  kotlin {
    target("src/**/*.kt")
    trimTrailingWhitespace()
  }
}
