import io.gitlab.arturbosch.detekt.Detekt

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
}

android {
    namespace = "com.mobile.skwirl"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 1
            }
    }

    defaultConfig {
        applicationId = "com.mobile.skwirl"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        lintConfig = rootProject.file("config/lint/lint.xml")
        abortOnError = true
        checkDependencies = true
        warningsAsErrors = true
        // AGP 9 generates HTML and SARIF reports by default (htmlReport/sarifReport DSL flags are deprecated).
    }
}

kotlin {
    // Explicit toolchain (ADR-0001): compile Java and Kotlin with JDK 17; Kotlin jvmTarget follows targetCompatibility.
    jvmToolchain(17)
}

detekt {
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
    detektPlugins(libs.detekt.compose.rules)
    // Constraints only: keeps the shipped coroutines runtime on the same version that kotlinx-coroutines-test runs on.
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
