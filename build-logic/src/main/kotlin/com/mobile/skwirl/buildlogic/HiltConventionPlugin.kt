package com.mobile.skwirl.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * `skwirl.hilt`: Hilt with its compiler running through KSP. Apply it after `skwirl.android.application` or
 * `skwirl.android.library`; the Hilt Gradle plugin only works on Android modules. Hilt test dependencies are declared by
 * the module that has the tests.
 *
 * Also raises `kotlin-metadata-jvm` on the KSP processor classpaths to the project's Kotlin version: Dagger 2.61 depends
 * on 2.3.21, which rejects Kotlin 2.5 metadata (https://github.com/google/dagger/issues/5415). It is a constraint, so a
 * Dagger release with a newer version wins; remove it then.
 */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")
            deleteEmptyKspClassOutput()
            dependencies {
                add("implementation", libs.findLibrary("hilt-android").get())
                add("ksp", libs.findLibrary("hilt-compiler").get())
                constraints {
                    KSP_CONFIGURATIONS.forEach { add(it, libs.findLibrary("kotlin-metadata-jvm").get()) }
                }
            }
        }
    }

    private companion object {
        /** Hilt's own `hiltAnnotationProcessor*` classpaths extend these. */
        val KSP_CONFIGURATIONS = listOf("ksp", "kspTest", "kspAndroidTest")
    }
}
