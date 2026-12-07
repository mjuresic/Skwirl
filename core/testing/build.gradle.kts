// Shared test fakes, fixtures and a test clock for the domain contracts; consumed only via testImplementation.
// Pure JVM because those fakes implement pure-Kotlin domain interfaces; Android test helpers would need their own module.
plugins {
    alias(libs.plugins.skwirl.jvm.library)
}

dependencies {
    api(project(":core:domain"))

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
