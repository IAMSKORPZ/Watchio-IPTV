package com.iamskorpz.watchioiptv

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.data.m3u.M3uUrlInput
import com.iamskorpz.watchioiptv.domain.model.InputMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SonyPlaybackAcceptanceHarnessTest {
    private val application = ApplicationProvider.getApplicationContext<WatchioNativeApplication>()
    private val container get() = application.container

    @Test
    fun seedControlledPlaybackProvider() = runBlocking {
        container.database.clearAllTables()
        container.secretStore.replacePortableSecrets(emptyMap())
        val providerId = container.m3uRepository.addUrlProvider(
            M3uUrlInput("Sony Playback Acceptance", "http://127.0.0.1:18090/acceptance.m3u"),
        )
        container.settingsRepository.setInputMode(InputMode.TvRemote)

        assertEquals(5, container.m3uRepository.counts(providerId).liveCount)
        assertTrue(container.database.providerDao().findById(providerId) != null)
    }
}
