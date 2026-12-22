package com.iamskorpz.watchioiptv.core.di

import android.content.Context
import com.iamskorpz.watchioiptv.BuildConfig
import com.iamskorpz.watchioiptv.data.announcements.AnnouncementRemoteDataSource
import com.iamskorpz.watchioiptv.data.announcements.StaticAnnouncementRemoteDataSource
import com.iamskorpz.watchioiptv.data.updates.UpdateRepository
import com.iamskorpz.watchioiptv.data.downloads.OfflineDownloadSourceResolver
import com.iamskorpz.watchioiptv.data.movies.MoviesRepository
import com.iamskorpz.watchioiptv.data.series.SeriesRepository
import com.iamskorpz.watchioiptv.uitest.UitestOfflineDownloadSourceResolver
import com.iamskorpz.watchioiptv.uitest.StartupNotificationFixture
import com.iamskorpz.watchioiptv.uitest.fixtureArtifactDownloadsEnabled
import com.iamskorpz.watchioiptv.uitest.UitestWatchioEndpointConfigSource
import com.iamskorpz.watchioiptv.data.xtream.WatchioEndpointConfigSource
import com.iamskorpz.watchioiptv.core.player.NoOpPlaybackFailoverDiagnostics
import com.iamskorpz.watchioiptv.core.player.PlaybackFailoverDiagnostics
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

internal object AppVariantBindings {
    const val searchExperimentsEnabled = true

    fun createPlaybackFailoverDiagnostics(): PlaybackFailoverDiagnostics = NoOpPlaybackFailoverDiagnostics

    fun createEndpointConfigSource(context: Context, client: OkHttpClient): WatchioEndpointConfigSource =
        UitestWatchioEndpointConfigSource(context)

    fun createOfflineDownloadSourceResolver(moviesRepository: MoviesRepository, seriesRepository: SeriesRepository): OfflineDownloadSourceResolver =
        UitestOfflineDownloadSourceResolver

    fun createAnnouncementRemoteDataSource(context: Context, client: OkHttpClient): AnnouncementRemoteDataSource =
        StaticAnnouncementRemoteDataSource(StartupNotificationFixture(context).announcementFeed())

    fun createUpdateRepository(context: Context, client: OkHttpClient): UpdateRepository = UpdateRepository(
        context = context,
        okHttpClient = client,
        manifestUrl = BuildConfig.UPDATE_MANIFEST_URL,
        expectedChannel = "dev",
        localManifest = { installed -> Json.encodeToString(StartupNotificationFixture(context).updateManifest(installed)) },
        artifactDownloadsEnabled = fixtureArtifactDownloadsEnabled(),
    )
}
