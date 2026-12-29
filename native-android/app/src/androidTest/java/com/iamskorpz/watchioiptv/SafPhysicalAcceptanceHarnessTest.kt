package com.iamskorpz.watchioiptv

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.core.database.EpgSourceEntity
import com.iamskorpz.watchioiptv.core.database.FavoriteEntity
import com.iamskorpz.watchioiptv.core.database.ProviderEntity
import com.iamskorpz.watchioiptv.core.database.WatchHistoryEntity
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.core.model.ProviderId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// Portable source settings survive, but remote freshness cannot describe an absent local cache.
internal fun EpgSourceEntity.withoutGuideCache() = copy(
    lastRefreshAtEpochMs = null, lastSuccessAtEpochMs = null, etag = null,
    lastModified = null, channelCount = 0, programmeCount = 0,
)

internal fun assertPortableGuide(
    expected: EpgSourceEntity,
    actual: com.iamskorpz.watchioiptv.feature.backup.BackupEpgSource,
) {
    assertEquals(expected, EpgSourceEntity(
        actual.providerId, actual.sourceId, actual.sourceType, actual.url, actual.enabled, actual.priority,
        actual.lastRefreshAt, actual.lastSuccessAt, actual.lastErrorAt, actual.lastError, actual.etag,
        actual.lastModified, actual.channelCount, actual.programmeCount, actual.createdAt, actual.updatedAt,
    ))
}

@RunWith(AndroidJUnit4::class)
class SafPhysicalAcceptanceHarnessTest {
    private val application = ApplicationProvider.getApplicationContext<WatchioNativeApplication>()
    private val container get() = application.container

    // Explicit repository-only fixture for an unattended run. Normal SAF tests still require the picker.
    @org.junit.Before fun prepareRequestedRoundTrip() {
        val args = androidx.test.platform.app.InstrumentationRegistry.getArguments()
        if (args.getString("syntheticRoundTrip") != "true") return
        check(application.packageName == "com.iamskorpz.watchioiptv.uitest")
        check(args.getString("class") == "${javaClass.name}#assertRestoredState")
        seedDeterministicSource()
        runBlocking {
            val password = java.util.UUID.randomUUID().toString()
            val bytes = container.backupRepository.create(password.toCharArray(), includeCredentials = true)
            try {
                prepareDestinationSentinel()
                assertNull(container.database.providerDao().findById(XTREAM_PROVIDER.id))
                val payload = container.backupRepository.preview(bytes, password.toCharArray()).first
                assertPortableGuide(EPG_SOURCE, payload.epgSources.single())
                container.backupRepository.restore(payload)
            } finally {
                bytes.fill(0)
            }
        }
    }

    @Test
    fun seedDeterministicSource() = runBlocking {
        container.database.clearAllTables()
        container.secretStore.replacePortableSecrets(
            mapOf(
                USERNAME_KEY to SYNTHETIC_USERNAME,
                PASSWORD_KEY to SYNTHETIC_PASSWORD,
            ),
        )
        container.database.providerDao().upsert(XTREAM_PROVIDER)
        container.database.providerDao().upsert(M3U_PROVIDER)
        container.database.favoriteDao().upsert(FAVORITE)
        container.database.watchHistoryDao().upsert(HISTORY)
        container.database.epgDao().upsertSource(EPG_SOURCE)
        container.settingsRepository.setSelectedProviderId(ProviderId(XTREAM_PROVIDER.id))
        container.settingsRepository.setThemeJson(SOURCE_THEME)
        container.settingsRepository.setAutomaticContentRefreshEnabled(false)
        container.settingsRepository.setInputMode(InputMode.Touch)
    }

    @Test
    fun defaultBackupExcludesCredentials() = runBlocking {
        val bytes = container.backupRepository.create(DEFAULT_TEST_PASSWORD.toCharArray(), includeCredentials = false)
        try {
            val payload = container.backupRepository.preview(bytes, DEFAULT_TEST_PASSWORD.toCharArray()).first
            assertTrue(payload.encryptedCredentials.isEmpty())
        } finally {
            bytes.fill(0)
        }
    }

    @Test
    fun prepareDestinationSentinel() = runBlocking {
        container.database.clearAllTables()
        container.secretStore.replacePortableSecrets(mapOf(DESTINATION_SECRET_KEY to DESTINATION_SECRET))
        container.database.providerDao().upsert(DESTINATION_PROVIDER)
        container.settingsRepository.setSelectedProviderId(ProviderId(DESTINATION_PROVIDER.id))
        container.settingsRepository.setThemeJson(DESTINATION_THEME)
        container.settingsRepository.setAutomaticContentRefreshEnabled(true)
        container.settingsRepository.setInputMode(InputMode.Touch)
    }

    @Test
    fun assertRestoredState() = runBlocking {
        assertEquals(XTREAM_PROVIDER, container.database.providerDao().findById(XTREAM_PROVIDER.id))
        assertEquals(M3U_PROVIDER, container.database.providerDao().findById(M3U_PROVIDER.id))
        assertEquals(DESTINATION_PROVIDER, container.database.providerDao().findById(DESTINATION_PROVIDER.id))
        assertEquals(FAVORITE, container.database.favoriteDao().find(XTREAM_PROVIDER.id, FAVORITE.contentType, FAVORITE.contentId, FAVORITE.subContentId))
        assertEquals(HISTORY, container.database.watchHistoryDao().find(XTREAM_PROVIDER.id, HISTORY.contentType, HISTORY.contentId, HISTORY.subContentId))
        assertRestoredEpgSource(container.database.epgDao().getSources(XTREAM_PROVIDER.id).single())
        assertEquals(SOURCE_THEME, container.settingsRepository.themeJson.first())
        assertFalse(container.settingsRepository.automaticContentRefreshEnabled.first())
        assertEquals(InputMode.Touch, container.settingsRepository.inputMode.first())
        assertEquals(SYNTHETIC_USERNAME, container.secretStore.getSecret(USERNAME_KEY))
        assertEquals(SYNTHETIC_PASSWORD, container.secretStore.getSecret(PASSWORD_KEY))
        assertEquals(DESTINATION_SECRET, container.secretStore.getSecret(DESTINATION_SECRET_KEY))
        assertFalse(container.backupRepository.hasUnresolvedRecovery())
    }

    private fun assertRestoredEpgSource(actual: EpgSourceEntity) {
        assertEquals(EPG_SOURCE.providerId, actual.providerId)
        assertEquals(EPG_SOURCE.sourceId, actual.sourceId)
        assertEquals(EPG_SOURCE.sourceType, actual.sourceType)
        assertEquals(EPG_SOURCE.url, actual.url)
        assertEquals(EPG_SOURCE.enabled, actual.enabled)
        assertEquals(EPG_SOURCE.priority, actual.priority)
        assertEquals(EPG_SOURCE.withoutGuideCache(), actual)
        assertEquals(EPG_SOURCE.createdAtEpochMs, actual.createdAtEpochMs)
    }

    @Test
    fun assertCancelledRestoreDidNotChangeSource() = runBlocking {
        assertEquals(XTREAM_PROVIDER, container.database.providerDao().findById(XTREAM_PROVIDER.id))
        assertEquals(M3U_PROVIDER, container.database.providerDao().findById(M3U_PROVIDER.id))
        assertNull(container.database.providerDao().findById(DESTINATION_PROVIDER.id))
        assertEquals(SYNTHETIC_USERNAME, container.secretStore.getSecret(USERNAME_KEY))
        assertFalse(container.backupRepository.hasUnresolvedRecovery())
    }

    companion object {
        private const val XTREAM_ID = "saf-source-xtream"
        private const val USERNAME_KEY = "provider.$XTREAM_ID.xtream_username"
        private const val PASSWORD_KEY = "provider.$XTREAM_ID.xtream_password"
        private const val DESTINATION_SECRET_KEY = "synthetic.saf.destination"
        private const val SYNTHETIC_USERNAME = "saf-portable-user"
        private const val SYNTHETIC_PASSWORD = "saf-portable-secret"
        private const val DESTINATION_SECRET = "saf-destination-preserved"
        private const val SOURCE_THEME = "saf-source-theme"
        private const val DESTINATION_THEME = "saf-destination-theme"
        private const val DEFAULT_TEST_PASSWORD = "synthetic-default-exclusion-password"
        private val XTREAM_PROVIDER = ProviderEntity(XTREAM_ID, "SAF Synthetic Xtream", "Xtream", "https://synthetic.invalid", 101, 102, 103, true)
        private val M3U_PROVIDER = ProviderEntity("saf-source-m3u", "SAF Synthetic Playlist", "M3U", null, 111, 112, 113, true)
        private val DESTINATION_PROVIDER = ProviderEntity("saf-destination", "SAF Destination Sentinel", "M3U", null, 201, 202, null, true)
        private val FAVORITE = FavoriteEntity(XTREAM_ID, "Movie", "saf-movie", "", "SAF Favourite", null, 301)
        private val HISTORY = WatchHistoryEntity(XTREAM_ID, "Series", "saf-series", "episode-2", "SAF Continue Watching", null, 4_000, 40_000, 401)
        private val EPG_SOURCE = EpgSourceEntity(
            XTREAM_ID, "saf-epg", "xmltv", "https://synthetic.invalid/epg.xml", true, 7,
            501, 502, 503, "synthetic previous error", "synthetic-etag", "synthetic-last-modified", 11, 22, 504, 505,
        )
    }
}
