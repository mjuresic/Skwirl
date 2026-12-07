package com.mobile.skwirl.buildlogic

import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.Lint
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.gradle.language.base.plugins.LifecycleBasePlugin
import java.io.File

/**
 * `skwirl.quality`: the per-module half of the SPEC §4.1 gates (applied by every module convention plugin).
 *
 * - Android Lint with the shared `config/lint/lint.xml`, failing on warnings (ADR-0005). JVM modules get the standalone
 *   `com.android.lint` plugin so Android modules analyse them too instead of treating them as external jars.
 * - Detekt 1.23.8, syntax-only, over every source set (ADR-0005).
 * - Kover with one `coverage` variant (Android `debug` or Kotlin `jvm`) that the root merges into one report.
 * - A module `qualityCheck` task (lint debug+release, detekt, unit tests) that the root `qualityCheck` depends on.
 *
 * Spotless runs once at the root over all Kotlin and Gradle Kotlin script files.
 */
class QualityConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val qualityCheck =
                tasks.register(QUALITY_CHECK) {
                    group = LifecycleBasePlugin.VERIFICATION_GROUP
                    description = "Runs this module's Android Lint, Detekt and JVM unit test gates."
                }
            configureDetekt(qualityCheck)
            pluginManager.apply("org.jetbrains.kotlinx.kover")
            pluginManager.withPlugin("com.android.application") { configureAndroidGates(qualityCheck) }
            pluginManager.withPlugin("com.android.library") { configureAndroidGates(qualityCheck) }
            pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
                pluginManager.apply("com.android.lint")
                extensions.configure<Lint> { applySharedPolicy(sharedLintConfig()) }
                configureCoverageVariant("jvm")
                qualityCheck.configure { dependsOn("lint", "test") }
            }
        }
    }

    private fun Project.configureDetekt(qualityCheck: TaskProvider<*>) {
        pluginManager.apply("io.gitlab.arturbosch.detekt")
        extensions.configure<DetektExtension> {
            config.setFrom(rootProject.file("config/detekt/detekt.yml"))
            buildUponDefaultConfig = true
            // All source sets: the plugin's default list omits androidTest and variant folders.
            source.setFrom("src")
        }
        // Syntax-only analysis (ADR-0005): Detekt 1.23.8 embeds Kotlin 2.0.21, which crashes on the JDK 25 daemon
        // version string when --jdk-home is passed. jdkHome only serves type resolution, which is unsupported here.
        tasks.withType<Detekt>().configureEach {
            jdkHome.convention(null as Directory?)
        }
        dependencies {
            add("detektPlugins", libs.findLibrary("detekt-compose-rules").get())
        }
        qualityCheck.configure { dependsOn("detekt") }
    }

    private fun Project.configureAndroidGates(qualityCheck: TaskProvider<*>) {
        extensions.configure<CommonExtension> { lint.applySharedPolicy(sharedLintConfig()) }
        configureCoverageVariant("debug")
        qualityCheck.configure { dependsOn("lintDebug", "lintRelease", "testDebugUnitTest") }
    }

    private fun Project.sharedLintConfig(): File = rootProject.file("config/lint/lint.xml")

    private fun Lint.applySharedPolicy(config: File) {
        lintConfig = config
        abortOnError = true
        warningsAsErrors = true
        // AGP 9 generates HTML and SARIF reports by default (htmlReport/sarifReport DSL flags are deprecated).
    }

    /** Release unit tests would only duplicate debug ones, so the merged report uses one variant per module. */
    private fun Project.configureCoverageVariant(variant: String) {
        extensions.configure<KoverProjectExtension> {
            currentProject {
                createVariant(COVERAGE_VARIANT) { add(variant) }
            }
        }
    }

    private companion object {
        const val QUALITY_CHECK = "qualityCheck"
        const val COVERAGE_VARIANT = "coverage"
    }
}
