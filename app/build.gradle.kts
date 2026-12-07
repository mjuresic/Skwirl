plugins {
    alias(libs.plugins.skwirl.android.application)
    alias(libs.plugins.skwirl.android.compose)
    alias(libs.plugins.skwirl.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.mobile.skwirl"

    defaultConfig {
        applicationId = "com.mobile.skwirl"
        versionCode = 1
        versionName = "1.0"

        // Runs instrumented tests in HiltTestApplication.
        testInstrumentationRunner = "com.mobile.skwirl.SkwirlTestRunner"

        // Journey is a P1 placeholder, hidden until then (ADR-0010). `-Pskwirl.journey=true` shows it.
        val journeyEnabled = providers.gradleProperty("skwirl.journey").map(String::toBoolean).getOrElse(false)
        buildConfigField("boolean", "JOURNEY_ENABLED", journeyEnabled.toString())
    }

    buildFeatures {
        buildConfig = true
    }

    // Compose UI tests of the navigation shell run on the JVM under Robolectric.
    testOptions.unitTests.isIncludeAndroidResources = true

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    lint {
        // Also analyses the library modules in the app's context (e.g. unused resources across modules).
        checkDependencies = true
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:weather"))

    // Constraints only: keeps the shipped coroutines runtime on the same version that kotlinx-coroutines-test runs on.
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.core)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.leakcanary.android)
}
