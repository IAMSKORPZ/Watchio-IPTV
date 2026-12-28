package com.iamskorpz.watchioiptv

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.iamskorpz.watchioiptv.core.datastore.SeasonalThemes
import com.iamskorpz.watchioiptv.core.datastore.ThemeWindow
import com.iamskorpz.watchioiptv.core.datastore.WatchioSettingsRepository
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime

class SeasonalThemeTest {
    @get:Rule val folder = TemporaryFolder()
    private val bundled = File("../themes/themes.json").readText()
    private val nye = WatchioBuiltInThemes.NewYearsEve
    private val cutoff = ZonedDateTime.parse("2027-01-01T17:00:00+00:00[Europe/London]").toInstant().toEpochMilli()
    private var time = cutoff - 1000
    private var calls = 0
    private var remote: String? = null

    private suspend fun session(block: suspend (WatchioSettingsRepository, SeasonalThemes) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "prefs.preferences_pb") }
        val schedule = SeasonalThemes(store, { bundled }, { calls++; remote ?: throw IOException() }, { time })
        try {
            block(WatchioSettingsRepository(store, schedule), schedule)
        } finally {
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    @Test fun websiteRequestUsesExactSchedulePathWithoutNetwork() = runBlocking {
        val client = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            assertEquals("https://raw.githubusercontent.com/IAMSKORPZ/Watchio_Website/main/2711/WCIT/RTA/SREDIVORP/Themes_Endpoints.json", chain.request().url.toString())
            throw IOException("Offline fixture")
        }.build()
        try {
            SeasonalThemes.download(client)
            fail("Expected offline fixture")
        } catch (error: IOException) {
            assertEquals("Offline fixture", error.message)
        }
    }

    @Test fun londonBoundariesAndLegacySelection() {
        val schedule = requireNotNull(ThemeWindow.parse(bundled))
        assertEquals(cutoff, schedule.end)
        assertEquals("watchio-default", schedule.resolve("", false, null, schedule.start - 1))
        assertEquals(nye.id, schedule.resolve("", false, null, schedule.start))
        assertEquals(nye.id, schedule.resolve("", false, null, cutoff - 1))
        assertEquals("watchio-default", schedule.resolve(nye.id, true, null, cutoff))
        assertEquals(nye.id, schedule.resolve(nye.id, true, cutoff, cutoff + 1))
        assertNull(ThemeWindow.parse(bundled.replace("2027", "2025")))
        assertNull(ThemeWindow.parse(bundled.replace("watchio-default", "unknown")))
        assertNull(ThemeWindow.parse("malformed"))
    }

    @Test fun expiryWhileOpenAndManualChoiceAfterRestart() = runBlocking {
        session { repo, _ ->
            time = cutoff - 50
            val events = withTimeout(5000) {
                repo.activeAppearance.onEach { time = cutoff }.take(2).toList()
            }
            assertEquals(listOf(nye.id, "watchio-default"), events.map { it.id })
            repo.applyTheme(nye)
        }
        session { repo, _ -> assertEquals(nye.id, repo.activeAppearance.first().id) }
    }

    @Test fun manualAndCustomPresetsSurviveSchedule() = runBlocking {
        for (preset in listOf(WatchioBuiltInThemes.Light, nye.duplicate("My theme"))) {
            time = cutoff - 1000
            session { repo, _ ->
                repo.applyTheme(preset)
                assertEquals(preset.id, repo.activeAppearance.first().id)
            }
            time = cutoff
            session { repo, _ -> assertEquals(preset.id, repo.activeAppearance.first().id) }
        }
    }

    @Test fun cacheSurvivesReopenBadFeedAndOfflineWithDailyThrottle() = runBlocking {
        remote = bundled.replace(nye.id, WatchioBuiltInThemes.Midnight.id).replace("2027", "2028")
        session { repo, schedule ->
            assertEquals(nye.id, repo.activeAppearance.first().id)
            assertEquals(0, calls)
            schedule.refresh()
            assertEquals(WatchioBuiltInThemes.Midnight.id, repo.activeAppearance.first().id)
        }
        session { repo, schedule ->
            schedule.refresh()
            assertEquals(1, calls)
            for (bad in listOf(null, "{", bundled.replace(nye.id, "unknown"))) {
                remote = bad
                time += SeasonalThemes.DAY
                schedule.refresh()
                assertEquals(WatchioBuiltInThemes.Midnight.id, repo.activeAppearance.first().id)
            }
            assertEquals(4, calls)
        }
    }
}
