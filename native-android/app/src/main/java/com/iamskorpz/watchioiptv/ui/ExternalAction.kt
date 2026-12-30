package com.iamskorpz.watchioiptv.ui

import android.content.ActivityNotFoundException

internal inline fun externalActionError(unavailable: String, launch: () -> Unit): String? = try {
    launch()
    null
} catch (_: ActivityNotFoundException) {
    unavailable
} catch (_: SecurityException) {
    "Android blocked this action. Check device permissions and try again."
}

internal fun <T> verifiedUpdateUri(resolve: () -> T): T? = try {
    resolve()
} catch (_: IllegalArgumentException) {
    // FileProvider has no configured root for this file.
    null
}
