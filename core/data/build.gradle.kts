// Network, cache, repositories and provider adapters implementing the :core:domain contracts (ADR-0002).
plugins {
    alias(libs.plugins.skwirl.android.library)
    alias(libs.plugins.skwirl.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.androidx.room)
}

android {
    namespace = "com.mobile.skwirl.core.data"

    // Room in-memory unit tests run on the JVM under Robolectric and need Android resources and manifest.
    sourceSets["test"].assets.srcDir("schemas")
    testOptions.unitTests.isIncludeAndroidResources = true
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.kotlinx.coroutines.core)
    // `api`: domain types and OkHttpClient appear in this module's public signatures (ADR-0009).
    api(project(":core:domain"))
    api(libs.okhttp)

    implementation(libs.retrofit)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(project(":core:testing"))
    testImplementation(libs.androidx.test.core)
    testImplementation("androidx.room:room-testing:${libs.versions.room.get()}")
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
}
