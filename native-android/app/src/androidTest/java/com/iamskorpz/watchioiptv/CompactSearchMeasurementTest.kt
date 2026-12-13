package com.iamskorpz.watchioiptv

import android.content.Context
import android.content.ContextWrapper
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.iamskorpz.watchioiptv.core.database.ProviderEntity
import com.iamskorpz.watchioiptv.core.database.VodStreamEntity
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.data.library.SearchBackendMode
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.library.SearchCatalogueDelta
import com.iamskorpz.watchioiptv.data.library.SearchIndex
import com.iamskorpz.watchioiptv.data.library.SearchRepository
import com.iamskorpz.watchioiptv.data.library.SearchScope
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import java.io.File
import java.util.UUID
import kotlin.math.ceil
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompactSearchMeasurementTest {
    @Test fun measureFileBackedRoomAndCompactIndex() = runBlocking {
        val rows = InstrumentationRegistry.getArguments().getString("searchRows")?.toIntOrNull()
        assumeTrue(rows != null && rows in setOf(100_000, 250_000, 500_000))
        val count = checkNotNull(rows)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = "compact-measure-${UUID.randomUUID()}"
        val provider = ProviderId("synthetic")
        val directory = File(context.cacheDir, key).apply { check(mkdir()) }
        val isolated = object : ContextWrapper(context) {
            override fun getNoBackupFilesDir(): File = directory
        }
        val db = Room.databaseBuilder(context, WatchioDatabase::class.java, "$key.db").build()
        try {
            db.providerDao().upsert(ProviderEntity(provider.value, "Synthetic", "xtream", null, 1, 1, null, true))
            val labels = listOf("Cafe Horizon", "Moonlight Archive", "Tidal Current", "Solar News",
                "Kings Road", "Mystery Theatre", "Night Train", "Harbour View")
            for (start in 0 until count step 1024) {
                db.vodDao().upsertAll((start until minOf(start + 1024, count)).map { index ->
                    val title = "${labels[index % labels.size]} ${index.toString(36)}"
                    fixtureMovie(provider, index, title)
                })
            }
            val queries = listOf("cafe horizon", "moonl", "light archive", "solra news", "tidal",
                "kings", "absent programme", "night train", "view", "mystery theatre")
            val catalogue = SearchCatalogGeneration()
            val repository = SearchRepository(
                database = db, settingsRepository = DeviceSettings(provider), indexContext = isolated,
                mode = SearchBackendMode.Indexed, generation = catalogue,
            )
            val before = sampleMemory()
            val peak = List(3) { 0L }.toMutableList()
            fun capture() = sampleMemory().forEachIndexed { index, sample -> peak[index] = maxOf(peak[index], sample) }
            val sampler = launch(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
                while (true) {
                    capture()
                    delay(25)
                }
            }
            val coldStart = now()
            val cold = try {
                repository.indexedPage(provider, queries.first(), SearchScope.Movies, 500).phase
            } finally {
                sampler.cancelAndJoin()
            }
            val coldMs = elapsed(coldStart)
            val compactFile = File(directory, SearchIndex.FILE_NAME)
            assertTrue(compactFile.isFile)
            assertTrue(cold.results.movies.isNotEmpty())
            val steady = sampleMemory()
            val warm = mutableListOf<Double>()
            val rankAndHydration = mutableListOf<Double>()
            val firstUseful = mutableListOf<Double>()
            val complete = mutableListOf<Double>()
            repeat(30) { index ->
                val query = queries[index % queries.size]
                val start = now()
                val indexed = repository.indexedPage(provider, query, SearchScope.Movies, 500).phase
                warm += elapsed(start)
                rankAndHydration += indexed.rankingMs
                val progressiveStart = now()
                var first: Double? = null
                val result = repository.searchProgressively(provider, query, SearchScope.Movies) { partial ->
                    if (partial.results.movies.isNotEmpty()) first = elapsed(progressiveStart)
                }
                val total = elapsed(progressiveStart)
                complete += total
                if (result.results.movies.isNotEmpty()) firstUseful += first ?: total
                assertEquals(indexed.results, result.results)
            }
            val request = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
                repository.indexedPage(provider, "light archive", SearchScope.Movies, 500)
            }
            val pending = !request.isCompleted
            val cancelStart = now()
            request.cancelAndJoin()
            val cancellation = elapsed(cancelStart).takeIf { pending }
            val delta = SearchCatalogueDelta(provider, ContentType.Movie, setOf("0"))
            val updateStart = now()
            catalogue.mutate(delta) { db.vodDao().upsertAll(listOf(fixtureMovie(provider, 0, "Replacement Feature"))) }
            val updated = repository.indexedPage(provider, "replacement feature", SearchScope.Movies, 500).phase
            val updateMs = elapsed(updateStart)
            assertEquals(listOf("0"), updated.results.movies.map { it.contentId })
            Log.i("WatchioCompactMetrics",
                "rows=$count coldMs=$coldMs preparationMs=${cold.preparationMs} warmP95Ms=${p95(warm)} " +
                    "rankAndRoomHydrationP95Ms=${p95(rankAndHydration)} firstUsefulP95Ms=${p95(firstUseful)} " +
                    "completeP95Ms=${p95(complete)} cancellationMs=$cancellation updateAndSearchMs=$updateMs " +
                    "storageBytes=${compactFile.length()} baselineJavaNativePssKiB=$before " +
                    "indexingPeakJavaNativePssKiB=$peak postBuildJavaNativePssKiB=$steady")
            repository.removeExperimentalIndex(provider)
            Unit
        } finally {
            db.close()
            context.deleteDatabase("$key.db")
            // Only this test's unique disposable directory is removed.
            directory.deleteRecursively()
        }
    }

    private fun fixtureMovie(provider: ProviderId, index: Int, title: String): VodStreamEntity =
        VodStreamEntity(
            providerId = provider.value, streamId = index.toString(), name = title,
            normalizedName = title.lowercase(), posterUrl = null, categoryId = null, rating = null,
            containerExtension = null, genre = null, trailer = null, serverOrder = index, updatedAtEpochMs = 1,
        )

    private fun sampleMemory(): List<Long> {
        val runtime = Runtime.getRuntime()
        return listOf((runtime.totalMemory() - runtime.freeMemory()) / 1024,
            Debug.getNativeHeapAllocatedSize() / 1024, Debug.getPss())
    }

    private fun now() = SystemClock.elapsedRealtimeNanos()
    private fun elapsed(start: Long) = (now() - start) / 1_000_000.0
    private fun p95(values: List<Double>) = values.sorted()[ceil(values.size * .95).toInt() - 1]

    private class DeviceSettings(provider: ProviderId) : SettingsRepository {
        override val selectedProviderId = MutableStateFlow<ProviderId?>(provider)
        override val inputMode = MutableStateFlow(InputMode.Auto)
        override val streamFormat = MutableStateFlow(StreamFormat.Auto)
        override suspend fun setSelectedProviderId(providerId: ProviderId?) { selectedProviderId.value = providerId }
        override suspend fun setInputMode(inputMode: InputMode) { this.inputMode.value = inputMode }
        override suspend fun setStreamFormat(streamFormat: StreamFormat) { this.streamFormat.value = streamFormat }
    }
}
