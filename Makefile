.PHONY: clean clean-playgrounds clean-all build build-playground build-all spotless spotless-all \
        publish-local build-plugins publish-starter-sb-2 publish-starter-sb-3 publish-starter-sb-4 \
        build-boot-2-maven-mvc build-boot-2-gradle-mvc \
        build-boot-3-maven-mvc build-boot-3-gradle-mvc \
        build-boot-4-maven-mvc build-boot-4-gradle-mvc \
        build-boot-4-gradle-webflux publish-plugins \
        publish-gradle-plugin publish-maven-plugin master-oss master-oss-image

BUILD_SB2             ?= true
BUILD_SB3             ?= true
BUILD_SB4             ?= true

clean:
	./gradlew clean

clean-playgrounds:
	cd playgrounds/boot-2-maven-mvc && ./mvnw clean
	cd playgrounds/boot-2-gradle-mvc && ./gradlew clean
	cd playgrounds/boot-3-maven-mvc && ./mvnw clean
	cd playgrounds/boot-3-gradle-mvc && ./gradlew clean
	cd playgrounds/boot-4-maven-mvc && ./mvnw clean
	cd playgrounds/boot-4-gradle-mvc && ./gradlew clean
	cd playgrounds/boot-4-gradle-webflux && ./gradlew clean

clean-all: clean clean-playgrounds

spotless:
	./gradlew spotlessApply

spotless-all:
	./gradlew spotlessApply
	cd playgrounds/boot-2-maven-mvc && ./mvnw spring-javaformat:apply
	cd playgrounds/boot-2-gradle-mvc && ./gradlew spotlessApply
	cd playgrounds/boot-3-maven-mvc && ./mvnw spotless:apply
	cd playgrounds/boot-3-gradle-mvc && ./gradlew spotlessApply
	cd playgrounds/boot-4-maven-mvc && ./mvnw spring-javaformat:apply
	cd playgrounds/boot-4-gradle-mvc && ./gradlew spotlessApply
	cd playgrounds/boot-4-gradle-webflux && ./gradlew spotlessApply

publish-local:
	./gradlew publishToMavenLocal

build:
	@echo "=== Running Backend Build ==="
	./gradlew build

master-oss:
	./gradlew master-oss:build

compile:
	./gradlew compileJava

master-oss-image: master-oss
	docker build -t master-oss:local -f master-oss/Dockerfile master-oss

re-build:
	@echo "=== Running Backend Build ==="
	./gradlew build --no-build-cache --no-configuration-cache --rerun-tasks

build-plugins:
	./gradlew :plugins:axelix-gradle-plugin:build :plugins:axelix-maven-plugin:build

build-all: build build-plugins
	$(MAKE) build-playground BUILD_SB2="true" BUILD_SB3="true" BUILD_SB4="true"

# BUILD PLAYGROUND PROJECTS
# Listed as plain prerequisites (not recursive $(MAKE) calls). Starter publication is modeled
# as each playground build's own prerequisite (see below), not listed here as a sibling - sibling
# prerequisites are not ordered under make -j, so that would let a build start before its starter
# is published.
PLAYGROUND_TARGETS :=
ifeq ($(BUILD_SB2),true)
PLAYGROUND_TARGETS += build-boot-2-maven-mvc build-boot-2-gradle-mvc
endif
ifeq ($(BUILD_SB3),true)
PLAYGROUND_TARGETS += build-boot-3-gradle-mvc build-boot-3-maven-mvc
endif
ifeq ($(BUILD_SB4),true)
PLAYGROUND_TARGETS += build-boot-4-maven-mvc build-boot-4-gradle-mvc \
                      build-boot-4-gradle-webflux
endif

build-playground: publish-plugins $(PLAYGROUND_TARGETS)

LOCAL_JAVA_17 := $(firstword $(wildcard \
    $(JAVA_17_HOME) \
    $(HOME)/.jdks/liberica-17* \
    $(HOME)/.jdks/temurin-17* \
    $(HOME)/.sdkman/candidates/java/17*))

LOCAL_JAVA_21 := $(firstword $(wildcard \
    $(JAVA_21_HOME) \
    $(HOME)/.jdks/liberica-21* \
    $(HOME)/.jdks/temurin-21* \
    $(HOME)/.sdkman/candidates/java/21*))

LOCAL_JAVA_25 := $(firstword $(wildcard \
    $(JAVA_25_HOME) \
    $(HOME)/.jdks/liberica-25* \
    $(HOME)/.jdks/temurin-25* \
    $(HOME)/.sdkman/candidates/java/25*))

# PUBLISH STARTERS
publish-starter-sb-2:
	@echo "=== Publishing Spring Boot 2 Axelix Starter ==="
	./gradlew :sbs:axelix-spring-boot-2-starter:publishToMavenLocal

publish-starter-sb-3:
	@echo "=== Publishing Spring Boot 3 Axelix Starter ==="
	./gradlew :sbs:axelix-spring-boot-3-starter:publishToMavenLocal

publish-starter-sb-4:
	@echo "=== Publishing Spring Boot 4 Axelix Starter ==="
	./gradlew :sbs:axelix-spring-boot-4-starter:publishToMavenLocal

# PUBLISH PLUGINS
publish-plugins: publish-gradle-plugin publish-maven-plugin

publish-gradle-plugin:
	@echo "=== Publishing Axelix Gradle Plugin ==="
	./gradlew :plugins:axelix-gradle-plugin:publishToMavenLocal

publish-maven-plugin:
	@echo "=== Publishing Axelix Maven Plugin ==="
	./gradlew :plugins:axelix-maven-plugin:publishToMavenLocal

# BUILD SPECIFIC PLAYGROUNDS
build-boot-2-maven-mvc: publish-maven-plugin publish-starter-sb-2
	@echo "=== Building boot-2-maven-mvc ==="
	cd playgrounds/boot-2-maven-mvc && JAVA_HOME=$(LOCAL_JAVA_17) ./mvnw package -B

build-boot-2-gradle-mvc: publish-gradle-plugin publish-starter-sb-2
	@echo "=== Building boot-2-gradle-mvc ==="
	cd playgrounds/boot-2-gradle-mvc && JAVA_HOME=$(LOCAL_JAVA_21) ./gradlew build

build-boot-3-maven-mvc: publish-maven-plugin publish-starter-sb-3
	@echo "=== Building boot-3-maven-mvc ==="
	cd playgrounds/boot-3-maven-mvc && JAVA_HOME=$(LOCAL_JAVA_25) ./mvnw package -B

build-boot-3-gradle-mvc: publish-gradle-plugin publish-starter-sb-3
	@echo "=== Building boot-3-gradle-mvc ==="
	cd playgrounds/boot-3-gradle-mvc && JAVA_HOME=$(LOCAL_JAVA_17) ./gradlew build

build-boot-4-maven-mvc: publish-maven-plugin publish-starter-sb-4
	@echo "=== Building boot-4-maven-mvc ==="
	cd playgrounds/boot-4-maven-mvc && JAVA_HOME=$(LOCAL_JAVA_17) ./mvnw package -B

build-boot-4-gradle-mvc: publish-gradle-plugin publish-starter-sb-4
	@echo "=== Building boot-4-gradle-mvc ==="
	cd playgrounds/boot-4-gradle-mvc && JAVA_HOME=$(LOCAL_JAVA_17) ./gradlew build

build-boot-4-gradle-webflux: publish-gradle-plugin publish-starter-sb-4
	@echo "=== Building boot-4-gradle-webflux ==="
	cd playgrounds/boot-4-gradle-webflux && JAVA_HOME=$(LOCAL_JAVA_17) ./gradlew build