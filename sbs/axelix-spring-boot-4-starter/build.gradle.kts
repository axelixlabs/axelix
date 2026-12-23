plugins {
    id("shared")
    id("com.axelixlabs.axelix-internal")
}

val springBootVersion = "4.0.6"
val springCloudVersion = "2025.1.0"

val jsonUnitAssertJVersion = "2.40.1"
val archUnitVersion = "1.4.2"
val shedLockVersion = "7.10.1"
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
    compileOnly("org.springframework.cloud:spring-cloud-context")
    compileOnly("org.springframework.boot:spring-boot-starter-data-jpa")
    compileOnly("org.springframework.kafka:spring-kafka")
    compileOnly("com.github.ben-manes.caffeine:caffeine")
    compileOnly("io.micrometer:micrometer-core")
    compileOnly("org.springframework.boot:spring-boot-starter-log4j2")
    // In Spring Boot 4 these auto-configurations/customizers moved into dedicated modules
    // that are no longer pulled in transitively by the web/actuator starters.
    compileOnly("org.springframework.boot:spring-boot-restclient")
    compileOnly("org.springframework.boot:spring-boot-cache")
    compileOnly("com.fasterxml.jackson.core:jackson-databind")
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
    testImplementation("com.fasterxml.jackson.core:jackson-databind")
    testImplementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-quartz")
    testImplementation("org.springframework.batch:spring-batch-core")
    testImplementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webflux")
    testImplementation("org.springframework.boot:spring-boot-starter-restclient")
    testImplementation("org.springframework.cloud:spring-cloud-starter")
    testImplementation("org.springframework.boot:spring-boot-starter-cache")
    testImplementation("org.springframework.kafka:spring-kafka")
    testImplementation("org.springframework.kafka:spring-kafka-test")
    testImplementation("com.h2database:h2")
    testImplementation("com.github.ben-manes.caffeine:caffeine")
    testImplementation("com.squareup.okhttp3:mockwebserver")
    testImplementation("com.squareup.okhttp3:okhttp")
    testCompileOnly("org.projectlombok:lombok:${lombokVersion}")
    testAnnotationProcessor("org.projectlombok:lombok:${lombokVersion}")

    testImplementation("net.javacrumbs.json-unit:json-unit-assertj:${jsonUnitAssertJVersion}")
    testImplementation("com.tngtech.archunit:archunit:${archUnitVersion}")
    testImplementation("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:${shedLockVersion}") {
        exclude(group = "org.springframework")
    }
    testImplementation("net.javacrumbs.shedlock:shedlock-spring:${shedLockVersion}")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
    options.release = 17
}

axelix {
    properties.put("version", rootProject.version.toString())
}
