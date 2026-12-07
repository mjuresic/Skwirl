// Weather search and dashboard UI and state holders. Depends on domain contracts and the design system, never on
// :core:data (ADR-0002); :app wires the implementations.
plugins {
    alias(libs.plugins.skwirl.android.library)
    alias(libs.plugins.skwirl.android.compose)
}

android {
    namespace = "com.mobile.skwirl.feature.weather"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:domain"))

    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
}
