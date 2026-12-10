pluginManagement {
    val quarkusPluginVersion = providers.gradleProperty("quarkusPluginVersion").get()
    val kotlinVersion = providers.gradleProperty("kotlinVersion").get()
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id("io.quarkus") version quarkusPluginVersion
        kotlin("jvm") version kotlinVersion
        kotlin("plugin.allopen") version kotlinVersion
    }
}

rootProject.name = "bucket_list"

// The Android app (android/) is a separate Gradle build on purpose, see doc/tech_stack.md.
include("backend")
include("frontend")
include("e2e")
