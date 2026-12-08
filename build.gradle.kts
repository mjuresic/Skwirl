// Top-level build file. Module configuration lives in the build-logic convention plugins (ADR-0002).
plugins {
    // `apply false`: puts each plugin on the build classpath once, at one version, for the convention plugins to apply.
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
    alias(libs.plugins.firebase.perf) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover)
}

val ktlintVersion = libs.versions.ktlint.get()
val composeRulesVersion = libs.versions.composeRules.get()

spotless {
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**", ".agents/**")
        ktlint(ktlintVersion)
            .customRuleSets(
                listOf("io.nlopez.compose.rules:ktlint:$composeRulesVersion"),
            )
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**", ".agents/**")
        ktlint(ktlintVersion)
    }
}

// Merged coverage: each module's `coverage` variant (debug for Android, jvm for Kotlin; skwirl.quality) feeds one root
// report. :core:testing is left out on purpose: it holds test fakes, which are not production code to measure.
dependencies {
    kover(project(":app"))
    kover(project(":core:data"))
    kover(project(":core:designsystem"))
    kover(project(":core:domain"))
    kover(project(":feature:weather"))
}

kover {
    currentProject {
        createVariant("coverage") {}
    }
}

// Every module with a build file must apply a skwirl.* convention plugin, which registers its `qualityCheck`; a module
// without one fails this gate instead of silently escaping it. Parent folders such as :core have no build file.
val moduleQualityChecks =
    subprojects
        .filter { it.buildFile.exists() }
        .map { "${it.path}:qualityCheck" }

// The one local and CI gate (SPEC §4.1). Task paths are strings so they resolve lazily and stay configuration-cache safe.
// Instrumented tests need a device and run separately.
tasks.register("qualityCheck") {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    description = "Runs formatting and every module's Lint, Detekt and unit test gates, and writes the merged coverage reports."
    dependsOn("spotlessCheck", "koverXmlReportCoverage", "koverHtmlReportCoverage")
    dependsOn(moduleQualityChecks, ":feature:weather:verifyRoborazziDebug")
}
