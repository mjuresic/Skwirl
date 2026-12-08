// Theme, tokens and reusable Compose components (ADR-0002).
plugins {
    alias(libs.plugins.skwirl.android.library)
    alias(libs.plugins.skwirl.android.compose)
}

android {
    namespace = "com.mobile.skwirl.core.designsystem"

    // Compose UI tests run on the JVM under Robolectric and need the merged resources and manifest.
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    // api: the design system is a Material 3 theme, so consumers use MaterialTheme and its components directly.
    api(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    // Accessibility checks need a real accessibility node tree, so they run on a device (API 34+).
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    // The empty host activity for createComposeRule().
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Opt-in PNG capture of the preview samples for visual review (PreviewCaptureTest): -Pskwirl.captureDir=<absolute dir>.
val previewCaptureDir = providers.gradleProperty("skwirl.captureDir")

// ColorTokensTest compares the Kotlin colours with the design source of truth, so an edit there must re-run the tests.
tasks.withType<Test>().configureEach {
    inputs
        .file(rootProject.file("docs/design/TOKENS.md"))
        .withPropertyName("designTokens")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    previewCaptureDir.orNull?.let { systemProperty("skwirl.captureDir", it) }
}
