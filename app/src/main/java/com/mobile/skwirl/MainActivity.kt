package com.mobile.skwirl

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mobile.skwirl.core.designsystem.theme.SkwirlTheme
import com.mobile.skwirl.navigation.SkwirlApp
import com.mobile.skwirl.navigation.enabledDestinations
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SkwirlTheme {
                SkwirlApp(destinations = enabledDestinations(BuildConfig.JOURNEY_ENABLED))
            }
        }
    }
}
