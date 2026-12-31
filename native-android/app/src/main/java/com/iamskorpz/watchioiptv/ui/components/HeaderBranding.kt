package com.iamskorpz.watchioiptv.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okhttp3.Request

private const val ROOT = "https://raw.githubusercontent.com/IAMSKORPZ/Watchio_Website/refs/heads/main/img/Watchio_Images/"
private const val MAX_BYTES = 2L * 1024 * 1024
private val pngHeader = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
private val pngEnd = byteArrayOf(0, 0, 0, 0, 73, 69, 78, 68, -82, 66, 96, -126)

internal class LogoCache<T : Any>(
    private val file: File,
    private val url: String,
    private val decode: (ByteArray) -> T?,
) {
    val image = MutableStateFlow<T?>(null)
    private var etag = ""

    private fun validated(bytes: ByteArray): T? {
        if (bytes.size < 45 || !pngHeader.indices.all { bytes[it] == pngHeader[it] } ||
            !pngEnd.indices.all { bytes[bytes.size - pngEnd.size + it] == pngEnd[it] }) return null
        return decode(bytes)
    }

    fun restore() {
        if (image.value != null || !file.isFile || file.length() > MAX_BYTES + 1026) return
        try {
            java.io.DataInputStream(file.inputStream().buffered()).use {
                val tag = it.readUTF()
                val cached = validated(it.readBytes()) ?: return
                etag = tag
                image.value = cached
            }
        } catch (_: IOException) {
            // A damaged record must not trigger a conditional request.
        }
    }

    fun refresh(client: OkHttpClient) {
        val temp = File(file.parentFile, file.name + ".tmp")
        try {
            val request = Request.Builder().url(url).cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
            if (etag.isNotEmpty()) request.header("If-None-Match", etag)
            client.newCall(request.build()).execute().use { response ->
                if (response.code != 200) return // Includes 304: reuse the decoded image.
                val body = response.body ?: return
                if (body.contentLength() > MAX_BYTES || body.source().request(MAX_BYTES + 1)) return
                val bytes = body.bytes()
                val decoded = validated(bytes) ?: return
                val tag = response.header("ETag").orEmpty().takeIf { it.length <= 1024 }.orEmpty()
                // Commit validator and pixels together, only after decoding succeeds.
                java.io.DataOutputStream(temp.outputStream().buffered()).use {
                    it.writeUTF(tag)
                    it.write(bytes)
                }
                FileSystem.SYSTEM.atomicMove(temp.toOkioPath(), file.toOkioPath())
                etag = tag
                image.value = decoded
            }
        } catch (_: IOException) {
            // Offline or storage unavailable: retain last good image.
        } catch (_: IllegalArgumentException) {
            // Malformed cached header or image.
        } finally {
            temp.delete()
        }
    }
}

private fun decodeLogo(bytes: ByteArray): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    if (options.outMimeType != "image/png" || options.outWidth !in 1..4096 ||
        options.outHeight !in 1..4096 || options.outWidth * options.outHeight > 8_000_000) return null
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1024) {
        options.inSampleSize *= 2
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}

internal class HeaderBranding(directory: File, client: OkHttpClient) {
    private val http = client.newBuilder().followRedirects(false).callTimeout(10, TimeUnit.SECONDS).build()
    private val lock = Mutex()
    private var lastCheck: Long? = null
    val home = LogoCache(File(directory, "home-logo"), ROOT + "Watchio_Home_Left_Logo.png", ::decodeLogo)

    suspend fun refresh(foreground: Boolean) = withContext(Dispatchers.IO) {
        if (!lock.tryLock()) return@withContext
        try {
            val now = android.os.SystemClock.elapsedRealtime()
            if (!foreground && lastCheck?.let { now - it < 60_000 } == true) return@withContext
            lastCheck = now
            home.restore()
            home.refresh(http)
        } finally {
            lock.unlock()
        }
    }
}

internal val LocalHeaderBranding = staticCompositionLocalOf<HeaderBranding?> { null }

@Composable
internal fun HeaderLogo(home: Boolean, modifier: Modifier, fallback: @Composable () -> Unit) {
    val branding = LocalHeaderBranding.current
    val logo = branding?.home
    val bitmap = logo?.image?.collectAsState()?.value
    if (bitmap == null) fallback()
    else Image(bitmap, if (home) "Watchio IPTV" else null,
        modifier.testTag(if (home) "home-brand-image" else "header-brand-image"), contentScale = ContentScale.Fit)
}
