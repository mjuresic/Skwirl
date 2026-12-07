// Theme, tokens and reusable Compose components (ADR-0002).
plugins {
    alias(libs.plugins.skwirl.android.library)
    alias(libs.plugins.skwirl.android.compose)
}

android {
    namespace = "com.mobile.skwirl.core.designsystem"
}

dependencies {
    // api: the design system is a Material 3 theme, so consumers use MaterialTheme and its components directly.
    api(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
}
