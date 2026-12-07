package com.mobile.skwirl.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `skwirl.android.application`: the `:app` composition root. App identity and release config stay in `:app`. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            extensions.configure<ApplicationExtension> {
                configureAndroid(this)
                defaultConfig.targetSdk = SkwirlBuild.TARGET_SDK
            }
            pluginManager.apply(QualityConventionPlugin::class.java)
        }
    }
}
