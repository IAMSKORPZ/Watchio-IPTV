package com.iamskorpz.watchioiptv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import com.iamskorpz.watchioiptv.domain.repository.PlayerSettings
import com.iamskorpz.watchioiptv.feature.live.FullscreenPlayerScreen
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import kotlinx.coroutines.launch

class SonyPlaybackAcceptanceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as WatchioNativeApplication).container
        setContent {
            WatchioTheme {
                val playerState by container.playerManager.state.collectAsState()
                val playerSettings by container.settingsRepository.playerSettings.collectAsState(PlayerSettings())
                val scope = rememberCoroutineScope()
                var active by remember { mutableStateOf<String?>(null) }
                if (active != null) {
                    FullscreenPlayerScreen(
                        playerState = playerState,
                        playerSettings = playerSettings,
                        playerManager = container.playerManager,
                        onPlayPause = {
                            if (playerState is WatchioPlayerState.Playing) container.playerManager.pause() else container.playerManager.play()
                        },
                        onRetry = container.playerManager::retry,
                        onClose = {
                            container.playerManager.stop()
                            active = null
                        },
                    )
                } else {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Sony Playback Acceptance")
                        CHANNELS.forEach { channel ->
                            Button(onClick = {
                                active = channel.first
                                scope.launch {
                                    container.playerManager.load(
                                        PlaybackMedia(url = channel.second, title = channel.first, isLive = true),
                                    )
                                    container.playerManager.play()
                                }
                            }) { Text(channel.first) }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        (application as WatchioNativeApplication).container.playerManager.stop()
        super.onDestroy()
    }

    companion object {
        private val CHANNELS = listOf(
            "Synthetic HTTP 500" to "http://127.0.0.1:18090/http-500.ts",
            "Synthetic Interrupted" to "http://127.0.0.1:18090/hls-interrupted/index.m3u8",
            "Synthetic Missing HLS" to "http://127.0.0.1:18090/hls-missing/index.m3u8",
            "Synthetic Valid TS" to "http://127.0.0.1:18090/watchio-h264-aac.ts",
            "Synthetic Valid HLS" to "http://127.0.0.1:18090/hls-live-style/index.m3u8",
        )
    }
}
