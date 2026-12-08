package com.mobile.skwirl.buildlogic

import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * `skwirl.screenshot`: Roborazzi JVM screenshot tests of an Android module (ADR-0004). Goldens live in
 * `src/test/screenshots`. The module `qualityCheck` verifies them, never records, so the root gate picks them up.
 */
class ScreenshotConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("io.github.takahirom.roborazzi")
            // Applying twice is a no-op; it guarantees `qualityCheck` exists whatever the module's plugin order is.
            pluginManager.apply(QualityConventionPlugin::class.java)
            // A task name, not a provider: Roborazzi registers the variant task later.
            tasks.named("qualityCheck") { dependsOn("verifyRoborazziDebug") }
            extensions.configure<RoborazziExtension> {
                outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
            }
            dependencies.add("testImplementation", libs.findLibrary("roborazzi-core").get())
            dependencies.add("testImplementation", libs.findLibrary("roborazzi-compose").get())
        }
    }
}
