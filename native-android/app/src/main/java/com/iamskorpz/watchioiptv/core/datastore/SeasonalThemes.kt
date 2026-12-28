package com.iamskorpz.watchioiptv.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit

@Serializable
private data class ThemeFeed(val preset: String, val startsAt: String, val endsAt: String, val fallback: String)

internal data class ThemeWindow(val preset: String, val start: Long, val end: Long, val fallback: String) {
    fun resolve(saved: String, explicit: Boolean, selectedAt: Long?, now: Long): String = when {
        !explicit -> if (now in start until end) preset else fallback
        saved == preset && now >= end && (selectedAt == null || selectedAt in start until end) -> fallback
        else -> saved
    }

    companion object {
        fun parse(raw: String?): ThemeWindow? {
            if (raw == null || raw.length > 4096) return null
            return try {
                val feed = Json.decodeFromString<ThemeFeed>(raw)
                if (WatchioBuiltInThemes.byId(feed.preset) == null ||
                    WatchioBuiltInThemes.byId(feed.fallback) == null || feed.preset == feed.fallback) return null
                val start = Instant.parse(feed.startsAt).toEpochMilli()
                val end = Instant.parse(feed.endsAt).toEpochMilli()
                if (end > start) ThemeWindow(feed.preset, start, end, feed.fallback) else null
            } catch (_: IllegalArgumentException) { null }
            catch (_: DateTimeParseException) { null }
            catch (_: ArithmeticException) { null }
        }
    }
}

class SeasonalThemes(
    private val store: DataStore<Preferences>,
    bundled: () -> String,
    private val fetch: suspend () -> String?,
    internal val now: () -> Long = System::currentTimeMillis,
) {
    private val fallback by lazy {
        try { ThemeWindow.parse(bundled()) } catch (_: IOException) { null }
    }
    private val mutex = Mutex()

    internal fun changes(raw: String?, savedId: String? = null) = flow {
        val window = withContext(Dispatchers.IO) {
            val current = ThemeWindow.parse(raw) ?: fallback
            // A later season must not resurrect a legacy selection from the bundled event.
            if (savedId != null && savedId != current?.preset && savedId == fallback?.preset) fallback else current
        }
        while (true) {
            val time = now()
            emit(window to time)
            val next = when {
                window == null -> break
                time < window.start -> window.start
                time < window.end -> window.end
                else -> break
            }
            delay((next - time).coerceAtMost(DAY))
        }
    }

    internal suspend fun refresh(): Long = mutex.withLock {
        try {
            val time = now()
            val last = store.data.first()[checked]
            if (last != null && time >= last && time - last < DAY) return@withLock DAY - (time - last)
            store.edit { it[checked] = time }
            val raw = fetch()
            if (raw != null && ThemeWindow.parse(raw) != null) store.edit { it[cached] = raw }
        } catch (_: IOException) {
            // Keep the last validated schedule offline.
        }
        DAY
    }

    internal companion object {
        const val DAY = 86_400_000L
        val cached = stringPreferencesKey("seasonal_theme_feed")
        val checked = longPreferencesKey("seasonal_theme_checked")
        val selectedAt = longPreferencesKey("appearance_selected_at")

        suspend fun download(client: OkHttpClient): String? = withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("https://raw.githubusercontent.com/IAMSKORPZ/Watchio_Website/main/2711/WCIT/RTA/SREDIVORP/Themes_Endpoints.json")
                .build()
            val call = client.newCall(request)
            call.timeout().timeout(10, TimeUnit.SECONDS)
            call.execute().use { response ->
                if (!response.isSuccessful) return@use null
                val source = response.body?.source() ?: return@use null
                if (source.request(4097)) null else source.readUtf8()
            }
        }
    }
}
