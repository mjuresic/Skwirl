import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import com.google.gms.googleservices.GoogleServicesTask
import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.skwirl.android.application)
    alias(libs.plugins.skwirl.android.compose)
    alias(libs.plugins.skwirl.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.androidx.baselineprofile)
}

// Conditional Firebase wiring (SPEC §9.1, ADR-0006): active only when app/google-services.json exists or when an
// external config file is supplied via `-Pskwirl.googleServicesFile=<path>` (e.g. CI secret outside the checkout).
// ProviderFactory.fileContents registers file presence/absence as a configuration-cache input.
val externalGoogleServicesPath = providers.gradleProperty("skwirl.googleServicesFile").orNull
val googleServicesConfigFile =
    if (externalGoogleServicesPath != null) {
        layout.projectDirectory.file(externalGoogleServicesPath)
    } else {
        layout.projectDirectory.file("google-services.json")
    }
val firebaseDisabled = providers.gradleProperty("skwirl.disableFirebase").map(String::toBoolean).getOrElse(false)
val firebaseConfigured = !firebaseDisabled && providers.fileContents(googleServicesConfigFile).asBytes.isPresent
// Explicit opt-in for Crashlytics R8 mapping upload so local or synthetic-config release builds never upload to Google.
val crashlyticsUploadEnabled =
    providers
        .gradleProperty("skwirl.crashlyticsUpload")
        .map(String::toBoolean)
        .getOrElse(false)

if (firebaseConfigured) {
    apply(
        plugin =
            libs.plugins.google.services
                .get()
                .pluginId,
    )
    apply(
        plugin =
            libs.plugins.firebase.crashlytics
                .get()
                .pluginId,
    )
    // Keep Firebase Performance SDK traces manual. Applying its Gradle plugin would allow automatic HTTP
    // instrumentation of requests whose URLs carry coordinates or search queries (SPEC §9.1, ADR-0006).
    if (externalGoogleServicesPath != null) {
        val externalConfig = googleServicesConfigFile.asFile
        // Runs after AGP's variant finalization (where GoogleServicesPlugin configures GoogleServicesTask) so an
        // external CI/local file overrides the default searched locations without copying it into the checkout.
        afterEvaluate {
            tasks.withType<GoogleServicesTask>().configureEach {
                googleServicesJsonFiles.set(listOf(externalConfig))
            }
        }
    }
}

// Only public client tokens belong in BuildConfig. An absent value enables the offline demo provider.
val mapboxAccessToken =
    providers
        .fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText
        .map { contents ->
            val localProperties = Properties().apply { load(StringReader(contents)) }
            localProperties.getProperty("MAPBOX_PUBLIC_TOKEN").orEmpty().trim()
        }.getOrElse("")
require(mapboxAccessToken.isEmpty() || mapboxAccessToken.matches(Regex("""pk\.[A-Za-z0-9._-]+"""))) {
    "MAPBOX_PUBLIC_TOKEN must be a public Mapbox token."
}

android {
    namespace = "com.mobile.skwirl"

    defaultConfig {
        applicationId = "com.mobile.skwirl"
        versionCode = 1
        versionName = "1.0"

        // Runs instrumented tests in HiltTestApplication.
        testInstrumentationRunner = "com.mobile.skwirl.SkwirlTestRunner"

        // Journey ships on by default (owner, 2026-12-10). `-Pskwirl.journey=false` builds the Weather-only app (ADR-0010).
        val journeyEnabled = providers.gradleProperty("skwirl.journey").map(String::toBoolean).getOrElse(true)
        buildConfigField("boolean", "JOURNEY_ENABLED", journeyEnabled.toString())
        buildConfigField("String", "MAPBOX_ACCESS_TOKEN", "\"$mapboxAccessToken\"")
        // True only when Firebase plugins and SDKs are wired into this build (ADR-0006).
        buildConfigField("boolean", "FIREBASE_CONFIGURED", firebaseConfigured.toString())
        buildConfigField("boolean", "BENCHMARK_SELECTORS", "false")
    }

    buildFeatures {
        buildConfig = true
    }

    // Compose UI tests of the navigation shell run on the JVM under Robolectric.
    testOptions.unitTests.isIncludeAndroidResources = true

    buildTypes {
        release {
            // R8 (full mode) and optimized resource shrinking over every package: `packageScope` defaults to "**".
            // No signing config, so the APK stays unsigned and Git needs no signing secrets.
            optimization {
                enable = true
            }
        }
        // AndroidX configures these release extensions for measurement and unminified profile capture.
        create("benchmarkRelease") {
            initWith(getByName("release"))
            optimization.enable = true
            buildConfigField("boolean", "BENCHMARK_SELECTORS", "true")
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
        create("nonMinifiedRelease") {
            buildConfigField("boolean", "BENCHMARK_SELECTORS", "true")
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
        // The release build, installable next to debug on any machine: signed with the local debug key.
        val review =
            create("review") {
                initWith(getByName("release"))
                signingConfig = signingConfigs.getByName("debug")
                applicationIdSuffix = ".review"
                matchingFallbacks += "release"
            }
        // Never shipped. `review` plus the self-instrumentation in src/minifiedSmoke, which R8 processes together
        // with the app, so it checks minified code without a test APK or extra keep rules (README, "Build variants").
        create("minifiedSmoke") {
            initWith(review)
            applicationIdSuffix = ".smoke"
            matchingFallbacks += "release"
        }
    }

    if (firebaseConfigured) {
        // Upload R8 mappings only for configured release builds opted in via `-Pskwirl.crashlyticsUpload=true`.
        buildTypes.configureEach {
            val uploadMappings = name == "release" && crashlyticsUploadEnabled
            extensions.configure<CrashlyticsExtension> {
                mappingFileUploadEnabled = uploadMappings
            }
        }
    }

    // Select one Diagnostics Hilt module at compile time: zero reflection and zero Firebase classes when unconfigured.
    sourceSets.named("main") {
        kotlin.directories.add(
            if (firebaseConfigured) "src/diagnosticsFirebase/kotlin" else "src/diagnosticsNoOp/kotlin",
        )
    }

    // The smoke run replays the recorded Open-Meteo responses of the :core:data unit tests.
    sourceSets.named("minifiedSmoke") {
        assets.directories.add("../core/data/src/test/resources/openmeteo")
    }

    lint {
        // Also analyses the library modules in the app's context (e.g. unused resources across modules).
        checkDependencies = true
    }
}

// Only release has a producer variant. Review and smoke keep their original build variants.
androidComponents {
    // Benchmark-only seeding hooks, registered per variant: build-type source sets of the AndroidX profile build types
    // leaked into each other (both hook twins compiled into one variant), the variant API cannot.
    onVariants { variant ->
        val benchmarkVariant = variant.buildType in setOf("benchmarkRelease", "nonMinifiedRelease")
        variant.sources.kotlin?.addStaticSourceDirectory(if (benchmarkVariant) "src/benchmark/kotlin" else "src/benchmarkNoOp/kotlin")
        if (benchmarkVariant) variant.sources.assets?.addStaticSourceDirectory("../core/data/src/test/resources/openmeteo")
    }
    val unusedProfileBuildTypes = setOf("benchmarkReview", "nonMinifiedReview", "benchmarkMinifiedSmoke", "nonMinifiedMinifiedSmoke")
    beforeVariants { variant ->
        if (variant.buildType in unusedProfileBuildTypes) {
            variant.enable = false
        }
    }
}

baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
    mergeIntoMain = false
    dexLayoutOptimization = true
    variants {
        create("release") {
            from(project(":benchmark"))
        }
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:journey"))
    implementation(project(":feature:weather"))

    // Constraints only: keeps the shipped coroutines runtime on the same version that kotlinx-coroutines-test runs on.
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.serialization.core)
    if (firebaseConfigured) {
        // Main Firebase modules only (BoM 35.2.0); no discontinued -ktx modules and never firebase-analytics (SPEC §9.1).
        implementation(platform(libs.firebase.bom))
        implementation(libs.firebase.crashlytics)
        implementation(libs.firebase.perf)
    }
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
    androidTestImplementation(project(":core:testing"))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.runtime)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.leakcanary.android)
}
