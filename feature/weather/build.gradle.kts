// Weather search and dashboard UI and state holders. Depends on domain contracts and the design system, never on
// :core:data (ADR-0002); :app wires the implementations.
plugins {
    alias(libs.plugins.skwirl.android.library)
    alias(libs.plugins.skwirl.android.compose)
    alias(libs.plugins.skwirl.hilt)
    id("skwirl.screenshot")
}

android {
    namespace = "com.mobile.skwirl.feature.weather"

    // Compose UI tests of the dashboard run on the JVM under Robolectric and need the merged resources and manifest.
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:domain"))

    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    // For the screen that renders the state (W-009): hiltViewModel() and collectAsStateWithLifecycle().
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    // Accessibility checks need a real accessibility node tree, so they run on a device (API 34+).
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    // The empty host activity for createComposeRule().
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Opt-in PNG capture of the dashboard for visual review (DashboardCaptureTest): -Pskwirl.captureDir=<absolute dir>.
val dashboardCaptureDir = providers.gradleProperty("skwirl.captureDir")

tasks.withType<Test>().configureEach {
    dashboardCaptureDir.orNull?.let { systemProperty("skwirl.captureDir", it) }
}
