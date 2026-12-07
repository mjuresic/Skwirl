package com.mobile.skwirl.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/** `skwirl.jvm.library`: pure Kotlin/JVM modules. No Android plugin, so Android APIs cannot compile there. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            configureKotlinToolchain()
            pluginManager.apply(QualityConventionPlugin::class.java)
        }
    }
}
