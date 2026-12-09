rootProject.name = "boot-4-gradle-mvc"

pluginManagement {
    repositories {
        // Axelix artifacts (starter + build plugin) are resolved from the local Maven repo,
        // where `./gradlew publishToMavenLocal` on the monorepo publishes the current -SNAPSHOT.
        mavenLocal()
        gradlePluginPortal()
        mavenCentral()
    }
}
