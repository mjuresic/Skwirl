package com.mobile.skwirl.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `skwirl.android.library`: Android library modules (data, design system, features). Modules set only `namespace`. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            extensions.configure<LibraryExtension> {
                configureAndroid(this)
                // Libraries have no targetSdk of their own; these keep lint and unit/instrumented tests on the app's level.
                lint.targetSdk = SkwirlBuild.TARGET_SDK
                testOptions.targetSdk = SkwirlBuild.TARGET_SDK
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            pluginManager.apply(QualityConventionPlugin::class.java)
        }
    }
}
