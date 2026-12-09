import org.gradle.api.JavaVersion

plugins {
    id("com.android.test")
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.skwirl.quality)
}

android {
    namespace = "com.mobile.skwirl.benchmark.tests"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 33
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    enableKotlin = true
    targetProjectPath = ":app"
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.test.runner)
    implementation(libs.junit)
}

// Compile the device tests in the root gate. Running them is a separate, device-dependent step.
tasks.named("qualityCheck") {
    dependsOn("assemble")
}

tasks.register("connectedBenchmarkAndroidTest") {
    group = "verification"
    description = "Runs Macrobenchmarks against the optimized benchmarkRelease app."
    dependsOn("connectedBenchmarkReleaseAndroidTest")
}
