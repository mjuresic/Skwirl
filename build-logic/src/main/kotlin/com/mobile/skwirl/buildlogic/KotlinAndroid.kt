package com.mobile.skwirl.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

/** SDK levels and the JDK 17 toolchain (ADR-0001) for every Android module, application or library. */
internal fun Project.configureAndroid(extension: CommonExtension) {
    extension.apply {
        compileSdk {
            version =
                release(SkwirlBuild.COMPILE_SDK) {
                    minorApiLevel = SkwirlBuild.COMPILE_SDK_MINOR
                }
        }
        defaultConfig.minSdk = SkwirlBuild.MIN_SDK
        compileOptions.apply {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
    }
    configureKotlinToolchain()
}

/** Compiles Java and Kotlin with JDK 17 regardless of the daemon JDK; Kotlin's jvmTarget follows. */
internal fun Project.configureKotlinToolchain() {
    extensions.configure<KotlinProjectExtension> {
        jvmToolchain(SkwirlBuild.JVM_TOOLCHAIN)
    }
}
