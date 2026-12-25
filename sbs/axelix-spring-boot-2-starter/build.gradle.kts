plugins {
    id("shared")
    id("com.axelixlabs.axelix-internal")
}

val springBootVersion = "2.7.18"
val springCloudVersion = "2021.0.9"

val jsonUnitAssertJVersion = "2.40.1"
val archUnitVersion = "0.23.1"
val shedLockVersion = "4.48.0"
val lombokVersion = "1.18.48"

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
    compileOnly("org.springframework.boot:spring-boot-starter-data-jpa")
    compileOnly("org.springframework.cloud:spring-cloud-context")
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
    testImplementation("org.springframework.boot:spring-boot-starter-cache")
    testImplementation("org.springframework.kafka:spring-kafka")
    testImplementation("org.springframework.kafka:spring-kafka-test")
    testImplementation("com.h2database:h2")
    testCompileOnly("org.projectlombok:lombok:${lombokVersion}")
    testAnnotationProcessor("org.projectlombok:lombok:${lombokVersion}")
    testImplementation("com.github.ben-manes.caffeine:caffeine")
    testImplementation("com.squareup.okhttp3:mockwebserver")
    testImplementation("com.squareup.okhttp3:okhttp")
    testImplementation("net.javacrumbs.json-unit:json-unit-assertj:${jsonUnitAssertJVersion}")
    testImplementation("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:${shedLockVersion}") {
        exclude(group = "org.springframework")
    }
    testImplementation("net.javacrumbs.shedlock:shedlock-spring:${shedLockVersion}") {
        exclude(group = "org.springframework")
    }
    testImplementation("org.awaitility:awaitility")

    // ArchUnit 0.23.1 is the last release on slf4j-api 1.7.x (1.0.0+ requires slf4j 2.x).
    // Spring Boot 2.7.x transitively brings slf4j-api 1.7.36 + logback 1.2.x, which slf4j 2.x
    // does not detect, so test logging silently falls back to NOP.
    // - https://github.com/TNG/ArchUnit/releases/tag/v1.0.0
    // - https://github.com/spring-projects/spring-boot/issues/34708
    // - https://www.slf4j.org/codes.html#ignoredBindings
    testImplementation("com.tngtech.archunit:archunit:${archUnitVersion}")

    // Test Runtime

    // Gradle needs it to launch the Junit tests, and, unfortunately, spring-boot-starter-test in 2.x
    // does NOT include the launcher, however, it includes the Junit engine, so, we need the launcher only
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.compileJava {
    options.compilerArgs.add("-parameters")
    options.release = 11
}

tasks.compileTestJava {
    options.compilerArgs.add("-parameters")
    options.release = 17
}

axelix {
    properties.put("version", rootProject.version.toString())
}
