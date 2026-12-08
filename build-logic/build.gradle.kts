plugins {
    `kotlin-dsl`
}

group = "com.mobile.skwirl.buildlogic"

dependencies {
    // compileOnly: the root build script puts these plugins on the build classpath (`apply false`), so the
    // convention plugins only compile against their APIs and never bring a second copy or version.
    implementation(libs.roborazzi.gradle)
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.detekt.gradlePlugin)
    compileOnly(libs.kover.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("screenshot") {
            id = "skwirl.screenshot"
            implementationClass = "com.mobile.skwirl.buildlogic.ScreenshotConventionPlugin"
        }
        register("androidApplication") {
            id =
                libs.plugins.skwirl.android.application
                    .get()
                    .pluginId
            implementationClass = "com.mobile.skwirl.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id =
                libs.plugins.skwirl.android.library
                    .get()
                    .pluginId
            implementationClass = "com.mobile.skwirl.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id =
                libs.plugins.skwirl.android.compose
                    .get()
                    .pluginId
            implementationClass = "com.mobile.skwirl.buildlogic.AndroidComposeConventionPlugin"
        }
        register("hilt") {
            id =
                libs.plugins.skwirl.hilt
                    .get()
                    .pluginId
            implementationClass = "com.mobile.skwirl.buildlogic.HiltConventionPlugin"
        }
        register("jvmLibrary") {
            id =
                libs.plugins.skwirl.jvm.library
                    .get()
                    .pluginId
            implementationClass = "com.mobile.skwirl.buildlogic.JvmLibraryConventionPlugin"
        }
        register("quality") {
            id =
                libs.plugins.skwirl.quality
                    .get()
                    .pluginId
            implementationClass = "com.mobile.skwirl.buildlogic.QualityConventionPlugin"
        }
    }
}
