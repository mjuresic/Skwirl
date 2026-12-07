// Pure Kotlin/JVM: domain models, contracts and algorithms. Must never depend on Android, Compose, Retrofit, Room,
// Mapbox or AI SDKs (SPEC §4, ADR-0002); the JVM plugin makes that a compile error rather than a review item.
plugins {
    alias(libs.plugins.skwirl.jvm.library)
}

dependencies {
    api(platform(libs.kotlinx.coroutines.bom))
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
