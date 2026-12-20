# Dockerfile for the OSS (community) distribution of Axelix Master.
FROM eclipse-temurin:27-jre-alpine AS temurin
FROM alpine:3.25 AS runtime

ENV JAVA_HOME=/opt/java/openjdk
ENV PATH="$JAVA_HOME/bin:$PATH" LANG=en_US.UTF-8 LANGUAGE=en_US:en LC_ALL=en_US.UTF-8
COPY --from=temurin /opt/java/openjdk /opt/java/openjdk

RUN apk add --no-cache --upgrade \
    ca-certificates coreutils fontconfig musl-locales musl-locales-lang p11-kit-trust ttf-dejavu tzdata \
    "busybox>=1.38.0-r13" \
    "busybox-binsh>=1.38.0-r13" \
    "ssl_client>=1.38.0-r13" \
    "openssl>=3.5.9-r1" \
    "libssl3>=3.5.9-r1" \
    "libcrypto3>=3.5.9-r1" \
    "libfontenc>=1.1.10-r0" \
    "libexpat>=2.11.0-r0" \
    "zlib>=1.4-r0" \
    "libpng>=1.6.59-r0" \
    "brotli-libs>=1.2.1-r0" \
    "musl>=1.2.6-r3" \
    "musl-utils>=1.2.6-r3"

FROM runtime AS training

WORKDIR /application

COPY build/libs/master.jar master.jar

# Step 1: Record class loading profile (training run — app may crash without infra, that's expected)
RUN java \
    -XX:AOTMode=record \
    -XX:AOTConfiguration=app.aotconf \
    -Dspring.main.web-application-type=none \
    -Daxelix.master.auth.jwt.algorithm=HMAC256 \
    -Daxelix.master.auth.jwt.signing-key=8DrZJSOJ8vkbxdjUB3sSsyeiG4Xidf1sDNmJq1Slkkn \
    -Daxelix.master.discovery.auto.enabled=false \
    -Dspring.context.exit=onRefresh \
    -jar /application/master.jar

# Step 2: Create AOT cache without CPU-specific adapters to avoid SIGILL on other CPUs
RUN java \
    -XX:+UnlockDiagnosticVMOptions \
    -XX:-AOTAdapterCaching \
    -XX:AOTMode=create \
    -XX:AOTConfiguration=app.aotconf \
    -XX:AOTCache=app.aot \
    -jar /application/master.jar

# Stage: final runtime image
FROM runtime AS final

VOLUME /tmp

# Configure non-root user
RUN adduser -S axelix

WORKDIR /application
# The default SQLite database is created in the working directory at startup.
RUN chown axelix /application
USER axelix

COPY --from=training /application/master.jar ./
COPY --from=training /application/app.aot ./

# JVM options
ENV JAVA_ERROR_FILE_OPTS="-XX:ErrorFile=/tmp/java_error.log"
ENV JAVA_HEAP_DUMP_OPTS="-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp"
ENV JAVA_ON_OUT_OF_MEMORY_OPTS="-XX:+CrashOnOutOfMemoryError"
ENV JAVA_GC_LOG_OPTS="-Xlog:gc*,safepoint:/tmp/gc.log::filecount=10,filesize=100M"

ENTRYPOINT exec java \
    -XX:AOTCache=app.aot \
    $JAVA_HEAP_DUMP_OPTS \
    $JAVA_ON_OUT_OF_MEMORY_OPTS \
    $JAVA_ERROR_FILE_OPTS \
    $JAVA_GC_LOG_OPTS \
    -cp master.jar \
    org.springframework.boot.loader.launch.JarLauncher
