package com.mobile.skwirl.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/** Platform levels shared by every module. Changing one here changes it everywhere (AGENTS.md: never lower minSdk). */
internal object SkwirlBuild {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 1
    const val TARGET_SDK = 37
    const val MIN_SDK = 33
    const val JVM_TOOLCHAIN = 17
}

/** The root `gradle/libs.versions.toml` catalog, shared with build-logic through its settings. */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")
