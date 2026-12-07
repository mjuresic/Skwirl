// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover) apply false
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

// The one local and CI gate (SPEC §4.1). Task paths are strings so they resolve lazily and stay configuration-cache safe.
// New modules must add their lint, detekt, test and coverage tasks here. Instrumented tests need a device and run separately.
// Coverage is per module while :app is the only one. With more modules (T-007), merge it here instead: apply Kover to the
// root, add `kover(project(...))` per module and create one custom Kover variant (debug for Android, jvm for Kotlin modules).
tasks.register("qualityCheck") {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    description = "Runs the formatting, Android Lint, Detekt and JVM unit test gates and writes the coverage reports."
    dependsOn(
        "spotlessCheck",
        ":app:lintDebug",
        ":app:lintRelease",
        ":app:detekt",
        ":app:testDebugUnitTest",
        ":app:koverXmlReportDebug",
        ":app:koverHtmlReportDebug",
    )
}
