// Network, cache, repositories and provider adapters implementing the :core:domain contracts (ADR-0002).
plugins {
    alias(libs.plugins.skwirl.android.library)
    alias(libs.plugins.skwirl.hilt)
}

android {
    namespace = "com.mobile.skwirl.core.data"
}

dependencies {
    implementation(project(":core:domain"))

    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.kotlinx.coroutines.core)
}
