package com.mobile.skwirl

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.mobile.skwirl.benchmark.BenchmarkHooks
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.feature.weather.BenchmarkSelectors
import com.mobile.skwirl.navigation.SkwirlApp
import com.mobile.skwirl.navigation.enabledDestinations
import com.mobile.skwirl.splash.LaunchIntro
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var splashHandedOff by mutableStateOf(false)

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.BENCHMARK_SELECTORS && BenchmarkHooks.startFixtureSetup(this)) return

        BenchmarkSelectors.enabled = BuildConfig.BENCHMARK_SELECTORS
        installSplashExit(onHandOff = { splashHandedOff = true })
        enableEdgeToEdge()
        setContent {
            SkwirlTheme {
                SkwirlApp(
                    destinations = enabledDestinations(BuildConfig.JOURNEY_ENABLED),
                    modifier =
                        if (BuildConfig.BENCHMARK_SELECTORS) {
                            Modifier.semantics { testTagsAsResourceId = true }
                        } else {
                            Modifier
                        },
                )
                // V-005: drawn over the app (the root stacks its children) once the platform splash hands over.
                LaunchIntro(play = splashHandedOff && !BuildConfig.BENCHMARK_SELECTORS)
            }
        }
    }
}
