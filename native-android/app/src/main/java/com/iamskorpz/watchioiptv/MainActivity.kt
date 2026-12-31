package com.iamskorpz.watchioiptv

import android.content.pm.ActivityInfo
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import com.iamskorpz.watchioiptv.ui.components.LocalHeaderBranding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iamskorpz.watchioiptv.domain.repository.GeneralSettings
import com.iamskorpz.watchioiptv.domain.repository.PlayerSettings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.iamskorpz.watchioiptv.ui.WatchioNativeApp

internal val LocalGeneral = androidx.compose.runtime.compositionLocalOf { GeneralSettings() }

class MainActivity : ComponentActivity() {
    private var sportsRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        applyImmersiveLandscape()
        sportsRequest = intent.getStringExtra("open_sports_fixture")
        val app = application as WatchioNativeApplication
        setContent {
            val settings = app.container.settingsRepository.playerSettings.collectAsStateWithLifecycle(PlayerSettings())
            CompositionLocalProvider(LocalHeaderBranding provides app.branding, LocalGeneral provides settings.value.general) {
                WatchioNativeApp(container = app.container, openSportsRequest = sportsRequest, onSportsRequestConsumed = { sportsRequest = null })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!isChangingConfigurations) (application as WatchioNativeApplication).refreshBranding()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sportsRequest = intent.getStringExtra("open_sports_fixture")
    }

    override fun onResume() {
        super.onResume()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        applyImmersiveLandscape()
    }

    private fun applyImmersiveLandscape() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
