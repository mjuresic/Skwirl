import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import com.google.firebase.perf.plugin.FirebasePerfExtension
import com.google.gms.googleservices.GoogleServicesTask

plugins {
    alias(libs.plugins.skwirl.android.application)
    alias(libs.plugins.skwirl.android.compose)
    alias(libs.plugins.skwirl.hilt)
    alias(libs.plugins.kotlin.serialization)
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
val firebaseConfigured = providers.fileContents(googleServicesConfigFile).asBytes.isPresent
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
    apply(
        plugin =
            libs.plugins.firebase.perf
                .get()
                .pluginId,
    )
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

android {
    namespace = "com.mobile.skwirl"

    defaultConfig {
        applicationId = "com.mobile.skwirl"
        versionCode = 1
        versionName = "1.0"

        // Runs instrumented tests in HiltTestApplication.
        testInstrumentationRunner = "com.mobile.skwirl.SkwirlTestRunner"

        // Journey is a P1 placeholder, hidden until then (ADR-0010). `-Pskwirl.journey=true` shows it.
        val journeyEnabled = providers.gradleProperty("skwirl.journey").map(String::toBoolean).getOrElse(false)
        buildConfigField("boolean", "JOURNEY_ENABLED", journeyEnabled.toString())
        // True only when Firebase plugins and SDKs are wired into this build (ADR-0006).
        buildConfigField("boolean", "FIREBASE_CONFIGURED", firebaseConfigured.toString())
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
        // Privacy hard gate (SPEC §9.1, ADR-0006): automatic HTTP bytecode instrumentation cannot exclude
        // coordinate-bearing URL paths (Mapbox Directions) or query endpoints (Open-Meteo), so disable it across
        // all build types and rely on sanitized custom traces instead. Upload R8 mappings only for configured
        // release builds when explicitly opted in via `-Pskwirl.crashlyticsUpload=true`.
        buildTypes.configureEach {
            extensions.configure<FirebasePerfExtension> {
                setInstrumentationEnabled(false)
            }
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

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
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
