// Network, cache, repositories and provider adapters implementing the :core:domain contracts (ADR-0002).
plugins {
    alias(libs.plugins.skwirl.android.library)
    alias(libs.plugins.skwirl.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.mobile.skwirl.core.data"
}

dependencies {
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.kotlinx.coroutines.core)
    // `api`: domain types and OkHttpClient appear in this module's public signatures (ADR-0009).
    api(project(":core:domain"))
    api(libs.okhttp)

    implementation(libs.retrofit)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}
