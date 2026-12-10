pluginManagement {
    // Convention plugins (skwirl.*), see build-logic/ and ADR-0002.
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Skwirl"
include(":app")
include(":benchmark")
include(":core:data")
include(":core:designsystem")
include(":core:domain")
include(":core:testing")
include(":feature:journey")
include(":feature:weather")
