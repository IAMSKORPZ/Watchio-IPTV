package com.iamskorpz.watchioiptv

import android.widget.FrameLayout
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.core.player.Media3WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.PlaybackSourceType
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

@UnstableApi
@RunWith(AndroidJUnit4::class)
class PlayerRecoveryInstrumentedTest {
    @Test
    fun replacementIgnoresObsoleteResponseAndAuthenticationFailsOnce() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<WatchioNativeApplication>()
        MockWebServer().use { server ->
            server.start()
            val oldUrl = server.url("/old.ts").toString()
            val currentUrl = server.url("/current.ts").toString()
            server.enqueue(MockResponse().setHeadersDelay(4, TimeUnit.SECONDS).setResponseCode(503))
            server.enqueue(MockResponse().setResponseCode(401))
            val manager = withContext(Dispatchers.Main) {
                Media3WatchioPlayerManager(application, application.container.settingsRepository)
            }
            try {
                withContext(Dispatchers.Main) {
                    manager.load(PlaybackMedia(oldUrl))
                }
                assertEquals("/old.ts", server.takeRequest(5, TimeUnit.SECONDS)?.path)
                withContext(Dispatchers.Main) {
                    manager.load(PlaybackMedia(currentUrl))
                }
                val failed = withTimeout(8_000) { manager.state.first { it is WatchioPlayerState.Failed } }
                assertEquals(currentUrl, failed.metadata.currentMedia?.url)
                assertEquals("/current.ts", server.takeRequest(1, TimeUnit.SECONDS)?.path)
                assertNull(server.takeRequest(2, TimeUnit.SECONDS))
            } finally {
                withContext(Dispatchers.Main) { manager.release() }
            }
        }
    }

    @Test
    fun releaseRemovesSurfaceAndClearsReplayTarget() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<WatchioNativeApplication>()
        withContext(Dispatchers.Main) {
            val manager = Media3WatchioPlayerManager(application, application.container.settingsRepository)
            val parent = FrameLayout(application)
            try {
                manager.attachPreviewSurface(parent)
                assertEquals(1, parent.childCount)
            } finally {
                manager.release()
            }
            manager.retry()
            assertEquals(0, parent.childCount)
            assertNull(manager.snapshot().currentMedia)
            assertTrue(manager.state.value is WatchioPlayerState.Released)
        }
    }

    @Test
    fun successfulAudioPlaybackDoesNotReportVideoFrame() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<WatchioNativeApplication>()
        val fixture = File.createTempFile("watchio-playback-", ".wav", application.cacheDir)
        val audioBytes = 8_000 * 2 * 6
        val wav = ByteBuffer.allocate(44 + audioBytes).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(36 + audioBytes).put("WAVEfmt ".toByteArray())
        wav.putInt(16).putShort(1).putShort(1).putInt(8_000).putInt(16_000).putShort(2).putShort(16)
        wav.put("data".toByteArray()).putInt(audioBytes)
        fixture.writeBytes(wav.array())
        val manager = withContext(Dispatchers.Main) {
            Media3WatchioPlayerManager(application, application.container.settingsRepository)
        }
        try {
            withContext(Dispatchers.Main) {
                manager.load(
                    PlaybackMedia(
                        url = fixture.toURI().toString(),
                        isLive = false,
                        sourceType = PlaybackSourceType.LocalFile,
                    ),
                )
            }
            val playing = withTimeout(8_000) { manager.state.first { it is WatchioPlayerState.Playing } }
            assertTrue(playing.metadata.hasAudio)
            assertTrue(!playing.metadata.firstFrameRendered)
        } finally {
            withContext(Dispatchers.Main) { manager.release() }
            fixture.delete()
        }
        Unit
    }

    @Test
    fun unavailableMediaSourcePublishesFailureInsteadOfThrowing() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<WatchioNativeApplication>()
        withContext(Dispatchers.Main) {
            val manager = Media3WatchioPlayerManager(application, application.container.settingsRepository)
            try {
                manager.load(PlaybackMedia("watchio-offline://fixture", sourceType = PlaybackSourceType.OfflineCache))
                assertTrue(manager.state.value is WatchioPlayerState.Failed)
            } finally {
                manager.release()
            }
        }
    }
}
