// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt) apply false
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
