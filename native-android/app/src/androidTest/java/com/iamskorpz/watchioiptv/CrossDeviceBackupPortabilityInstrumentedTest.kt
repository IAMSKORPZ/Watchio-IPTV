package com.iamskorpz.watchioiptv

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.iamskorpz.watchioiptv.core.database.EpgSourceEntity
import com.iamskorpz.watchioiptv.core.database.FavoriteEntity
import com.iamskorpz.watchioiptv.core.database.ProviderEntity
import com.iamskorpz.watchioiptv.core.database.WatchHistoryEntity
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.database.WatchioMigrations
import com.iamskorpz.watchioiptv.core.datastore.WatchioSettingsRepository
import com.iamskorpz.watchioiptv.core.security.AndroidSecretStore
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.feature.backup.SecureBackupTransferServer
import com.iamskorpz.watchioiptv.feature.backup.ManagedBackupStore
import com.iamskorpz.watchioiptv.feature.backup.WatchioBackupRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CrossDeviceBackupPortabilityInstrumentedTest {
    private val app = ApplicationProvider.getApplicationContext<WatchioNativeApplication>()
    private val managedStore = ManagedBackupStore(app)
    private val args get() = InstrumentationRegistry.getArguments()

    @Test fun seedSourceAndCreateEncryptedManagedBackup() = runBlocking {
        val password = requiredArgument("password")
        Harness(app).use { harness ->
            harness.database.clearAllTables()
            harness.secretStore.replacePortableSecrets(emptyMap())
            managedFixtureFiles().forEach { managedStore.delete(it.id) }

            harness.database.providerDao().upsert(PROVIDER)
            harness.database.favoriteDao().upsert(FAVORITE)
            harness.database.watchHistoryDao().upsert(HISTORY)
            harness.database.epgDao().upsertSource(EPG_SOURCE)
            harness.settings.setThemeJson(THEME)
            harness.settings.setAutomaticContentRefreshEnabled(false)
            harness.settings.setInputMode(InputMode.Touch)
            harness.secretStore.putSecret(USERNAME_KEY, SYNTHETIC_USERNAME)
            harness.secretStore.putSecret(PASSWORD_KEY, SYNTHETIC_PASSWORD)

            val bytes = harness.repository.create(password.toCharArray(), includeCredentials = true)
            try {
                val backup = managedStore.save(bytes, BACKUP_NAME)
                assertEquals(BACKUP_FILE, backup.id)
                assertTrue(backup.sizeBytes > 0)
            } finally {
                bytes.fill(0)
            }
        }
    }

    @Test fun prepareDestinationSentinel() = runBlocking {
        val inputMode = when (requiredArgument("inputMode")) {
            InputMode.Touch.persisted -> InputMode.Touch
            InputMode.TvRemote.persisted -> InputMode.TvRemote
            else -> error("Unsupported synthetic input mode.")
        }
        Harness(app).use { harness ->
            harness.database.clearAllTables()
            harness.secretStore.replacePortableSecrets(mapOf(DESTINATION_SECRET_KEY to DESTINATION_SECRET))
            managedFixtureFiles().forEach { managedStore.delete(it.id) }
            harness.database.providerDao().upsert(DESTINATION_PROVIDER)
            harness.settings.setThemeJson(DESTINATION_THEME)
            harness.settings.setAutomaticContentRefreshEnabled(true)
            harness.settings.setInputMode(inputMode)
        }
    }

    @Test fun serveLatestManagedBackupForDownload() = runBlocking {
        val backup = managedStore.list().first { it.id == BACKUP_FILE }
        serve { it.startExport(backup.id) }
    }

    @Test fun receiveManagedBackupUpload() = runBlocking {
        val before = managedStore.list().map { it.id }.toSet()
        serve(SecureBackupTransferServer::startImport)
        val imported = managedStore.list().single { it.id !in before }
        importMarker().writeText(imported.id)
    }

    @Test fun restoreImportedBackupAndAssertEveryField() = runBlocking {
        val password = requiredArgument("password")
        val expectedInputMode = requiredArgument("inputMode")
        val importedId = importMarker().readText().trim()
        Harness(app).use { harness ->
            val bytes = managedStore.read(importedId)
            val payload = try {
                harness.repository.preview(bytes, password.toCharArray()).first
            } finally {
                bytes.fill(0)
            }
            assertPortableGuide(EPG_SOURCE, payload.epgSources.single())
            harness.repository.restore(payload)

            assertEquals(PROVIDER, harness.database.providerDao().findById(PROVIDER.id))
            assertEquals(DESTINATION_PROVIDER, harness.database.providerDao().findById(DESTINATION_PROVIDER.id))
            assertEquals(FAVORITE, harness.database.favoriteDao().find(PROVIDER.id, FAVORITE.contentType, FAVORITE.contentId, FAVORITE.subContentId))
            assertEquals(HISTORY, harness.database.watchHistoryDao().find(PROVIDER.id, HISTORY.contentType, HISTORY.contentId, HISTORY.subContentId))
            assertEquals(EPG_SOURCE.withoutGuideCache(), harness.database.epgDao().getSources(PROVIDER.id).single())
            assertEquals(THEME, harness.settings.themeJson.first())
            assertFalse(harness.settings.automaticContentRefreshEnabled.first())
            assertEquals(expectedInputMode, harness.settings.inputMode.first().persisted)
            assertEquals(SYNTHETIC_USERNAME, harness.secretStore.getSecret(USERNAME_KEY))
            assertEquals(SYNTHETIC_PASSWORD, harness.secretStore.getSecret(PASSWORD_KEY))
            assertEquals(DESTINATION_SECRET, harness.secretStore.getSecret(DESTINATION_SECRET_KEY))
            assertNotNull(managedStore.list().firstOrNull { it.id == importedId })
        }
    }

    private suspend fun serve(start: (SecureBackupTransferServer) -> Unit) {
        SecureBackupTransferServer(managedStore).use { server ->
            sessionMarker().delete()
            start(server)
            val state = server.state.value
            check(state.active && state.port > 0 && state.authorization.isNotBlank())
            sessionMarker().writeText("${state.host}\n${state.port}\n${state.authorization}")
            val deadline = System.currentTimeMillis() + 90_000
            while (server.state.value.active && System.currentTimeMillis() < deadline) delay(100)
            sessionMarker().delete()
            assertFalse("Transfer session timed out.", server.state.value.active)
            assertEquals(null, server.state.value.error)
            assertNotNull(server.state.value.message)
        }
    }

    private fun requiredArgument(name: String): String =
        requireNotNull(args.getString(name)).also { require(it.isNotBlank()) }

    private fun managedFixtureFiles() = managedStore.list().filter {
        it.id == BACKUP_FILE || it.displayName.startsWith("Imported-")
    }

    private fun sessionMarker() = File(app.filesDir, "cross-device-transfer-session.txt")
    private fun importMarker() = File(app.filesDir, "cross-device-import-id.txt")

    private class Harness(context: Context) : AutoCloseable {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val databaseFile = context.getDatabasePath("cross-device-fixture.db")
        private val dataStoreFile = File(context.filesDir, "cross-device-fixture.preferences_pb")
        val database = Room.databaseBuilder(context, WatchioDatabase::class.java, databaseFile.name)
            .addMigrations(
                WatchioMigrations.MIGRATION_3_4,
                WatchioMigrations.MIGRATION_4_5,
                WatchioMigrations.MIGRATION_5_6,
                WatchioMigrations.MIGRATION_6_7,
                WatchioMigrations.MIGRATION_7_8,
                WatchioMigrations.MIGRATION_8_9,
                WatchioMigrations.MIGRATION_9_10,
            )
            .build()
        private val dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { dataStoreFile })
        val secretStore = AndroidSecretStore(context, "cross-device-fixture-secrets")
        val settings = WatchioSettingsRepository(dataStore)
        val repository = WatchioBackupRepository(context, database, dataStore, secretStore)

        override fun close() {
            database.close()
            scope.cancel()
        }
    }

    companion object {
        private const val BACKUP_NAME = "CrossDeviceFixture"
        private const val BACKUP_FILE = "$BACKUP_NAME.watchio"
        private const val PROVIDER_ID = "cross-device-source"
        private const val USERNAME_KEY = "provider.$PROVIDER_ID.xtream_username"
        private const val PASSWORD_KEY = "provider.$PROVIDER_ID.xtream_password"
        private const val DESTINATION_SECRET_KEY = "synthetic.destination.sentinel"
        private const val SYNTHETIC_USERNAME = "portable-user"
        private const val SYNTHETIC_PASSWORD = "portable-secret"
        private const val DESTINATION_SECRET = "destination-preserved"
        private const val THEME = "cross-device-theme"
        private const val DESTINATION_THEME = "destination-theme"
        private val PROVIDER = ProviderEntity(PROVIDER_ID, "Portable Synthetic Provider", "Xtream", "https://synthetic.invalid", 101, 102, 103, true)
        private val DESTINATION_PROVIDER = ProviderEntity("destination-sentinel", "Destination Sentinel", "M3U", null, 201, 202, null, true)
        private val FAVORITE = FavoriteEntity(PROVIDER_ID, "Movie", "portable-movie", "", "Portable Movie", null, 301)
        private val HISTORY = WatchHistoryEntity(PROVIDER_ID, "Series", "portable-series", "episode-2", "Portable Episode", null, 4_000, 40_000, 401)
        private val EPG_SOURCE = EpgSourceEntity(
            PROVIDER_ID, "portable-epg", "xmltv", "https://synthetic.invalid/epg.xml", true, 7,
            501, 502, 503, "synthetic previous error", "synthetic-etag", "synthetic-last-modified", 11, 22, 504, 505,
        )
    }
}
