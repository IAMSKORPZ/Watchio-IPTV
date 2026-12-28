package com.iamskorpz.watchioiptv

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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

class ThemeStartupPersistenceTest {
    @get:Rule val folder = TemporaryFolder()

    private suspend fun session(block: suspend WatchioSettingsRepository.() -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "theme.preferences_pb") }
        try {
            WatchioSettingsRepository(store).block()
        } finally {
            scope.coroutineContext[Job]!!.cancelAndJoin()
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
