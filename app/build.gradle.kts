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
            // R8 (full mode) and optimized resource shrinking over every package: `packageScope` defaults to "**".
            // No signing config, so the APK stays unsigned and Git needs no signing secrets.
            optimization {
                enable = true
            }
        }
        // The release build, installable next to debug on any machine: signed with the local debug key.
        val review =
            create("review") {
                initWith(getByName("release"))
                signingConfig = signingConfigs.getByName("debug")
                applicationIdSuffix = ".review"
                matchingFallbacks += "release"
            }
        // Never shipped. `review` plus the self-instrumentation in src/minifiedSmoke, which R8 processes together
        // with the app, so it checks minified code without a test APK or extra keep rules (README, "Build variants").
        create("minifiedSmoke") {
            initWith(review)
            applicationIdSuffix = ".smoke"
            matchingFallbacks += "release"
        }
    }

    // The smoke run replays the recorded Open-Meteo responses of the :core:data unit tests.
    sourceSets.named("minifiedSmoke") {
        assets.directories.add("../core/data/src/test/resources/openmeteo")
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
