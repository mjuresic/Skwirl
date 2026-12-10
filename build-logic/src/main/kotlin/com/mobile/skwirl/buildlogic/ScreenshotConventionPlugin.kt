package com.mobile.skwirl.buildlogic

import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * `skwirl.screenshot`: Roborazzi JVM screenshot tests of an Android module (ADR-0004). Goldens live in
 * `src/test/screenshots` and are rendered on Linux x64 by CI: macOS arm64 antialiases curved edges differently, so a
 * golden from one never matches the other. What the module `qualityCheck` does with them:
 * - **CI** (`GITHUB_ACTIONS`), or locally with `-Pskwirl.verifyScreenshots=true`: verifies them.
 * - **CI on a `screenshots/…` branch:** records them into `build/outputs/roborazzi/recorded`, which CI uploads in its
 *   `quality-reports` artifact. Commit those files to `src/test/screenshots` to update the goldens.
 * - **Locally otherwise:** neither. Use `compareRoborazziDebug` to see a change; the diff on a Mac is noise at edges.
 */
class ScreenshotConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("io.github.takahirom.roborazzi")
            // Applying twice is a no-op; it guarantees `qualityCheck` exists whatever the module's plugin order is.
            pluginManager.apply(QualityConventionPlugin::class.java)
            val onCi = providers.environmentVariable("GITHUB_ACTIONS").orNull == "true"
            val branch = providers.environmentVariable("GITHUB_REF_NAME").orNull.orEmpty()
            val record = onCi && branch.startsWith(RECORD_BRANCH_PREFIX)
            val verify = onCi || providers.gradleProperty(VERIFY_PROPERTY).orNull == "true"
            extensions.configure<RoborazziExtension> {
                if (record) {
                    outputDir.set(layout.buildDirectory.dir("outputs/roborazzi/recorded"))
                } else {
                    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
                }
            }
            // Task names, not providers: Roborazzi registers the variant tasks later.
            when {
                record -> tasks.named("qualityCheck") { dependsOn("recordRoborazziDebug") }
                verify -> tasks.named("qualityCheck") { dependsOn("verifyRoborazziDebug") }
            }
            dependencies.add("testImplementation", libs.findLibrary("roborazzi-core").get())
            dependencies.add("testImplementation", libs.findLibrary("roborazzi-compose").get())
        }
    }

    private companion object {
        const val RECORD_BRANCH_PREFIX = "screenshots/"
        const val VERIFY_PROPERTY = "skwirl.verifyScreenshots"
    }
}
