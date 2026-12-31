package com.iamskorpz.watchioiptv

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.core.okio.OkioStorage
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import java.nio.file.AccessDeniedException
import com.iamskorpz.watchioiptv.core.datastore.WatchioSettingsRepository
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import com.iamskorpz.watchioiptv.ui.theme.WatchioThemeDefinition
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

// Windows scanners can briefly deny replacement of an open preferences file.
// Retry only the atomic move, never the transaction, fetch or assertions.
internal fun themeTestStore(scope: CoroutineScope, file: File): androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> {
    val fs = object : ForwardingFileSystem(FileSystem.SYSTEM) {
        override fun atomicMove(source: Path, target: Path) {
            var backoff = 1L
            while (true) {
                try {
                    return super.atomicMove(source, target)
                } catch (denied: AccessDeniedException) {
                    if (File.separatorChar != '\\' || backoff > 128L) throw denied
                    java.util.concurrent.TimeUnit.MILLISECONDS.sleep(backoff)
                    backoff *= 2
                }
            }
        }
    }
    return PreferenceDataStoreFactory.create(
        storage = OkioStorage(fs, PreferencesSerializer) { file.absoluteFile.toOkioPath() },
        scope = scope,
    )
}

class ThemeStartupPersistenceTest {
    @get:Rule val folder = TemporaryFolder()

    private suspend fun session(block: suspend WatchioSettingsRepository.() -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = themeTestStore(scope, File(folder.root, "theme.preferences_pb"))
        try {
            WatchioSettingsRepository(store).block()
        } finally {
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    @Test fun generalSettingsSurviveReopenWithoutChangingProviderOrAutoplay() = runBlocking {
        val provider = ProviderId("synthetic")
        session {
            assertEquals("HH:mm", playerSettings.first().general.clockPattern)
            assertEquals(false, playerSettings.first().general.channelNumbers)
            setSelectedProviderId(provider)
            setAutoPlayNextEpisode(false)
            updateGeneral { it.copy(twelveHour = true, channelGuide = true, channelNumbers = true, nextDelay = 30, historyLimit = 10) }
            updateGeneral { it.copy(playlistAgent = "Watchio-Test", language = "en", subtitles = "on", autoClean = true) }
            val invalid = runCatching { updateGeneral { it.copy(playlistAgent = "bad\r\nOther: injected") } }
            assertEquals(true, invalid.exceptionOrNull() is IllegalArgumentException)
        }
        session {
            val settings = playerSettings.first()
            assertEquals(provider, selectedProviderId.first())
            assertEquals(false, settings.autoPlayNextEpisode)
            assertEquals("h:mm a", settings.general.clockPattern)
            assertEquals(com.iamskorpz.watchioiptv.domain.repository.GeneralSettings(
                twelveHour = true, channelGuide = true, channelNumbers = true, nextDelay = 30, historyLimit = 10,
                playlistAgent = "Watchio-Test", language = "en", subtitles = "on", autoClean = true,
            ), settings.general)
        }
    }

    @Test fun firstAppearanceAfterReopenPreservesPresetInputAndProvider() = runBlocking {
        val provider = ProviderId("synthetic")
        session {
            assertEquals(WatchioThemeDefinition.WatchioDefault.id, activeAppearance.first().id)
            setSelectedProviderId(provider)
        }
        for (mode in listOf(InputMode.Touch, InputMode.TvRemote)) {
            for (preset in WatchioBuiltInThemes.All + WatchioBuiltInThemes.Light.duplicate("Saved")) {
                session {
                    setInputMode(mode)
                    applyTheme(preset)
                }
                session {
                    assertEquals(preset.normalized(), activeAppearance.first())
                    assertEquals(mode, inputMode.first())
                    assertEquals(provider, selectedProviderId.first())
                }
            }
        }
    }
}
