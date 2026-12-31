package com.iamskorpz.watchioiptv.ui

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import android.os.SystemClock
import com.iamskorpz.watchioiptv.core.diagnostics.QuickLoginBootstrapTrace
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.InputMode as ComposeInputMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.iamskorpz.watchioiptv.core.di.AppContainer
import com.iamskorpz.watchioiptv.LocalGeneral
import com.iamskorpz.watchioiptv.WatchioNativeApplication
import com.iamskorpz.watchioiptv.domain.repository.GeneralSettings
import com.iamskorpz.watchioiptv.data.refresh.Preparation
import com.iamskorpz.watchioiptv.data.refresh.observePreparationWait
import com.iamskorpz.watchioiptv.data.refresh.nextRefresh
import com.iamskorpz.watchioiptv.data.refresh.syncSections
import com.iamskorpz.watchioiptv.core.device.DeviceInputDetection
import com.iamskorpz.watchioiptv.core.device.detectDeviceInput
import com.iamskorpz.watchioiptv.core.device.label
import com.iamskorpz.watchioiptv.data.epg.EpgRefreshInterval
import com.iamskorpz.watchioiptv.data.m3u.M3uImportState
import com.iamskorpz.watchioiptv.data.refresh.isPlaybackRouteForAutoRefreshDeferral
import com.iamskorpz.watchioiptv.data.xtream.XtreamImportState
import com.iamskorpz.watchioiptv.BuildConfig
import com.iamskorpz.watchioiptv.feature.home.HomeViewModel
import com.iamskorpz.watchioiptv.feature.announcements.AnnouncementsScreen
import com.iamskorpz.watchioiptv.feature.announcements.AnnouncementsViewModel
import com.iamskorpz.watchioiptv.feature.bootstrap.BootstrapDestination
import com.iamskorpz.watchioiptv.feature.bootstrap.BootstrapViewModel
import com.iamskorpz.watchioiptv.feature.live.FullscreenPlayerScreen
import com.iamskorpz.watchioiptv.feature.live.LiveTvScreen
import com.iamskorpz.watchioiptv.feature.live.LiveTvViewModel
import com.iamskorpz.watchioiptv.feature.library.GlobalSearchScreen
import com.iamskorpz.watchioiptv.feature.library.GlobalSearchViewModel
import com.iamskorpz.watchioiptv.feature.library.MyListScreen
import com.iamskorpz.watchioiptv.feature.library.MyListViewModel
import com.iamskorpz.watchioiptv.feature.library.contentRoute
import com.iamskorpz.watchioiptv.feature.library.searchRoute
import com.iamskorpz.watchioiptv.feature.settings.DriveStorage
import com.iamskorpz.watchioiptv.feature.settings.StorageDestination
import com.iamskorpz.watchioiptv.feature.movies.MovieDetailsScreen
import com.iamskorpz.watchioiptv.feature.movies.MoviePlayerScreen
import com.iamskorpz.watchioiptv.feature.movies.MoviesScreen
import com.iamskorpz.watchioiptv.feature.movies.MoviesViewModel
import com.iamskorpz.watchioiptv.feature.downloads.DownloadsScreen
import com.iamskorpz.watchioiptv.feature.downloads.DownloadsViewModel
import com.iamskorpz.watchioiptv.feature.downloads.OfflinePlaybackViewModel
import com.iamskorpz.watchioiptv.feature.movies.openYoutubeTrailer
import com.iamskorpz.watchioiptv.feature.player.PlayerContentContext
import com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen
import com.iamskorpz.watchioiptv.feature.series.SeriesDetailsScreen
import com.iamskorpz.watchioiptv.feature.series.SeriesScreen
import com.iamskorpz.watchioiptv.feature.series.SeriesViewModel
import com.iamskorpz.watchioiptv.feature.provider.M3uProviderViewModel
import com.iamskorpz.watchioiptv.feature.provider.ProviderManagementUiState
import com.iamskorpz.watchioiptv.feature.provider.ProviderManagementViewModel
import com.iamskorpz.watchioiptv.feature.provider.ProviderRemovalOutcome
import com.iamskorpz.watchioiptv.feature.provider.ProviderRowUiState
import com.iamskorpz.watchioiptv.feature.provider.XtreamProviderViewModel
import com.iamskorpz.watchioiptv.feature.provider.QuickLoginUiState
import com.iamskorpz.watchioiptv.feature.provider.QuickLoginViewModel
import com.iamskorpz.watchioiptv.feature.settings.AccountInformationUiState
import com.iamskorpz.watchioiptv.feature.settings.AccountInformationViewModel
import com.iamskorpz.watchioiptv.feature.settings.SettingsUiState
import com.iamskorpz.watchioiptv.feature.settings.SettingsViewModel
import com.iamskorpz.watchioiptv.feature.settings.AppearanceScreen
import com.iamskorpz.watchioiptv.feature.settings.AppearanceViewModel
import com.iamskorpz.watchioiptv.feature.settings.FootballDataConnectionStatus
import com.iamskorpz.watchioiptv.feature.settings.FootballDataSettingsUiState
import com.iamskorpz.watchioiptv.feature.settings.FootballDataSettingsViewModel
import com.iamskorpz.watchioiptv.feature.settings.UpdatesScreen
import com.iamskorpz.watchioiptv.feature.settings.UpdatesViewModel
import com.iamskorpz.watchioiptv.feature.startup.StartupAnnouncementModal
import com.iamskorpz.watchioiptv.feature.startup.StartupUpdateModal
import com.iamskorpz.watchioiptv.feature.startup.resolveStartupNotification
import com.iamskorpz.watchioiptv.feature.startup.StartupNotification
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideScreen
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideUiState
import com.iamskorpz.watchioiptv.feature.tvguide.WatchioGuideChannel
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideViewModel
import com.iamskorpz.watchioiptv.feature.tvguide.EpgCategoriesScreen
import com.iamskorpz.watchioiptv.feature.tvguide.EpgCategoriesViewModel
import com.iamskorpz.watchioiptv.feature.sports.SportsScreen
import com.iamskorpz.watchioiptv.feature.sports.SportsViewModel
import com.iamskorpz.watchioiptv.feature.sports.v2.SportsBroadcastSettingsState
import com.iamskorpz.watchioiptv.feature.sports.v2.SportsBroadcastSettingsViewModel
import com.iamskorpz.watchioiptv.feature.sports.v2.SportsCapability
import com.iamskorpz.watchioiptv.feature.sports.v2.SportsDataSource
import com.iamskorpz.watchioiptv.feature.sports.v2.sportsProviderDisplayName
import com.iamskorpz.watchioiptv.feature.sports.v2.sportsProviderInfo
import com.iamskorpz.watchioiptv.feature.sports.v2.SportsConnectionState
import com.iamskorpz.watchioiptv.core.util.SystemWatchioClock
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.AnnouncementAction
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.repository.ControlAutoHideDelay
import com.iamskorpz.watchioiptv.domain.repository.VideoScalingMode
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.iamskorpz.watchioiptv.ui.components.WatchioButton
import com.iamskorpz.watchioiptv.ui.components.WatchioButtonVariant
import com.iamskorpz.watchioiptv.ui.components.inputBounds
import com.iamskorpz.watchioiptv.ui.components.WatchioCard
import com.iamskorpz.watchioiptv.ui.components.WatchioSurfaceRole
import com.iamskorpz.watchioiptv.ui.components.WatchioFocusableCard
import com.iamskorpz.watchioiptv.ui.components.WatchioPageHeader
import com.iamskorpz.watchioiptv.ui.components.HeaderLogo
import com.iamskorpz.watchioiptv.ui.components.WatchioProgressBar
import com.iamskorpz.watchioiptv.ui.components.WatchioScreenHeader
import com.iamskorpz.watchioiptv.ui.icons.WatchioIcon
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconColors
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconKind
import com.iamskorpz.watchioiptv.ui.icons.identityColor
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioColors
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioComponentSizes
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioIconSizes
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioRadii
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioSpacing
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioTypography
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import com.iamskorpz.watchioiptv.ui.theme.WatchioThemeState
import com.iamskorpz.watchioiptv.ui.theme.WatchioThemeDefinition
import com.iamskorpz.watchioiptv.ui.theme.WatchioAppBackground
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import com.iamskorpz.watchioiptv.ui.theme.NewYearHomeOpacity
import com.iamskorpz.watchioiptv.ui.theme.newYearHomeTrim
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioAppearance
import com.iamskorpz.watchioiptv.ui.theme.watchioScreenBackgroundColor
import com.iamskorpz.watchioiptv.data.live.LiveTvChannel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

internal enum class LivePlaybackOrigin {
    Live,
    Sports,
    TvGuide,
}

internal fun isLivePlaybackReturnTransition(
    origin: LivePlaybackOrigin,
    currentRoute: String?,
    visibleRoutes: List<String?>,
): Boolean {
    val restoredRouteMatches = when (origin) {
        LivePlaybackOrigin.Sports -> currentRoute == "sports"
        LivePlaybackOrigin.TvGuide -> currentRoute?.startsWith("tv-guide") == true
        LivePlaybackOrigin.Live -> currentRoute == "live"
    }
    return restoredRouteMatches && visibleRoutes.any { it?.startsWith("live/fullscreen") == true }
}

internal fun livePlaybackOrigin(value: String?): LivePlaybackOrigin = when (value) {
    "sports" -> LivePlaybackOrigin.Sports
    "tv-guide" -> LivePlaybackOrigin.TvGuide
    else -> LivePlaybackOrigin.Live
}

internal class LivePlaybackCloseGuard {
    private var handled = false

    fun close(action: () -> Unit) {
        if (handled) return
        handled = true
        action()
    }
}

internal class LivePlaybackReturnBackGuard(
    private val protectionWindowMs: Long = 250L,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) {
    private var protectedOrigin: LivePlaybackOrigin? = null
    private var expiresAtMs: Long = 0L

    fun arm(origin: LivePlaybackOrigin) {
        protectedOrigin = origin
        expiresAtMs = elapsedRealtime() + protectionWindowMs
    }

    fun consumeIfProtected(origin: LivePlaybackOrigin): Boolean {
        val now = elapsedRealtime()
        val armedOrigin = protectedOrigin
        if (armedOrigin != origin || now > expiresAtMs) {
            clear()
            return false
        }
        clear()
        return true
    }

    fun consumeIfTransitionProtected(): Boolean {
        val now = elapsedRealtime()
        val armedOrigin = protectedOrigin
        if (armedOrigin == null || now > expiresAtMs) {
            clear()
            return false
        }
        clear()
        return true
    }

    private fun clear() {
        protectedOrigin = null
        expiresAtMs = 0L
    }
}

internal fun guideFullscreenContext(
    state: TvGuideUiState,
    preview: (WatchioGuideChannel) -> Unit,
    close: () -> Unit,
    clockPattern: String = "HH:mm",
): PlayerContentContext.Live {
    val index = state.channels.indexOfFirst { it.channelId == state.previewChannelId }
    val channel = state.channels.getOrNull(index)
    val programme = channel?.let { state.programmes[it.channelId]?.firstOrNull { slot ->
        state.nowEpochMs >= slot.startUtcMs && state.nowEpochMs < slot.endUtcMs
    } }
    val canSwitch = index >= 0 && state.channels.size > 1
    fun switchBy(delta: Int) {
        if (canSwitch) preview(state.channels[(index + delta + state.channels.size) % state.channels.size])
    }
    return PlayerContentContext.Live(
        channelName = channel?.displayName ?: "Live TV",
        channelLogoUrl = channel?.logo,
        programmeTitle = programme?.title ?: "Live Broadcast",
        programmeStartTime = formatEpochToTime(programme?.startUtcMs, clockPattern),
        programmeEndTime = formatEpochToTime(programme?.endUtcMs, clockPattern),
        programmeProgress = programme?.progress,
        hasPreviousChannel = canSwitch,
        hasNextChannel = canSwitch,
        onChannelsClick = close,
        onPreviousChannel = { switchBy(-1) },
        onNextChannel = { switchBy(1) },
    )
}

internal fun closeLiveFullscreen(
    navController: NavHostController,
    origin: LivePlaybackOrigin,
) {
    val targetRoute = when (origin) {
        LivePlaybackOrigin.Sports -> "sports"
        LivePlaybackOrigin.TvGuide -> "tv-guide?categoryId={categoryId}"
        LivePlaybackOrigin.Live -> "live"
    }
    if (navController.currentDestination?.route == targetRoute) return
    if (navController.popBackStack(targetRoute, inclusive = false)) return

    // A restored fullscreen destination may no longer have its origin below it.
    // Replace only that orphaned player destination instead of popping outside Watchio.
    val currentDestinationId = navController.currentDestination?.id
    val fallbackRoute = when (origin) {
        LivePlaybackOrigin.Sports -> "sports"
        LivePlaybackOrigin.TvGuide -> "tv-guide"
        LivePlaybackOrigin.Live -> "live"
    }
    navController.navigate(fallbackRoute) {
        currentDestinationId?.let { destinationId ->
            popUpTo(destinationId) { inclusive = true }
        }
        launchSingleTop = true
    }
}

internal fun navigateHomeAsRoot(navController: NavHostController) {
    navController.navigate("home") {
        // Bootstrap has already been popped when onboarding completes. The graph remains.
        popUpTo(navController.graph.id)
        launchSingleTop = true
    }
}

internal fun accountBlockedMessage(status: String?, expiryEpochMs: Long?, nowEpochMs: Long): String? {
    val normalized = status?.trim()?.lowercase().orEmpty()
    return when {
        expiryEpochMs != null && expiryEpochMs > 0L && expiryEpochMs <= nowEpochMs || "expired" in normalized ->
            "Your account has expired. Please renew your subscription or sign in with another account."
        "disabled" in normalized ->
            "Your account is disabled. Please contact your provider or sign in with another account."
        "revoked" in normalized || "banned" in normalized ->
            "Your account access has been revoked. Please contact your provider or sign in with another account."
        else -> null
    }
}

@Composable
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
fun WatchioNativeApp(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
    openSportsRequest: String? = null,
    onSportsRequestConsumed: () -> Unit = {},
) {
    val backupRecoveryStatus by container.backupRepository.recoveryStatus.collectAsStateWithLifecycle()
    val activeAppearance = loadedAppearance(container.settingsRepository.activeAppearance) ?: return
    val themeOwner = LocalLifecycleOwner.current
    LaunchedEffect(themeOwner, container) {
        val schedule = container.seasonalThemes ?: return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        themeOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) delay(schedule.refresh())
        }
    }
    val themeState = remember(activeAppearance) { WatchioThemeState.fromDefinition(activeAppearance) }
    if (backupRecoveryStatus != com.iamskorpz.watchioiptv.feature.backup.BackupRecoveryStatus.READY) {
        WatchioTheme(themeState = themeState, appearance = activeAppearance) {
            Box(Modifier.fillMaxSize()) {
                WatchioAppBackground(activeAppearance, allowMotion = false)
                com.iamskorpz.watchioiptv.feature.backup.BackupRecoveryGate(backupRecoveryStatus)
            }
        }
        return
    }
    val inputMode by container.settingsRepository.inputMode.collectAsStateWithLifecycle(initialValue = InputMode.Auto)
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val selectedProviderId by container.settingsRepository.selectedProviderId.collectAsStateWithLifecycle(initialValue = null)
    val selectedExpiry by remember(selectedProviderId) {
        selectedProviderId?.let(container.settingsRepository::observeProviderExpiryEpochMs) ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val selectedAccountMetadata by remember(selectedProviderId) {
        selectedProviderId?.let(container.settingsRepository::observeXtreamAccountMetadata)
            ?: flowOf(com.iamskorpz.watchioiptv.domain.repository.XtreamAccountMetadata())
    }.collectAsStateWithLifecycle(initialValue = com.iamskorpz.watchioiptv.domain.repository.XtreamAccountMetadata())
    var accountNowEpochMs by remember(selectedProviderId, selectedExpiry) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(selectedProviderId, selectedExpiry) {
        while (selectedProviderId != null && selectedExpiry != null && accountNowEpochMs < selectedExpiry!!) {
            delay(minOf(30_000L, (selectedExpiry!! - accountNowEpochMs).coerceAtLeast(1L)))
            accountNowEpochMs = System.currentTimeMillis()
        }
    }
    val sessionBlocked = accountBlockedMessage(selectedAccountMetadata.status, selectedExpiry, accountNowEpochMs)
    LaunchedEffect(sessionBlocked, currentBackStackEntry?.destination?.route) {
        val route = currentBackStackEntry?.destination?.route.orEmpty()
        if (sessionBlocked != null && route != "bootstrap" && !route.startsWith("providers/") && route != "quick-login") {
            navController.navigate("bootstrap") {
                popUpTo(navController.graph.id)
                launchSingleTop = true
            }
        }
    }
    LaunchedEffect(container) {
        container.playbackAccountBlocked.collect {
            navController.navigate("bootstrap") {
                popUpTo(navController.graph.id)
                launchSingleTop = true
            }
        }
    }
    val context = LocalContext.current
    val detectedDeviceInput = remember(context) { context.detectDeviceInput() }
    val effectiveInputMode = if (inputMode == InputMode.Auto) detectedDeviceInput.inputMode else inputMode
    LaunchedEffect(openSportsRequest) {
        if (openSportsRequest != null) {
            navController.navigate("sports") { launchSingleTop = true }
            onSportsRequestConsumed()
        }
    }
    val announcementsViewModel: AnnouncementsViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AnnouncementsViewModel(container.announcementRepository) as T
        },
    )
    val announcementsState by announcementsViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { announcementsViewModel.refresh() }
    val updatesViewModel: UpdatesViewModel = viewModel(factory = updatesFactory(container))
    val updatesState by updatesViewModel.state.collectAsStateWithLifecycle()
    val deferredUpdateCode by updatesViewModel.deferredUpdateCode.collectAsStateWithLifecycle()
    var shownAnnouncementId by rememberSaveable { mutableStateOf<String?>(null) }
    var backgroundPlaybackHandler by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingLiveChannel by remember { mutableStateOf<LiveTvChannel?>(null) }
    val livePlaybackReturnBackGuard = remember { LivePlaybackReturnBackGuard() }
    var pendingReturnProtection by remember { mutableStateOf<LivePlaybackOrigin?>(null) }
    val playbackRouteActive = isPlaybackRouteForAutoRefreshDeferral(
        route = currentBackStackEntry?.destination?.route,
        hasPendingSportsChannel = pendingLiveChannel != null,
    )
    LaunchedEffect(playbackRouteActive) {
        container.catalogAutoRefreshScheduler.setPlaybackRouteActive(playbackRouteActive)
    }
    AppBackgroundPlaybackEffect(
        onForeground = container.catalogAutoRefreshScheduler::onAppForegrounded,
        onBackground = {
            container.catalogAutoRefreshScheduler.onAppBackgrounded()
            (backgroundPlaybackHandler ?: container.playerManager::pause).invoke()
        },
    )
    TvRootExitBackHandler(
        enabled = shouldRequireTvDoubleBackExit(
            inputMode = effectiveInputMode,
            route = currentBackStackEntry?.destination?.route,
            hasPreviousBackStackEntry = navController.previousBackStackEntry != null,
        ),
        onExit = { (context as? Activity)?.finish() },
    )
    LivePlaybackTransitionBackHandler(livePlaybackReturnBackGuard)
    LaunchedEffect(currentBackStackEntry?.destination?.route, pendingReturnProtection) {
        val origin = pendingReturnProtection ?: return@LaunchedEffect
        val restored = when (origin) {
            LivePlaybackOrigin.Sports -> currentBackStackEntry?.destination?.route == "sports"
            LivePlaybackOrigin.TvGuide -> currentBackStackEntry?.destination?.route?.startsWith("tv-guide") == true
            LivePlaybackOrigin.Live -> currentBackStackEntry?.destination?.route == "live"
        }
        if (restored) {
            livePlaybackReturnBackGuard.arm(origin)
            pendingReturnProtection = null
        }
    }
    WatchioTheme(themeState = themeState, appearance = activeAppearance) {
        Box(Modifier.fillMaxSize()) {
        val backgroundRoute = currentBackStackEntry?.destination?.route
        WatchioAppBackground(activeAppearance, home = backgroundRoute == "home", allowMotion = backgroundRoute != null &&
            !backgroundRoute.contains("/player/") && !backgroundRoute.startsWith("live/fullscreen"))
        NavHost(
            navController = navController,
            startDestination = "bootstrap",
            modifier = Modifier.testTag("watchio-nav-host"),
        ) {
            composable("bootstrap") {
                val bootstrapViewModel: BootstrapViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return BootstrapViewModel(
                                container.providerRepository,
                                container.settingsRepository,
                                detectedDeviceInput.inputMode,
                                { id -> container.xtreamRepository.validateStartupAccount(id, container.contentSync::hasCurrentCatalogue) },
                                container.offlineMovieDownloadRepository::hasPlayableDownloads,
                            ) as T
                        }
                    },
                )
                val destination by bootstrapViewModel.destination.collectAsStateWithLifecycle()
                LaunchedEffect(destination) {
                    when (destination) {
                        BootstrapDestination.Ready -> navigateHomeAsRoot(navController)
                        BootstrapDestination.DownloadsOnly -> navigateDownloadsAsRoot(navController)
                        BootstrapDestination.NeedsXtreamLogin -> navController.navigate(
                            if (BuildConfig.BUILD_TYPE == "local") "onboarding/providers" else "providers/xtream/add",
                        ) {
                            popUpTo("bootstrap") { inclusive = true }
                        }
                        is BootstrapDestination.AccountBlocked -> navController.navigate(
                            "providers/xtream/add?message=${Uri.encode((destination as BootstrapDestination.AccountBlocked).message)}",
                        ) {
                            popUpTo("bootstrap") { inclusive = true }
                        }
                        else -> Unit
                    }
                }
                when (destination) {
                    BootstrapDestination.Loading -> BootstrapLoadingScreen()
                    BootstrapDestination.NeedsDeviceMode -> DeviceModeScreen(
                        detection = detectedDeviceInput,
                        onAutomatic = bootstrapViewModel::chooseAutomatic,
                        onMobile = bootstrapViewModel::chooseMobile,
                        onTv = bootstrapViewModel::chooseTv,
                    )
                    is BootstrapDestination.AccountBlocked -> BootstrapLoadingScreen()
                    is BootstrapDestination.ConnectionRequired -> AccountAccessScreen(
                        message = (destination as BootstrapDestination.ConnectionRequired).message,
                        primaryLabel = "Retry",
                        onPrimary = bootstrapViewModel::retry,
                        onDownloads = if ((destination as BootstrapDestination.ConnectionRequired).offerDownloads) {
                            { navController.navigate("downloads?offlineOnly=true&verifiedOnly=true") { launchSingleTop = true } }
                        } else null,
                        secondaryLabel = "Sign In Another Account",
                        onSecondary = {
                            navController.navigate("providers/xtream/add") {
                                popUpTo("bootstrap") { inclusive = true }
                            }
                        },
                    )
                    BootstrapDestination.NeedsXtreamLogin,
                    BootstrapDestination.DownloadsOnly,
                    BootstrapDestination.Ready -> BootstrapLoadingScreen()
                }
            }
            composable("onboarding/providers") {
                ProviderTypeSetupScreen(
                    onAddXtreamProvider = { navController.navigate("providers/xtream/add") },
                    onAddM3uUrlProvider = { navController.navigate("providers/m3u/url/add") },
                    onAddM3uFileProvider = { navController.navigate("providers/m3u/file/add") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("home") {
                val homeViewModel: HomeViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return HomeViewModel(
                                container.providerRepository,
                                container.settingsRepository,
                                container.xtreamRepository,
                                container.m3uRepository,
                                container.endpointManager,
                                container.catalogRefreshCoordinator,
                            ) as T
                        }
                    },
                )
                val state by homeViewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.providersLoaded, state.providerId, state.liveCount, state.movieCount, state.seriesCount) {
                    if (state.providersLoaded && state.providerId != null) QuickLoginBootstrapTrace.finishUiReady()
                }
                val selected = state.providerId
                var attempt by remember(selected) { mutableStateOf(0) }
                var preparation by remember(selected, attempt) { mutableStateOf(Preparation()) }
                var retryGuide by remember(selected) { mutableStateOf(false) }
                LaunchedEffect(state.providersLoaded, state.providerType, selected, attempt) {
                    if (state.providersLoaded && state.providerType == ProviderType.Xtream && selected != null) {
                        observePreparationWait(onWait = { late ->
                            android.util.Log.i("WatchioPrep", "waiting stage=${preparation.stage} overdue=$late")
                        }) {
                            container.contentSync.prepare(selected, retryGuide = retryGuide) { preparation = it }
                        }
                    }
                }
                LaunchedEffect(selected, preparation.ready, state.providersLoaded, state.providerType) {
                    if (state.providersLoaded && state.providerType == ProviderType.Xtream && selected != null &&
                        preparation.ready) container.catalogAutoRefreshScheduler.onHomeReady(selected)
                }
                LaunchedEffect(state.providersLoaded, state.providerType) {
                    if (state.providersLoaded && state.providerType != ProviderType.Xtream) {
                        navController.navigate("providers/xtream/add") {
                            popUpTo("home") { inclusive = true }
                        }
                    }
                }
                if (!state.providersLoaded || state.providerType != ProviderType.Xtream || selected == null) {
                    BootstrapLoadingScreen()
                } else if (!preparation.ready) {
                    ContentPreparationScreen(
                        preparation,
                        retry = { retryGuide = preparation.guideUnavailable; attempt++ },
                    )
                } else HomeScreen(
                    providerSummary = state.providerSummary,
                    activeServerLabel = state.activeServerLabel,
                    activeServerOnline = state.activeServerOnline,
                    activeServerStatus = state.activeServerStatus,
                    providerCount = state.providerCount,
                    liveCount = state.liveCount,
                    movieCount = state.movieCount,
                    seriesCount = state.seriesCount,
                    liveRefreshAtEpochMs = state.liveRefreshAtEpochMs,
                    moviesRefreshAtEpochMs = state.moviesRefreshAtEpochMs,
                    seriesRefreshAtEpochMs = state.seriesRefreshAtEpochMs,
                    providerExpiryEpochMs = state.providerExpiryEpochMs,
                    liveRefreshing = state.liveRefreshing,
                    moviesRefreshing = state.moviesRefreshing,
                    seriesRefreshing = state.seriesRefreshing,
                    liveRefreshProgress = state.liveRefreshProgress,
                    moviesRefreshProgress = state.moviesRefreshProgress,
                    seriesRefreshProgress = state.seriesRefreshProgress,
                    refreshMessage = state.refreshMessage,
                    onAddXtreamProvider = { navController.navigate("providers/xtream/add") },
                    onAddM3uUrlProvider = { navController.navigate("providers/m3u/url/add") },
                    onAddM3uFileProvider = { navController.navigate("providers/m3u/file/add") },
                    onProviders = { navController.navigate("providers/home") },
                    onSettings = { navController.navigate("settings") },
                    onLiveTv = {
                        navController.navigate("live")
                    },
                    onTvGuide = { navController.navigate("epg-categories") },
                    onMovies = { navController.navigate("movies") },
                    onSeries = { navController.navigate("series") },
                    onDownloads = { navController.navigate("downloads") },
                    onSearch = { navController.navigate("search") },
                    onSports = { navController.navigate("sports") },
                    onAnnouncements = { navController.navigate("announcements") },
                    announcementUnreadCount = announcementsState.snapshot.unreadCount,
                    onRefreshLive = homeViewModel::refreshLive,
                    onRefreshMovies = homeViewModel::refreshMovies,
                    onRefreshSeries = homeViewModel::refreshSeries,
                )
            }
            composable("sports") {
                val sportsViewModel: SportsViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T = SportsViewModel(container.sportsRepository, container.sportsReminderRepository) as T
                    },
                )
                val sportsState by sportsViewModel.state.collectAsStateWithLifecycle()
                DisposableEffect(sportsViewModel) {
                    sportsViewModel.enter()
                    onDispose { sportsViewModel.leave() }
                }
                SportsScreen(
                    state = sportsState,
                    onPreviousDay = sportsViewModel::previousDay,
                    onToday = sportsViewModel::today,
                    onNextDay = sportsViewModel::nextDay,
                    onRetry = sportsViewModel::retry,
                    onWatch = sportsViewModel::watch,
                    onCloseCandidates = sportsViewModel::closeCandidates,
                    onPlay = { channel ->
                        sportsViewModel.closeCandidates()
                        pendingLiveChannel = channel
                        navController.navigate("live")
                    },
                    onConfigureApiKey = { navController.navigate("settings/football-data") },
                    onGetFreeApiKey = { openExternalUrl(context, FOOTBALL_DATA_REGISTRATION_URL) },
                    onBack = {
                        val returningFromPlayback = isLivePlaybackReturnTransition(
                            origin = LivePlaybackOrigin.Sports,
                            currentRoute = navController.currentDestination?.route,
                            visibleRoutes = navController.visibleEntries.value.map { it.destination.route },
                        )
                        if (!returningFromPlayback && !livePlaybackReturnBackGuard.consumeIfProtected(LivePlaybackOrigin.Sports)) {
                            navController.popBackStack()
                        }
                    },
                    onSelectDate = sportsViewModel::chooseDate,
                    onToggleReminder = sportsViewModel::toggleReminder,
                    onDismissAlert = sportsViewModel::dismissMatchAlert,
                    onWatchAlert = sportsViewModel::watchMatchAlert,
                    onRefresh = sportsViewModel::refreshSelectedDate,
                )
            }
            composable("announcements") {
                LaunchedEffect(Unit) { announcementsViewModel.refresh() }
                AnnouncementsScreen(
                    state = announcementsState,
                    onBack = { navController.popBackStack() },
                    onRefresh = announcementsViewModel::refresh,
                    onOpen = announcementsViewModel::open,
                    onCloseDetails = announcementsViewModel::closeDetails,
                    onMarkAllRead = announcementsViewModel::markAllRead,
                    onMailboxChange = announcementsViewModel::showMailbox,
                    onArchive = announcementsViewModel::archive,
                    onRestore = announcementsViewModel::restore,
                    onAction = { action ->
                        when (action) {
                            is AnnouncementAction.OpenUpdater -> navController.navigate("settings/updates")
                            is AnnouncementAction.OpenScreen -> navController.navigate(action.screen.route) { launchSingleTop = true }
                            is AnnouncementAction.OpenUrl -> runCatching {
                                val uri = action.url.toUri()
                                require(uri.scheme == "https")
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            }
                        }
                    },
                )
            }
            composable("providers") {
                val providersViewModel: ProviderManagementViewModel = viewModel(factory = providersFactory(container))
                val state by providersViewModel.state.collectAsStateWithLifecycle()
                ProviderRemovalNavigation(providersViewModel, navController)
                ProviderManagementScreen(
                    state = state,
                    onSelect = providersViewModel::select,
                    onRefresh = providersViewModel::refresh,
                    onDelete = providersViewModel::delete,
                    onAddXtreamProvider = { navController.navigate("providers/xtream/add") },
                    onAddM3uUrlProvider = { navController.navigate("providers/m3u/url/add") },
                    onAddM3uFileProvider = { navController.navigate("providers/m3u/file/add") },
                    onBack = {
                        if (state.providers.isNotEmpty()) {
                            navController.navigate("home") {
                                popUpTo(navController.graph.id)
                                launchSingleTop = true
                            }
                        } else {
                            navController.popBackStack()
                        }
                    },
                )
            }
            composable("providers/home") {
                val providersViewModel: ProviderManagementViewModel = viewModel(factory = providersFactory(container))
                val state by providersViewModel.state.collectAsStateWithLifecycle()
                ProviderRemovalNavigation(providersViewModel, navController)
                ProviderManagementScreen(
                    state = state,
                    onSelect = providersViewModel::select,
                    onRefresh = providersViewModel::refresh,
                    onDelete = providersViewModel::delete,
                    onAddXtreamProvider = { navController.navigate("providers/xtream/add") },
                    onAddM3uUrlProvider = { navController.navigate("providers/m3u/url/add") },
                    onAddM3uFileProvider = { navController.navigate("providers/m3u/file/add") },
                    onBack = {
                        navController.navigate("home") {
                            popUpTo(navController.graph.id)
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable("providers/settings") {
                val providersViewModel: ProviderManagementViewModel = viewModel(factory = providersFactory(container))
                val state by providersViewModel.state.collectAsStateWithLifecycle()
                ProviderRemovalNavigation(providersViewModel, navController)
                ProviderManagementScreen(
                    state = state,
                    onSelect = providersViewModel::select,
                    onRefresh = providersViewModel::refresh,
                    onDelete = providersViewModel::delete,
                    onAddXtreamProvider = { navController.navigate("providers/xtream/add") },
                    onAddM3uUrlProvider = { navController.navigate("providers/m3u/url/add") },
                    onAddM3uFileProvider = { navController.navigate("providers/m3u/file/add") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("search") {
                val searchViewModel: GlobalSearchViewModel = viewModel(factory = searchFactory(container))
                val state by searchViewModel.state.collectAsStateWithLifecycle()
                GlobalSearchScreen(
                    state = state,
                    onQuery = searchViewModel::setQuery,
                    onScope = searchViewModel::setScope,
                    onResult = { result ->
                        searchViewModel.recordCurrentQuery()
                        val route = searchRoute(result.contentType, result.contentId) { id ->
                            navController.currentBackStackEntry?.savedStateHandle?.set("watchChannel", arrayOf(result.providerId.value, id))
                        }
                        navController.navigate(route)
                    },
                    onBack = { navController.popBackStack() },
                    onRecent = searchViewModel::selectRecent,
                    onSubmit = searchViewModel::recordCurrentQuery,
                    onRemoveRecent = searchViewModel::removeRecent,
                    onClearRecents = searchViewModel::clearRecents,
                )
            }
            composable("my-list") {
                val myListViewModel: MyListViewModel = viewModel(factory = myListFactory(container))
                val state by myListViewModel.state.collectAsStateWithLifecycle()
                MyListScreen(
                    state = state,
                    onContinue = { item -> navController.navigate(contentRoute(item.contentType, item.contentId)) },
                    onFavorite = { item -> navController.navigate(contentRoute(item.contentType, item.contentId)) },
                    onRemoveFavorite = myListViewModel::removeFavorite,
                    onHistory = { item -> navController.navigate(contentRoute(item.contentType, item.contentId)) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("series") {
                val seriesViewModel: SeriesViewModel = viewModel(factory = seriesFactory(container))
                val state by seriesViewModel.seriesState.collectAsStateWithLifecycle()
                SeriesScreen(
                    state = state,
                    onCategory = seriesViewModel::selectCategory,
                    onSearch = seriesViewModel::updateSearch,
                    onLoadMore = seriesViewModel::loadMore,
                    onSeries = { item ->
                        val targetEp = item.targetEpisodeId?.let { java.net.URLEncoder.encode(it, "UTF-8") }
                        if (targetEp != null) {
                            navController.navigate("series/${item.series.id}?episodeId=$targetEp")
                        } else {
                            navController.navigate("series/${item.series.id}")
                        }
                    },
                    onSearchResult = { result -> navController.navigate("series/${result.contentId}") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "series/{seriesId}?episodeId={episodeId}",
                arguments = listOf(
                    navArgument("seriesId") { type = NavType.StringType },
                    navArgument("episodeId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { backStackEntry ->
                val seriesViewModel: SeriesViewModel = viewModel(factory = seriesFactory(container))
                val seriesId = backStackEntry.arguments?.getString("seriesId").orEmpty()
                val rawEpisodeId = backStackEntry.arguments?.getString("episodeId")
                val episodeId = rawEpisodeId?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                LaunchedEffect(seriesId, episodeId) { seriesViewModel.loadDetails(seriesId, targetEpisodeId = episodeId) }
                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, seriesId) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            seriesViewModel.refreshDetails()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                val state by seriesViewModel.detailsState.collectAsStateWithLifecycle()
                val context = LocalContext.current
                SeriesDetailsScreen(
                    state = state,
                    onPlay = { resume ->
                        seriesViewModel.playTopLevel(resume)
                        navController.navigate("series/player/$seriesId")
                    },
                    onTrailer = { key -> openYoutubeTrailer(context, key) },
                    onFavorite = seriesViewModel::toggleFavorite,
                    onSeason = seriesViewModel::selectSeason,
                    onTab = seriesViewModel::selectTab,
                    onEpisode = { episode ->
                        seriesViewModel.playEpisode(episode, true)
                        navController.navigate("series/player/$seriesId")
                    },
                    onDownloadEpisode = seriesViewModel::downloadEpisode,
                    onDownloadSeason = seriesViewModel::downloadSeason,
                    onPauseDownload = seriesViewModel::pauseEpisode,
                    onResumeDownload = seriesViewModel::resumeEpisode,
                    onRetryDownload = seriesViewModel::retryEpisode,
                    onCancelDownload = seriesViewModel::cancelEpisode,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("series/player/{seriesId}") { backStackEntry ->
                val seriesBackStackEntry = remember(backStackEntry) {
                    runCatching { navController.previousBackStackEntry }.getOrNull()
                }
                val seriesViewModel: SeriesViewModel = if (seriesBackStackEntry != null) {
                    viewModel(viewModelStoreOwner = seriesBackStackEntry, factory = seriesFactory(container))
                } else {
                    viewModel(factory = seriesFactory(container))
                }
                PlaybackBackgroundHandler(
                    onBackground = seriesViewModel::pauseForBackground,
                    setHandler = { backgroundPlaybackHandler = it },
                )
                val playerState by container.playerManager.state.collectAsStateWithLifecycle()
                val playerSettings by container.settingsRepository.playerSettings.collectAsStateWithLifecycle(initialValue = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings())
                val detailsState by seriesViewModel.detailsState.collectAsStateWithLifecycle()
                val nextEpisodeState by seriesViewModel.nextEpisodeState.collectAsStateWithLifecycle()
                val episode = seriesViewModel.currentEpisode
                val contentContext = PlayerContentContext.Episode(
                    seriesTitle = detailsState.details?.title ?: "TV Show",
                    seasonNumber = episode?.seasonNumber ?: (detailsState.selectedSeasonNumber ?: 1),
                    episodeNumber = episode?.episodeNumber ?: 1,
                    episodeTitle = episode?.title ?: "Episode",
                    duration = episode?.duration,
                    posterUrl = episode?.imageUrl ?: detailsState.details?.posterUrl,
                    hasPreviousEpisode = seriesViewModel.hasPreviousEpisode(),
                    hasNextEpisode = seriesViewModel.hasNextEpisode(),
                    onPreviousEpisode = seriesViewModel::playPreviousEpisode,
                    onNextEpisode = seriesViewModel::playNextEpisode,
                    nextEpisodeState = nextEpisodeState,
                    onPlayNext = seriesViewModel::playNextEpisode,
                    onCancelNext = seriesViewModel::dismissNextEpisodeForCurrentEpisode,
                )
                WatchioFullscreenPlayerScreen(
                    playerState = playerState,
                    playerSettings = playerSettings,
                    playerManager = container.playerManager,
                    contentContext = contentContext,
                    onPlayPause = seriesViewModel::playPause,
                    onSeek = seriesViewModel::seekBy,
                    onRestart = seriesViewModel::restartPlayback,
                    onRetry = container.playerManager::retry,
                    onClose = {
                        seriesViewModel.stopPlayback()
                        navController.popBackStack()
                    },
                )
            }
            composable("movies") {
                val moviesViewModel: MoviesViewModel = viewModel(factory = moviesFactory(container))
                val state by moviesViewModel.moviesState.collectAsStateWithLifecycle()
                MoviesScreen(
                    state = state,
                    onCategory = moviesViewModel::selectCategory,
                    onCategorySearch = moviesViewModel::updateCategorySearch,
                    onSearch = moviesViewModel::updateSearch,
                    onLoadMore = moviesViewModel::loadMore,
                    onMovie = { movie -> navController.navigate("movies/${movie.id}") },
                    onSearchResult = { result -> navController.navigate("movies/${result.contentId}") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "downloads?offlineOnly={offlineOnly}&verifiedOnly={verifiedOnly}",
                arguments = listOf(
                    navArgument("offlineOnly") { type = NavType.BoolType; defaultValue = false },
                    navArgument("verifiedOnly") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { backStackEntry ->
                val offlineOnly = backStackEntry.arguments?.getBoolean("offlineOnly") == true
                val verifiedOnly = backStackEntry.arguments?.getBoolean("verifiedOnly") == true
                val downloadsViewModel: DownloadsViewModel = viewModel(factory = downloadsFactory(container, verifiedOnly))
                val state by downloadsViewModel.state.collectAsStateWithLifecycle()
                DownloadsScreen(
                    state = state,
                    onBack = {
                        if (!downloadsViewModel.navigateBack()) {
                            if (offlineOnly && !verifiedOnly) navigateLoginAsRoot(navController) else navController.popBackStack()
                        }
                    },
                    onCategory = downloadsViewModel::selectCategory,
                    onMovie = downloadsViewModel::openMovie,
                    onShow = downloadsViewModel::openShow,
                    onSeason = downloadsViewModel::openSeason,
                    onPause = downloadsViewModel::pause,
                    onResume = downloadsViewModel::resume,
                    onRetry = downloadsViewModel::retry,
                    onCancel = downloadsViewModel::cancel,
                    onDelete = downloadsViewModel::requestDelete,
                    onPlay = { downloadId -> navController.navigate("downloads/player/$downloadId") },
                    onDismissDelete = downloadsViewModel::dismissDelete,
                    onConfirmDelete = downloadsViewModel::confirmDelete,
                    onPauseSeason = downloadsViewModel::pauseSeason,
                    onResumeSeason = downloadsViewModel::resumeSeason,
                    onCancelSeason = downloadsViewModel::cancelSeason,
                    onDeleteSeason = downloadsViewModel::requestDeleteSeason,
                    onDismissSeasonDelete = downloadsViewModel::dismissDeleteSeason,
                    onConfirmSeasonDelete = downloadsViewModel::confirmDeleteSeason,
                    onDeleteShow = downloadsViewModel::requestDeleteShow,
                    onDismissShowDelete = downloadsViewModel::dismissDeleteShow,
                    onConfirmShowDelete = downloadsViewModel::confirmDeleteShow,
                    onDismissDeletionError = downloadsViewModel::dismissDeletionError,
                )
            }
            composable("downloads/player/{downloadId}") { backStackEntry ->
                val playbackViewModel: OfflinePlaybackViewModel = viewModel(factory = offlinePlaybackFactory(container))
                val downloadId = backStackEntry.arguments?.getString("downloadId").orEmpty()
                val state by playbackViewModel.state.collectAsStateWithLifecycle()
                val playerState by playbackViewModel.playerState.collectAsStateWithLifecycle()
                val playerSettings by container.settingsRepository.playerSettings.collectAsStateWithLifecycle(
                    initialValue = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                )
                LaunchedEffect(downloadId) { playbackViewModel.load(downloadId) }
                PlaybackBackgroundHandler(
                    onBackground = playbackViewModel::pauseForBackground,
                    setHandler = { backgroundPlaybackHandler = it },
                )
                if (state.errorMessage != null) {
                    com.iamskorpz.watchioiptv.ui.components.WatchioErrorState(
                        message = state.errorMessage.orEmpty(),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    WatchioFullscreenPlayerScreen(
                        playerState = playerState,
                        playerSettings = playerSettings,
                        playerManager = container.playerManager,
                        contentContext = PlayerContentContext.Movie(title = state.title),
                        onPlayPause = playbackViewModel::playPause,
                        onSeek = container.playerManager::seekBy,
                        onRestart = container.playerManager::restart,
                        onRetry = container.playerManager::retry,
                        onClose = {
                            playbackViewModel.close()
                            navController.popBackStack()
                        },
                    )
                }
            }
            composable("movies/{movieId}") { backStackEntry ->
                val moviesViewModel: MoviesViewModel = viewModel(factory = moviesFactory(container))
                val movieId = backStackEntry.arguments?.getString("movieId").orEmpty()
                LaunchedEffect(movieId) { moviesViewModel.loadDetails(movieId) }
                val state by moviesViewModel.detailsState.collectAsStateWithLifecycle()
                val context = LocalContext.current
                MovieDetailsScreen(
                    state = state,
                    onPlay = { resume ->
                        moviesViewModel.play(resume)
                        navController.navigate("movies/player/$movieId")
                    },
                    onTrailer = { key -> openYoutubeTrailer(context, key) },
                    onFavorite = moviesViewModel::toggleFavorite,
                    onDownload = moviesViewModel::downloadMovie,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("movies/player/{movieId}") { backStackEntry ->
                val moviesBackStackEntry = remember(backStackEntry) {
                    runCatching { navController.previousBackStackEntry }.getOrNull()
                }
                val moviesViewModel: MoviesViewModel = if (moviesBackStackEntry != null) {
                    viewModel(viewModelStoreOwner = moviesBackStackEntry, factory = moviesFactory(container))
                } else {
                    viewModel(factory = moviesFactory(container))
                }
                val movieId = backStackEntry.arguments?.getString("movieId").orEmpty()
                LaunchedEffect(movieId) { moviesViewModel.loadDetails(movieId) }
                PlaybackBackgroundHandler(
                    onBackground = moviesViewModel::pauseForBackground,
                    setHandler = { backgroundPlaybackHandler = it },
                )
                val playerState by container.playerManager.state.collectAsStateWithLifecycle()
                val playerSettings by container.settingsRepository.playerSettings.collectAsStateWithLifecycle(initialValue = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings())
                val detailsState by moviesViewModel.detailsState.collectAsStateWithLifecycle()
                val movie = detailsState.details?.movie
                val contentContext = PlayerContentContext.Movie(
                    title = detailsState.details?.title ?: movie?.name ?: "Movie",
                    year = detailsState.details?.releaseDate ?: movie?.rating,
                    rating = detailsState.details?.rating ?: movie?.rating,
                    runtime = detailsState.details?.runtime,
                    genre = detailsState.details?.genre ?: movie?.genre,
                    posterUrl = detailsState.details?.posterUrl ?: movie?.posterUrl,
                )
                WatchioFullscreenPlayerScreen(
                    playerState = playerState,
                    playerSettings = playerSettings,
                    playerManager = container.playerManager,
                    contentContext = contentContext,
                    onPlayPause = moviesViewModel::playPause,
                    onSeek = moviesViewModel::seekBy,
                    onRestart = moviesViewModel::restartPlayback,
                    onRetry = container.playerManager::retry,
                    onClose = {
                        moviesViewModel.stopPlayback()
                        navController.popBackStack()
                    },
                )
            }
            composable("live") { liveEntry ->
                val returningFromPlayer = remember(liveEntry) {
                    liveEntry.savedStateHandle.remove<Boolean>("restoreLiveRow") == true
                }
                val requestedChannel = pendingLiveChannel
                val searchChannel = remember(liveEntry) {
                    navController.previousBackStackEntry?.savedStateHandle?.remove<Array<String>>("watchChannel")
                }
                val liveViewModel: LiveTvViewModel = viewModel(factory = liveTvFactory(container, requestedChannel, searchChannel))
                val state by liveViewModel.combinedState.collectAsStateWithLifecycle()
                LaunchedEffect(requestedChannel, state.first.selectedChannel, state.second) {
                    if (
                        requestedChannel != null &&
                        state.first.selectedChannel?.providerId == requestedChannel.providerId &&
                        state.first.selectedChannel?.id == requestedChannel.id &&
                        state.second !is com.iamskorpz.watchioiptv.core.player.WatchioPlayerState.Idle
                    ) {
                        pendingLiveChannel = null
                        navController.navigate("live/fullscreen?origin=sports")
                    }
                }
                PlaybackBackgroundHandler(
                    onBackground = liveViewModel::pauseForBackground,
                    setHandler = { backgroundPlaybackHandler = it },
                )
                LiveTvScreen(
                    returningFromPlayer = returningFromPlayer,
                    uiState = state.first,
                    playerState = state.second,
                    playerManager = container.playerManager,
                    onCategory = liveViewModel::selectCategory,
                    onCategorySearch = liveViewModel::updateCategorySearch,
                    onLiveSearch = liveViewModel::updateLiveSearch,
                    onSearchChannel = liveViewModel::selectChannelById,
                    onChannel = liveViewModel::selectChannel,
                    onChannelBrowsed = liveViewModel::browseChannel,
                    onFavorite = liveViewModel::toggleFavorite,
                    onRetry = liveViewModel::retry,
                    onRefreshEpg = liveViewModel::refreshEpg,
                    onFullscreen = {
                        liveEntry.savedStateHandle["restoreLiveRow"] = true
                        navController.navigate("live/fullscreen?origin=live")
                    },
                    onBack = {
                        val returnOrigin = if (requestedChannel != null) {
                            LivePlaybackOrigin.Sports
                        } else {
                            LivePlaybackOrigin.Live
                        }
                        if (!livePlaybackReturnBackGuard.consumeIfProtected(returnOrigin)) {
                            if (returnOrigin == LivePlaybackOrigin.Sports) {
                                pendingReturnProtection = returnOrigin
                                pendingLiveChannel = null
                            }
                            liveViewModel.leaveLiveTv()
                            navController.popBackStack()
                        }
                    },
                )
            }
            composable(
                route = "live/fullscreen?origin={origin}",
                arguments = listOf(navArgument("origin") { type = NavType.StringType; defaultValue = "live" }),
            ) { backStackEntry ->
                val playbackOrigin = livePlaybackOrigin(backStackEntry.arguments?.getString("origin"))
                val closeGuard = remember(backStackEntry.id) { LivePlaybackCloseGuard() }
                val playerState by container.playerManager.state.collectAsStateWithLifecycle()
                val playerSettings by container.settingsRepository.playerSettings.collectAsStateWithLifecycle(initialValue = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings())
                // Guide already owns the shared stream. Creating LiveTvViewModel here
                // would autoplay the remembered Live TV channel over the preview.
                val onPlayPause: () -> Unit
                val contentContext = if (playbackOrigin == LivePlaybackOrigin.TvGuide) {
                    val guideEntry = remember(backStackEntry) {
                        navController.previousBackStackEntry?.takeIf {
                            it.destination.route == "tv-guide?categoryId={categoryId}"
                        }
                    }
                    if (guideEntry == null) {
                        LaunchedEffect(backStackEntry) { closeLiveFullscreen(navController, playbackOrigin) }
                        return@composable
                    }
                    val guide: TvGuideViewModel = viewModel(
                        viewModelStoreOwner = guideEntry,
                        factory = tvGuideFactory(container, guideEntry.arguments?.getString("categoryId")),
                    )
                    val state by guide.state.collectAsStateWithLifecycle()
                    // Process recreation can restore the route without a player session.
                    if (state.previewChannelId == null) {
                        LaunchedEffect(backStackEntry) { closeLiveFullscreen(navController, playbackOrigin) }
                        return@composable
                    }
                    PlaybackBackgroundHandler(
                        onBackground = guide::leaveGuide,
                        setHandler = { backgroundPlaybackHandler = it },
                    )
                    onPlayPause = {
                        if (container.playerManager.state.value is com.iamskorpz.watchioiptv.core.player.WatchioPlayerState.Playing) {
                            container.playerManager.pause()
                        } else container.playerManager.play()
                    }
                    guideFullscreenContext(state, guide::previewChannel, { navController.popBackStack() }, LocalGeneral.current.clockPattern)
                } else {
                    val liveBackStackEntry = remember(backStackEntry) {
                        runCatching { navController.getBackStackEntry("live") }.getOrNull()
                            ?: runCatching { navController.previousBackStackEntry }.getOrNull()
                    }
                    val liveViewModel: LiveTvViewModel = if (liveBackStackEntry != null) {
                        viewModel(viewModelStoreOwner = liveBackStackEntry, factory = liveTvFactory(container))
                    } else {
                        viewModel(factory = liveTvFactory(container))
                    }
                    val liveState by liveViewModel.uiState.collectAsStateWithLifecycle()
                    PlaybackBackgroundHandler(
                        onBackground = liveViewModel::pauseForBackground,
                        setHandler = { backgroundPlaybackHandler = it },
                    )
                    val selected = liveState.playingChannel
                    val nowNext = liveState.playingProgramme
                    onPlayPause = liveViewModel::playPause
                    PlayerContentContext.Live(
                        channelName = selected?.name ?: "Live TV",
                        channelLogoUrl = selected?.logoUrl,
                        programmeTitle = nowNext.currentTitle ?: "Live Broadcast",
                        programmeStartTime = formatEpochToTime(nowNext.currentStartEpochMs, LocalGeneral.current.clockPattern),
                        programmeEndTime = formatEpochToTime(nowNext.currentEndEpochMs, LocalGeneral.current.clockPattern),
                        programmeProgress = nowNext.progress,
                        hasPreviousChannel = liveViewModel.hasPreviousChannel(),
                        hasNextChannel = liveViewModel.hasNextChannel(),
                        onChannelsClick = { navController.popBackStack() },
                        onPreviousChannel = liveViewModel::selectPreviousChannel,
                        onNextChannel = liveViewModel::selectNextChannel,
                    )
                }
                WatchioFullscreenPlayerScreen(
                    playerState = playerState,
                    playerSettings = playerSettings,
                    playerManager = container.playerManager,
                    contentContext = contentContext,
                    onPlayPause = onPlayPause,
                    onSeek = { delta -> container.playerManager.seekBy(delta) },
                    onRestart = container.playerManager::restart,
                    onRetry = container.playerManager::retry,
                    onClose = {
                        closeGuard.close {
                            pendingReturnProtection = playbackOrigin
                            closeLiveFullscreen(navController, playbackOrigin)
                        }
                    },
                )
            }
            composable("epg-categories") {
                val categoriesViewModel: EpgCategoriesViewModel = viewModel(factory = epgCategoriesFactory(container))
                val state by categoriesViewModel.state.collectAsStateWithLifecycle()
                EpgCategoriesScreen(
                    state = state,
                    onCategory = { category -> navController.navigate("tv-guide?categoryId=${Uri.encode(category.id)}") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "tv-guide?categoryId={categoryId}",
                arguments = listOf(navArgument("categoryId") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { backStackEntry ->
                val initialCategoryId = backStackEntry.arguments?.getString("categoryId")
                val guideViewModel: TvGuideViewModel = viewModel(factory = tvGuideFactory(container, initialCategoryId))
                val returningChannel = remember(backStackEntry) {
                    backStackEntry.savedStateHandle.remove<String>("guideReturnChannel")
                }
                val state by guideViewModel.state.collectAsStateWithLifecycle()
                val playerState by container.playerManager.state.collectAsStateWithLifecycle()
                TvGuideScreen(
                    state = state,
                    playerManager = container.playerManager,
                    playerState = playerState,
                    onJumpToNow = guideViewModel::jumpToNow,
                    onDay = guideViewModel::selectDay,
                    onCategory = guideViewModel::selectCategory,
                    onRefresh = guideViewModel::refreshEpg,
                    onPreviewChannel = guideViewModel::previewChannel,
                    onChannel = guideViewModel::selectChannel,
                    returningChannel = returningChannel,
                    onProgrammeFocused = guideViewModel::focusProgramme,
                    onProgramme = guideViewModel::selectProgramme,
                    onWatchLive = { channel, programme ->
                        guideViewModel.playProgramme(channel, programme) {
                            backStackEntry.savedStateHandle["guideReturnChannel"] = channel.channelId
                            navController.navigate("live/fullscreen?origin=tv-guide")
                        }
                    },
                    onPlayLive = {
                        guideViewModel.playLive {
                            backStackEntry.savedStateHandle["guideReturnChannel"] = state.selectedChannelId
                            navController.navigate("live/fullscreen?origin=tv-guide")
                        }
                    },
                    onCloseDetails = guideViewModel::closeDetails,
                    onBack = {
                        if (!livePlaybackReturnBackGuard.consumeIfProtected(LivePlaybackOrigin.TvGuide)) {
                            guideViewModel.leaveGuide()
                            navController.popBackStack()
                        }
                    },
                )
            }
            composable(
                route = "providers/xtream/add?message={message}",
                arguments = listOf(navArgument("message") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { backStackEntry ->
                val providerViewModel: XtreamProviderViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return XtreamProviderViewModel(
                                container.xtreamRepository,
                                initialErrorMessage = backStackEntry.arguments?.getString("message"),
                                initialProviderName = BuildConfig.FAILOVER_TEST_PROVIDER_NAME,
                                initialUsername = BuildConfig.FAILOVER_TEST_USERNAME,
                                initialPassword = BuildConfig.FAILOVER_TEST_PASSWORD,
                            ) as T
                        }
                    },
                )
                val state by providerViewModel.state.collectAsStateWithLifecycle()
                XtreamProviderScreen(
                    state = state,
                    onProviderName = providerViewModel::updateProviderName,
                    onUsername = providerViewModel::updateUsername,
                    onPassword = providerViewModel::updatePassword,
                    onConnect = {
                        providerViewModel.connect {
                            navigateHomeAsRoot(navController)
                        }
                    },
                    onQuickLogin = { navController.navigate("quick-login") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("quick-login") {
                val quickLoginViewModel: QuickLoginViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return QuickLoginViewModel(
                                providerRepository = container.providerRepository,
                                settingsRepository = container.settingsRepository,
                                credentialStore = container.providerCredentialStore,
                                xtreamRepository = container.xtreamRepository,
                            ) as T
                        }
                    },
                )
                val state by quickLoginViewModel.state.collectAsStateWithLifecycle()
                QuickLoginScreen(
                    state = state,
                    onStartTvPairing = quickLoginViewModel::startTvPairing,
                    onScannedCode = quickLoginViewModel::sendScannedCode,
                    onScannerCancelled = quickLoginViewModel::onScannerCancelled,
                    onScannerFailed = quickLoginViewModel::onScannerFailed,
                    onBack = { navController.popBackStack() },
                    onComplete = {
                        navigateHomeAsRoot(navController)
                    },
                )
            }
            composable("providers/m3u/url/add") {
                val providerViewModel: M3uProviderViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return M3uProviderViewModel(container.m3uRepository) as T
                        }
                    },
                )
                val state by providerViewModel.state.collectAsStateWithLifecycle()
                M3uUrlProviderScreen(
                    state = state,
                    onProviderName = providerViewModel::updateProviderName,
                    onPlaylistUrl = providerViewModel::updatePlaylistUrl,
                    onUserAgent = providerViewModel::updateUserAgent,
                    onConnect = {
                        providerViewModel.connectUrl {
                            navigateHomeAsRoot(navController)
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("providers/m3u/file/add") {
                val providerViewModel: M3uProviderViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return M3uProviderViewModel(container.m3uRepository) as T
                        }
                    },
                )
                val state by providerViewModel.state.collectAsStateWithLifecycle()
                M3uFileProviderScreen(
                    state = state,
                    onProviderName = providerViewModel::updateProviderName,
                    onFileUri = providerViewModel::updateFileUri,
                    onConnect = {
                        providerViewModel.connectFile {
                            navigateHomeAsRoot(navController)
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("settings") {
                SettingsRootScreen(
                    onGeneral = { navController.navigate("settings/general") },
                    onTime = { navController.navigate("settings/time") },
                    onProviderManagement = { navController.navigate("providers/settings") },
                    onAccount = { navController.navigate("settings/account") },
                    onQuickLogin = { navController.navigate("quick-login") },
                    onPlayer = { navController.navigate("settings/player") },
                    onEpg = { navController.navigate("settings/epg") },
                    onContent = { navController.navigate("settings/content") },
                    onFootballData = { navController.navigate("settings/football-data") },
                    onParental = { navController.navigate("settings/parental") },
                    onStreamFormat = { navController.navigate("settings/stream-format") },
                    onInputMode = { navController.navigate("settings/input-mode") },
                    onAppearance = { navController.navigate("settings/appearance") },
                    onBackup = { navController.navigate("settings/backup") },
                    onUpdates = { navController.navigate("settings/updates") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("settings/general") {
                val vm: SettingsViewModel = viewModel(factory = settingsFactory(container))
                val state by vm.state.collectAsStateWithLifecycle()
                SettingsDetailScreen("General Settings", onBack = { navController.popBackStack() }) {
                    GeneralSettingsContent(state.playerSettings.autoPlayNextEpisode, vm)
                }
            }
            composable("settings/time") {
                val vm: SettingsViewModel = viewModel(factory = settingsFactory(container))
                SettingsDetailScreen("Time Format", onBack = { navController.popBackStack() }) {
                    val twelve = LocalGeneral.current.twelveHour
                    listOf(false, true).forEach { option ->
                        SettingsRow(if (option) "12-hour" else "24-hour", WatchioIconKind.Guide,
                            Modifier.testTag(if (option) "time-12" else "time-24"),
                            subtitle = if (option) "8:30 PM" else "20:30", chosen = twelve == option,
                            onClick = { vm.updateGeneral { it.copy(twelveHour = option) } })
                    }
                }
            }
            composable("settings/account") {
                val accountViewModel: AccountInformationViewModel = viewModel(factory = accountInformationFactory(container))
                val state by accountViewModel.state.collectAsStateWithLifecycle()
                SettingsDetailScreen("Account Information", onBack = { navController.popBackStack() }) {
                    AccountInformationContent(state = state)
                }
            }
            composable("settings/player") {
                val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory(container))
                val state by settingsViewModel.state.collectAsStateWithLifecycle()
                SettingsDetailScreen("Player Settings", onBack = { navController.popBackStack() }) {
                    PlayerSettingsContent(
                        state = state,
                        onAutoResume = settingsViewModel::setAutoResume,
                        onAutoPlayLive = settingsViewModel::setAutoPlayLiveChannel,
                        onRememberLastLive = settingsViewModel::setRememberLastLiveChannel,
                        onShowControls = settingsViewModel::setShowPlayerControls,
                        onAutoHideDelay = settingsViewModel::setControlAutoHideDelay,
                        onAutoRetry = settingsViewModel::setAutoRetryStreams,
                        onRetryAttempts = settingsViewModel::setRetryAttempts,
                        onVideoScaling = settingsViewModel::setVideoScalingMode,
                    )
                }
            }
            composable("settings/parental") {
                SettingsPlaceholderScreen("Parental Controls", "Parental controls are not configured yet.", onBack = { navController.popBackStack() })
            }
            composable("settings/backup") {
                val backupViewModel: com.iamskorpz.watchioiptv.feature.backup.BackupRestoreViewModel = viewModel(
                    factory = com.iamskorpz.watchioiptv.feature.backup.backupRestoreFactory(
                        container.backupRepository,
                        container.managedBackupStore,
                    ),
                )
                SettingsDetailScreen("Backup & Restore", onBack = { navController.popBackStack() }) {
                    com.iamskorpz.watchioiptv.feature.backup.BackupRestoreScreen(backupViewModel)
                }
            }
            composable("settings/updates") {
                UpdatesScreen(
                    state = updatesState,
                    channelDisplayName = BuildConfig.UPDATE_CHANNEL_DISPLAY_NAME,
                    onBack = { navController.popBackStack() },
                    onCheck = updatesViewModel::checkForUpdates,
                    onDownload = updatesViewModel::downloadUpdate,
                    onPermissionRequired = updatesViewModel::installPermissionRequired,
                )
            }
            composable("settings/appearance") {
                val appearanceViewModel: AppearanceViewModel = viewModel(factory = appearanceFactory(container))
                val state by appearanceViewModel.state.collectAsStateWithLifecycle()
                AppearanceScreen(
                    library = state,
                    onBack = { navController.popBackStack() },
                    onSelect = appearanceViewModel::select,
                )
            }
            composable("settings/input-mode") {
                val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory(container))
                val state by settingsViewModel.state.collectAsStateWithLifecycle()
                SettingsDetailScreen("Input Mode", onBack = { navController.popBackStack() }) {
                    InputModeSettingsContent(state = state, onInputMode = settingsViewModel::setInputMode)
                }
            }
            composable("settings/stream-format") {
                val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory(container))
                val state by settingsViewModel.state.collectAsStateWithLifecycle()
                SettingsDetailScreen("Stream Format", onBack = { navController.popBackStack() }) {
                    StreamFormatSettingsContent(state = state, onStreamFormat = settingsViewModel::setStreamFormat)
                }
            }
            composable("settings/content") {
                SettingsDetailScreen("Content Updates", onBack = { navController.popBackStack() }) {
                    ContentUpdateOptions(container)
                }
            }
            composable("settings/epg") {
                val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory(container))
                val state by settingsViewModel.state.collectAsStateWithLifecycle()
                SettingsDetailScreen("EPG Settings", onBack = { navController.popBackStack() }) {
                    EpgSettingsContent(
                        state = state,
                        onAutomaticContentRefresh = settingsViewModel::setAutomaticContentRefreshEnabled,
                        onEpgAutoRefresh = settingsViewModel::setEpgAutoRefreshEnabled,
                        onEpgRefreshInterval = settingsViewModel::setEpgRefreshInterval,
                        onRefreshEpgNow = settingsViewModel::refreshEpgNow,
                    )
                }
            }
            composable("settings/football-data") {
                val footballDataViewModel: FootballDataSettingsViewModel = viewModel(factory = footballDataSettingsFactory(container))
                val state by footballDataViewModel.state.collectAsStateWithLifecycle()
                val broadcastViewModel: SportsBroadcastSettingsViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T = SportsBroadcastSettingsViewModel(
                            credentialStore = container.soccersApiCredentialStore,
                            footballDataStore = container.footballDataCredentialStore,
                            apiFootballStore = container.apiFootballCredentialStore,
                            theSportsDbStore = container.theSportsDbCredentialStore,
                            settingsStore = container.sportsSettingsStore,
                            channelLoader = container.sportsRepository::activeProviderChannels,
                            connectionTester = container::testSportsSource,
                            invalidateBroadcastCache = container::invalidateSportsBroadcastCache,
                        ) as T
                    },
                )
                val broadcastState by broadcastViewModel.state.collectAsStateWithLifecycle()
                SportsSettingsScreen(
                    footballState = state,
                    sportsState = broadcastState,
                    actions = SportsSettingsActions(
                        onFootballInputChanged = footballDataViewModel::updateInput,
                        onSaveFootball = footballDataViewModel::validateAndSave,
                        onRemoveFootball = footballDataViewModel::requestRemove,
                        onCancelRemoveFootball = footballDataViewModel::cancelRemove,
                        onConfirmRemoveFootball = footballDataViewModel::confirmRemove,
                        onGetProviderKey = { source -> openExternalUrl(context, sportsProviderInfo(source).registrationUrl) },
                        onSoccersApiKeyChanged = broadcastViewModel::updateSoccersApiKey,
                        onSaveSoccers = broadcastViewModel::save,
                        onApiFootballChanged = broadcastViewModel::updateApiFootball,
                        onSaveApiFootball = broadcastViewModel::saveApiFootball,
                        onSportsDbChanged = broadcastViewModel::updateTheSportsDb,
                        onSaveSportsDb = broadcastViewModel::saveTheSportsDb,
                        onRemoveProvider = broadcastViewModel::remove,
                        onToggleProvider = broadcastViewModel::setEnabled,
                        onMoveProvider = broadcastViewModel::movePriority,
                        onTestProvider = broadcastViewModel::test,
                        onChooseCapability = broadcastViewModel::chooseCapability,
                        onRefreshMinutes = broadcastViewModel::setRefreshMinutes,
                        onMappingBroadcaster = broadcastViewModel::updateMappingBroadcaster,
                        onChannelQuery = broadcastViewModel::updateChannelQuery,
                        onAddMapping = broadcastViewModel::addMapping,
                        onRemoveMapping = broadcastViewModel::removeMapping,
                    ),
                    onBack = { navController.popBackStack() },
                )
            }
        }
        val startupNotification = if (currentBackStackEntry?.destination?.route == "home") resolveStartupNotification(
            updateStatus = updatesState.status,
            manifest = updatesState.manifest,
            deferredUpdateCode = deferredUpdateCode,
            snapshot = announcementsState.snapshot,
            shownAnnouncementId = shownAnnouncementId,
            updaterScreenOpen = false,
        ) else null
        when (startupNotification) {
            is StartupNotification.Update -> StartupUpdateModal(
                manifest = startupNotification.manifest,
                onLater = updatesViewModel::deferOptionalUpdateForSession,
                onUpdate = {
                    updatesViewModel.deferOptionalUpdateForSession()
                    navController.navigate("settings/updates") { launchSingleTop = true }
                },
            )
            is StartupNotification.RemoteAnnouncement -> {
                val announcement = startupNotification.announcement
                StartupAnnouncementModal(
                    announcement = announcement,
                    onDismiss = {
                        shownAnnouncementId = announcement.id
                        announcementsViewModel.dismiss(announcement.id)
                    },
                )
            }
            null -> Unit
        }
        }
}
}

@Composable
private fun AppBackgroundPlaybackEffect(
    onForeground: () -> Unit = {},
    onBackground: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, onForeground, onBackground) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onForeground()
                Lifecycle.Event.ON_STOP -> onBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun PlaybackBackgroundHandler(
    onBackground: () -> Unit,
    setHandler: ((() -> Unit)?) -> Unit,
) {
    DisposableEffect(onBackground) {
        setHandler(onBackground)
        onDispose { setHandler(null) }
    }
}

@Composable
private fun BootstrapLoadingScreen() {
    val colors = LocalWatchioColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(watchioScreenBackgroundColor())
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Loading Watchio",
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator(color = colors.focusGlow)
    }
}

@Composable
private fun AccountAccessScreen(
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onDownloads: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val colors = LocalWatchioColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(watchioScreenBackgroundColor())
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Account Check", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(message, color = colors.textSecondary)
        Spacer(Modifier.height(24.dp))
        WatchioButton(primaryLabel, onPrimary, modifier = Modifier.testTag("account-access-primary"))
        if (onDownloads != null) {
            Spacer(Modifier.height(12.dp))
            WatchioButton("Watch downloads offline", onDownloads, modifier = Modifier.testTag("account-access-downloads"))
        }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(12.dp))
            WatchioButton(
                secondaryLabel,
                onSecondary,
                variant = WatchioButtonVariant.Secondary,
                modifier = Modifier.testTag("account-access-secondary"),
            )
        }
    }
}

@Composable
internal fun DeviceModeScreen(
    detection: DeviceInputDetection,
    onAutomatic: () -> Unit,
    onMobile: () -> Unit,
    onTv: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val mobileFocus = remember { FocusRequester() }
    val tvFocus = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    LaunchedEffect(detection.inputMode, inputModeManager.inputMode) {
        if (inputModeManager.inputMode == ComposeInputMode.Keyboard) {
            if (detection.inputMode == InputMode.Touch) mobileFocus.requestFocus() else tvFocus.requestFocus()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(watchioScreenBackgroundColor())
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("How will you use Watchio?", color = colors.textPrimary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(spacing.sm))
            Text("Detected: ${detection.label()}", color = colors.textSecondary)
            Spacer(Modifier.height(spacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                WatchioFocusableCard(
                    title = if (detection.inputMode == InputMode.Touch) "MOBILE / TOUCH\nDetected • Phones & Tablets" else "MOBILE / TOUCH\nPhones & Tablets",
                    accent = if (detection.inputMode == InputMode.Touch) colors.focusGlow else colors.liveTvAccent,
                    modifier = Modifier
                        .width(300.dp)
                        .height(180.dp)
                        .focusRequester(mobileFocus)
                        .focusProperties { right = tvFocus }
                        .testTag("device-mode-mobile"),
                    onClick = if (detection.inputMode == InputMode.Touch) onAutomatic else onMobile,
                )
                WatchioFocusableCard(
                    title = if (detection.inputMode == InputMode.TvRemote) "TV / REMOTE\nDetected • Android TV, Fire TV & Remote" else "TV / REMOTE\nAndroid TV, Fire TV & Remote",
                    accent = if (detection.inputMode == InputMode.TvRemote) colors.focusGlow else colors.seriesAccent,
                    modifier = Modifier
                        .width(340.dp)
                        .height(180.dp)
                        .focusRequester(tvFocus)
                        .focusProperties { left = mobileFocus }
                        .testTag("device-mode-tv"),
                    onClick = if (detection.inputMode == InputMode.TvRemote) onAutomatic else onTv,
                )
            }
        }
    }
}

@Composable
private fun ProviderTypeSetupScreen(
    onAddXtreamProvider: () -> Unit,
    onAddM3uUrlProvider: () -> Unit,
    onAddM3uFileProvider: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    Column(
        modifier = Modifier.fillMaxSize().background(watchioScreenBackgroundColor()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ADD PLAYLIST", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(spacing.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            WatchioFocusableCard("XTREAM CODES", modifier = Modifier.focusRequester(firstFocus), accent = colors.seriesAccent, onClick = onAddXtreamProvider)
            WatchioFocusableCard("M3U URL", accent = colors.liveTvAccent, onClick = onAddM3uUrlProvider)
            WatchioFocusableCard("LOCAL M3U", accent = colors.moviesAccent, onClick = onAddM3uFileProvider)
            WatchioFocusableCard("Back", accent = colors.focusGlow, onClick = onBack)
        }
    }
}

@Composable
internal fun HomeScreen(
    providerSummary: String,
    activeServerLabel: String?,
    activeServerOnline: Boolean,
    activeServerStatus: String = if (activeServerOnline) "Connected" else "Connection issue",
    providerCount: Int,
    liveCount: Int,
    movieCount: Int,
    seriesCount: Int,
    liveRefreshAtEpochMs: Long?,
    moviesRefreshAtEpochMs: Long?,
    seriesRefreshAtEpochMs: Long?,
    providerExpiryEpochMs: Long?,
    liveRefreshing: Boolean,
    moviesRefreshing: Boolean,
    seriesRefreshing: Boolean,
    liveRefreshProgress: Float?,
    moviesRefreshProgress: Float?,
    seriesRefreshProgress: Float?,
    refreshMessage: String?,
    onAddXtreamProvider: () -> Unit,
    onAddM3uUrlProvider: () -> Unit,
    onAddM3uFileProvider: () -> Unit,
    onProviders: () -> Unit,
    onSettings: () -> Unit,
    onLiveTv: () -> Unit,
    onTvGuide: () -> Unit,
    onMovies: () -> Unit,
    onSeries: () -> Unit,
    onDownloads: () -> Unit = {},
    onSearch: () -> Unit,
    onSports: () -> Unit,
    onAnnouncements: () -> Unit,
    announcementUnreadCount: Int,
    onRefreshLive: () -> Unit,
    onRefreshMovies: () -> Unit,
    onRefreshSeries: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val sizes = LocalWatchioComponentSizes.current
    val firstFocus = remember { FocusRequester() }
    val moviesFocus = remember { FocusRequester() }
    val seriesFocus = remember { FocusRequester() }
    val liveRefreshFocus = remember { FocusRequester() }
    val moviesRefreshFocus = remember { FocusRequester() }
    val seriesRefreshFocus = remember { FocusRequester() }
    val modalFocus = remember { FocusRequester() }
    val activeRefreshTitle = when {
        liveRefreshing -> "Live TV"
        moviesRefreshing -> "Movies"
        seriesRefreshing -> "Series"
        else -> null
    }
    val activeRefreshProgress = when (activeRefreshTitle) {
        "Live TV" -> liveRefreshProgress
        "Movies" -> moviesRefreshProgress
        "Series" -> seriesRefreshProgress
        else -> null
    }
    var lastRefreshTitle by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(30_000L)
        }
    }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    LaunchedEffect(activeRefreshTitle) {
        if (activeRefreshTitle != null) {
            lastRefreshTitle = activeRefreshTitle
            modalFocus.requestFocus()
        } else {
            when (lastRefreshTitle) {
                "Live TV" -> liveRefreshFocus.requestFocus()
                "Movies" -> moviesRefreshFocus.requestFocus()
                "Series" -> seriesRefreshFocus.requestFocus()
            }
            lastRefreshTitle = null
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home-screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = sizes.tvSafePadding + spacing.lg, vertical = sizes.tvSafePadding)
                .then(if (activeRefreshTitle != null) Modifier.clearAndSetSemantics { } else Modifier),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            HomeTopBar(
                now = now,
                activeServerLabel = activeServerLabel,
                activeServerOnline = activeServerOnline,
                activeServerStatus = activeServerStatus,
                onSearch = onSearch,
                onAnnouncements = onAnnouncements,
                onSettings = onSettings,
                announcementUnreadCount = announcementUnreadCount,
            )
            Spacer(Modifier.height(spacing.md))
            if (providerCount == 0) {
                NoProviderHome(
                    onProviders = onProviders,
                    onAddXtreamProvider = onAddXtreamProvider,
                    onAddM3uUrlProvider = onAddM3uUrlProvider,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                SportsTile(onSports, Modifier.fillMaxWidth().height(68.dp))
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("home-reference-grid"),
                ) {
                    val liveAction = HomeAction("LIVE TV", "Watch Live TV Channels", formatHomeUpdatedTime(liveRefreshAtEpochMs), WatchioIconKind.LiveTv, WatchioIconColors.LiveTv, onLiveTv)
                    val movieAction = HomeAction("MOVIES", "Browse a wide selection", formatHomeUpdatedTime(moviesRefreshAtEpochMs), WatchioIconKind.Movies, WatchioIconColors.Movies, onMovies)
                    val seriesAction = HomeAction("SERIES", "Discover and binge-watch", formatHomeUpdatedTime(seriesRefreshAtEpochMs), WatchioIconKind.TvShows, WatchioIconColors.TvShows, onSeries)
                    // Split the gutter so all three primary cards retain equal widths.
                    Box(Modifier.weight(1f).fillMaxHeight().padding(end = spacing.lg * 2 / 3)) {
                        HomePrimaryCard(
                            action = liveAction,
                            refreshing = liveRefreshing,
                            onRefresh = onRefreshLive,
                            cardFocusRequester = firstFocus,
                            refreshFocusRequester = liveRefreshFocus,
                            modifier = Modifier.fillMaxSize().testTag("home-live-tv"),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(2f).fillMaxHeight().padding(start = spacing.lg / 3),
                        verticalArrangement = Arrangement.spacedBy(spacing.lg),
                    ) {
                        Row(Modifier.weight(0.72f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                            HomePrimaryCard(
                                action = movieAction,
                                refreshing = moviesRefreshing,
                                onRefresh = onRefreshMovies,
                                cardFocusRequester = moviesFocus,
                                refreshFocusRequester = moviesRefreshFocus,
                                modifier = Modifier.weight(1f).fillMaxHeight().testTag("home-movies"),
                            )
                            HomePrimaryCard(
                                action = seriesAction,
                                refreshing = seriesRefreshing,
                                onRefresh = onRefreshSeries,
                                cardFocusRequester = seriesFocus,
                                refreshFocusRequester = seriesRefreshFocus,
                                modifier = Modifier.weight(1f).fillMaxHeight().testTag("home-series"),
                            )
                        }
                        Row(Modifier.weight(0.28f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                            HomeSecondaryPill(
                                action = HomeAction("TV Guide", "Now and Next", "", WatchioIconKind.Guide, WatchioIconColors.LiveTv, onTvGuide),
                                modifier = Modifier.weight(1f).fillMaxHeight().testTag("home-tv-guide"),
                            )
                            SportsTile(onSports, Modifier.weight(1f).fillMaxHeight())
                            HomeSecondaryPill(
                                action = HomeAction("Downloads", "Watch offline", "", WatchioIconKind.Downloads, WatchioIconColors.ComingSoon, onDownloads),
                                modifier = Modifier.weight(1f).fillMaxHeight().testTag("home-downloads"),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(spacing.sm))
            refreshMessage?.let { message ->
                Text(message, color = colors.textSecondary, style = LocalWatchioTypography.current.body, modifier = Modifier.testTag("home-refresh-message"))
            }
            HomeFooter(providerSummary = providerSummary, providerExpiryEpochMs = providerExpiryEpochMs)
        }
        activeRefreshTitle?.let { title ->
            HomeRefreshModal(
                title = title,
                progress = activeRefreshProgress,
                focusRequester = modalFocus,
            )
        }
    }
}

@Composable
private fun ProviderRemovalNavigation(
    viewModel: ProviderManagementViewModel,
    navController: NavHostController,
) {
    LaunchedEffect(viewModel, navController) {
        viewModel.removalOutcomes.collect { outcome ->
            when (outcome) {
                ProviderRemovalOutcome.InactiveProviderRemoved -> Unit
                is ProviderRemovalOutcome.ActiveProviderSelected -> navigateHomeAsRoot(navController)
                ProviderRemovalOutcome.DownloadsOnly -> navigateDownloadsAsRoot(navController)
                ProviderRemovalOutcome.LoginRequired -> navigateLoginAsRoot(navController)
            }
        }
    }
}

@Composable
internal fun ProviderManagementScreen(
    state: ProviderManagementUiState,
    onSelect: (com.iamskorpz.watchioiptv.core.model.ProviderId) -> Unit,
    onRefresh: (com.iamskorpz.watchioiptv.core.model.ProviderId) -> Unit,
    onDelete: (com.iamskorpz.watchioiptv.core.model.ProviderId) -> Unit,
    onAddXtreamProvider: () -> Unit,
    onAddM3uUrlProvider: () -> Unit,
    onAddM3uFileProvider: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    var pendingDelete by remember { mutableStateOf<ProviderRowUiState?>(null) }
    val firstFocus = remember { FocusRequester() }
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier.fillMaxSize().background(watchioScreenBackgroundColor()).padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        WatchioPageHeader(title = "PROVIDER MANAGEMENT", onBack = onBack, testTagPrefix = "providers")
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val compact = maxWidth < 400.dp
            val stackAddActions = maxWidth < 720.dp
            val columns = if (maxWidth < 840.dp) 1 else 2
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 1050.dp).fillMaxSize().align(Alignment.TopCenter).testTag("provider-management-content"),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Text(state.message ?: "Manage your providers", color = colors.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        SettingsHeading("SAVED PROVIDERS", WatchioIconKind.Provider)
                    }
                }
                if (state.providers.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("No providers added yet.", color = colors.textMuted)
                    }
                } else {
                    items(state.providers) { row ->
                        ProviderCard(
                            row = row,
                            selected = row.provider.id == state.selectedProviderId,
                            activeServerLabel = if (row.provider.id == state.selectedProviderId) {
                                state.serverChoices.firstOrNull { it.active }?.name
                            } else {
                                null
                            },
                            providerHealth = state.providerHealth.takeIf { row.provider.id == state.selectedProviderId },
                            refreshing = row.provider.id == state.refreshingProviderId,
                            compact = compact,
                            onSelect = { onSelect(row.provider.id) },
                            onRefresh = { onRefresh(row.provider.id) },
                            onDelete = { pendingDelete = row },
                            focusRequester = if (row == state.providers.first()) firstFocus else null,
                        )
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Spacer(Modifier.height(4.dp))
                        SettingsHeading("ADD PROVIDER", WatchioIconKind.Provider)
                        Spacer(Modifier.height(10.dp))
                        if (stackAddActions) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ProviderAddOption("Xtream", "Account login", onAddXtreamProvider, Modifier.testTag("providers-add-xtream"))
                                ProviderAddOption("M3U URL", "Playlist link", onAddM3uUrlProvider, Modifier.testTag("providers-add-m3u-url"))
                                ProviderAddOption("Local M3U", "Device file", onAddM3uFileProvider, Modifier.testTag("providers-add-m3u-file"))
                            }
                        } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ProviderAddOption("Xtream", "Account login", onAddXtreamProvider, Modifier.weight(1f).testTag("providers-add-xtream"))
                            ProviderAddOption("M3U URL", "Playlist link", onAddM3uUrlProvider, Modifier.weight(1f).testTag("providers-add-m3u-url"))
                            ProviderAddOption("Local M3U", "Device file", onAddM3uFileProvider, Modifier.weight(1f).testTag("providers-add-m3u-file"))
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { row ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("REMOVE PROVIDER?") },
            text = { Text("Remove ${row.provider.displayName}? Provider library, EPG, favorites, history, resume data, and secrets for this provider will be deleted.") },
            confirmButton = {
                TextButton(
                    modifier = Modifier.testTag("provider-remove-confirm"),
                    onClick = {
                    pendingDelete = null
                    onDelete(row.provider.id)
                    },
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProviderCard(
    row: ProviderRowUiState,
    selected: Boolean,
    activeServerLabel: String?,
    providerHealth: com.iamskorpz.watchioiptv.data.xtream.ProviderHealthState?,
    refreshing: Boolean,
    compact: Boolean,
    onSelect: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val colors = LocalWatchioColors.current
    LaunchedEffect(focusRequester) {
        focusRequester?.requestFocus()
    }
    Column(Modifier.clip(RoundedCornerShape(16.dp)).background(colors.surfaceCard).border(1.dp, if (selected) colors.focusGlow else colors.surfaceElevated, RoundedCornerShape(16.dp)).padding(8.dp)) {
        WatchioCard(
            modifier = Modifier.fillMaxWidth().testTag("provider-select-${row.provider.id.value}"),
            focusRequester = focusRequester,
            selected = selected,
            minWidth = 0.dp,
            minHeight = 0.dp,
            contentDescription = "Select ${row.provider.displayName}",
            onClick = onSelect,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeading(row.provider.displayName, WatchioIconKind.Provider, Modifier.weight(1f))
                    if (selected) Text("Selected", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                }
                val detail = LocalWatchioTypography.current.label
                Text(row.typeLabel, color = colors.textSecondary, style = detail)
                if (row.provider.id.value.startsWith("xtream-managed-") && activeServerLabel != null) {
                    Text("$activeServerLabel selected", color = colors.textSecondary, style = detail)
                    providerHealth?.let { health ->
                        Text("Account: ${row.accountState.toDisplayLabel()}", color = colors.textPrimary, style = detail)
                        Text("Connection: ${health.connectivity.toDisplayLabel()}  ·  Streaming: ${health.streaming.toDisplayLabel()}",
                            color = colors.textSecondary, style = detail)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 5.dp), color = colors.textPrimary.copy(alpha = 0.15f))
                Text("Live ${row.liveCount}  ·  Movies ${row.movieCount}  ·  Series ${row.seriesCount}",
                    color = colors.textPrimary, style = detail)
                Text(row.refreshState, color = colors.textSecondary, style = detail)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WatchioButton(if (refreshing) "Refreshing..." else "Refresh", onRefresh, variant = WatchioButtonVariant.CompactAction, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("provider-refresh-${row.provider.id.value}"), loading = refreshing)
                WatchioButton("Remove", onDelete, variant = WatchioButtonVariant.Danger, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("provider-remove-${row.provider.id.value}"))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WatchioButton(if (refreshing) "Refreshing..." else "Refresh", onRefresh, variant = WatchioButtonVariant.CompactAction, modifier = Modifier.weight(1f).height(48.dp).testTag("provider-refresh-${row.provider.id.value}"), loading = refreshing)
                WatchioButton("Remove", onDelete, variant = WatchioButtonVariant.Danger, modifier = Modifier.weight(1f).height(48.dp).testTag("provider-remove-${row.provider.id.value}"))
            }
        }
    }
}

private fun com.iamskorpz.watchioiptv.data.xtream.ProviderConnectivity.toDisplayLabel(): String = when (this) {
    com.iamskorpz.watchioiptv.data.xtream.ProviderConnectivity.NotChecked -> "Not checked"
    com.iamskorpz.watchioiptv.data.xtream.ProviderConnectivity.Connected -> "Connected"
    com.iamskorpz.watchioiptv.data.xtream.ProviderConnectivity.TemporarilyUnavailable -> "Connection issue"
}

private fun com.iamskorpz.watchioiptv.data.xtream.ProviderAuthentication.toDisplayLabel(): String = when (this) {
    com.iamskorpz.watchioiptv.data.xtream.ProviderAuthentication.NotChecked -> "Not checked"
    com.iamskorpz.watchioiptv.data.xtream.ProviderAuthentication.Verified -> "Verified"
    com.iamskorpz.watchioiptv.data.xtream.ProviderAuthentication.Rejected -> "Rejected"
}

internal fun navigateLoginAsRoot(navController: NavHostController) {
    navController.navigate("providers/xtream/add") {
        popUpTo(navController.graph.id)
        launchSingleTop = true
    }
}

internal fun navigateDownloadsAsRoot(navController: NavHostController) {
    navController.navigate("downloads?offlineOnly=true") {
        popUpTo(navController.graph.id)
        launchSingleTop = true
    }
}

private fun com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.toDisplayLabel(): String = when (this) {
    com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.NotChecked -> "Not checked"
    com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.Verified -> "Verified"
    com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.Expired -> "Expired"
    com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.Disabled -> "Disabled"
    com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.Revoked -> "Revoked"
    com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.Rejected -> "Rejected"
    com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState.Unverified -> "Unverified"
}

private fun com.iamskorpz.watchioiptv.data.xtream.ProviderStreaming.toDisplayLabel(): String = when (this) {
    com.iamskorpz.watchioiptv.data.xtream.ProviderStreaming.NotChecked -> "Not checked"
    com.iamskorpz.watchioiptv.data.xtream.ProviderStreaming.Available -> "Available"
    com.iamskorpz.watchioiptv.data.xtream.ProviderStreaming.TemporarilyUnavailable -> "Playback issue"
}

@Composable
private fun ProviderAddOption(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SettingsRow(title, WatchioIconKind.Provider, modifier, subtitle = subtitle, onClick = onClick)
}

@Composable
internal fun XtreamProviderScreen(
    state: com.iamskorpz.watchioiptv.feature.provider.XtreamProviderFormState,
    onProviderName: (String) -> Unit,
    onUsername: (String) -> Unit,
    onPassword: (String) -> Unit,
    onConnect: () -> Unit,
    onQuickLogin: () -> Unit,
    onBack: () -> Unit,
    imeVisibleOverride: Boolean? = null,
) {
    val colors = LocalWatchioColors.current
    val type = LocalWatchioTypography.current
    val radii = LocalWatchioRadii.current
    val firstFocus = remember { FocusRequester() }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val connectFocus = remember { FocusRequester() }
    val quickLoginFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val connectBringIntoView = remember { BringIntoViewRequester() }
    val quickLoginBringIntoView = remember { BringIntoViewRequester() }
    val cancelBringIntoView = remember { BringIntoViewRequester() }
    val formScope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var tvKeyboardRequested by remember { mutableStateOf(false) }
    val busy = state.importState is XtreamImportState.Importing
    DismissImeBeforeNavigationBack(
        fallbackFocus = connectFocus,
        onNavigateBack = onBack,
        imeVisibleOverride = imeVisibleOverride,
        keyboardRequested = tvKeyboardRequested,
        onKeyboardDismissed = { tvKeyboardRequested = false },
        preserveCurrentFocus = true,
    )
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        disabledTextColor = colors.textMuted,
        cursorColor = colors.focusBorder,
        focusedBorderColor = colors.focusBorder,
        unfocusedBorderColor = colors.textMuted.copy(alpha = 0.55f),
        focusedLabelColor = colors.textPrimary,
        unfocusedLabelColor = colors.textSecondary,
        focusedContainerColor = colors.surfaceElevated.copy(alpha = 0.92f),
        unfocusedContainerColor = colors.surfaceElevated.copy(alpha = 0.72f),
    )
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(watchioScreenBackgroundColor()).testTag("xtream-login-screen"),
    ) {
        val compact = maxWidth < 600.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = if (compact) 20.dp else 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(radii.lg))
                    .background(colors.surfaceCard.copy(alpha = 0.76f))
                    .border(1.dp, colors.surfaceElevated, RoundedCornerShape(radii.lg))
                    .padding(if (compact) 18.dp else 22.dp)
                    .testTag("xtream-login-panel"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HeaderLogo(home = true, modifier = Modifier.widthIn(max = 210.dp).fillMaxWidth().aspectRatio(3f)) {
                    WatchioLogoMark()
                    Spacer(Modifier.height(4.dp))
                    Text("WATCHIO", color = colors.seriesAccent, style = type.label, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(2.dp))
                Text("Add Your Provider", color = colors.textPrimary, style = type.screenTitle, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("Enter your account details to continue", color = colors.textSecondary, style = type.body, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.providerName,
                    onValueChange = onProviderName,
                    label = { Text("Provider Name") },
                    placeholder = { Text("e.g. Living Room") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { usernameFocus.requestFocus() }),
                    colors = textFieldColors,
                    shape = RoundedCornerShape(radii.md),
                    modifier = inputBounds().fillMaxWidth().trackTvKeyboardRequest { tvKeyboardRequested = true }.focusProperties { down = usernameFocus }.tvVerticalFocus(down = usernameFocus).focusRequester(firstFocus).bringIntoViewOnFocus().testTag("xtream-provider-name"),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.username,
                    onValueChange = onUsername,
                    label = { Text("Username") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                    colors = textFieldColors,
                    shape = RoundedCornerShape(radii.md),
                    modifier = inputBounds().fillMaxWidth().trackTvKeyboardRequest { tvKeyboardRequested = true }.focusProperties { up = firstFocus; down = passwordFocus }.tvVerticalFocus(up = firstFocus, down = passwordFocus).focusRequester(usernameFocus).bringIntoViewOnFocus().testTag("xtream-username"),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.password,
                    onValueChange = onPassword,
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        tvKeyboardRequested = false
                        keyboardController?.hide()
                        focusManager.clearFocus(force = true)
                        connectFocus.requestFocus()
                    }),
                    colors = textFieldColors,
                    shape = RoundedCornerShape(radii.md),
                    modifier = inputBounds().fillMaxWidth().trackTvKeyboardRequest { tvKeyboardRequested = true }.focusProperties { up = usernameFocus; down = connectFocus }.tvVerticalFocus(up = usernameFocus, down = connectFocus, downBringIntoView = connectBringIntoView, scope = formScope).focusRequester(passwordFocus).bringIntoViewOnFocus().testTag("xtream-password"),
                )
                state.errorMessage?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, color = colors.textPrimary, style = type.body, modifier = Modifier.fillMaxWidth().testTag("xtream-error"))
                }
                if (state.importState is XtreamImportState.Failure) {
                    Spacer(Modifier.height(10.dp))
                    Text(state.importState.message, color = colors.textPrimary, style = type.body, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(10.dp))
                XtreamLoginAction(
                    text = if (busy) "SIGNING IN..." else "SIGN IN",
                    onClick = onConnect,
                    enabled = state.canSubmit,
                    loading = busy,
                    focusRequester = connectFocus,
                    primary = true,
                    modifier = Modifier.fillMaxWidth().height(56.dp).bringIntoViewRequester(connectBringIntoView).focusProperties { up = passwordFocus; down = quickLoginFocus }.tvVerticalFocus(up = passwordFocus, down = quickLoginFocus, downBringIntoView = quickLoginBringIntoView, scope = formScope).bringIntoViewOnFocus().testTag("xtream-connect"),
                )
                if (busy) {
                    val importing = state.importState as XtreamImportState.Importing
                    Spacer(Modifier.height(8.dp))
                    Text(importing.stage.label, color = colors.textSecondary, style = type.body)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(colors.surfaceElevated))
                    Text("or", color = colors.textMuted, style = type.label, modifier = Modifier.padding(horizontal = 12.dp))
                    Box(Modifier.weight(1f).height(1.dp).background(colors.surfaceElevated))
                }
                XtreamLoginAction(
                    text = "QUICK LOGIN",
                    onClick = onQuickLogin,
                    focusRequester = quickLoginFocus,
                    modifier = Modifier.fillMaxWidth().height(52.dp).bringIntoViewRequester(quickLoginBringIntoView).focusProperties { up = connectFocus; down = cancelFocus }.tvVerticalFocus(up = connectFocus, down = cancelFocus, downBringIntoView = cancelBringIntoView, scope = formScope).bringIntoViewOnFocus().testTag("xtream-quick-login"),
                )
                Spacer(Modifier.height(8.dp))
                XtreamLoginAction(
                    text = "Cancel",
                    onClick = onBack,
                    focusRequester = cancelFocus,
                    tertiary = true,
                    modifier = Modifier.width(160.dp).bringIntoViewRequester(cancelBringIntoView).focusProperties { up = quickLoginFocus }.tvVerticalFocus(up = quickLoginFocus, upBringIntoView = quickLoginBringIntoView, scope = formScope).bringIntoViewOnFocus().testTag("xtream-cancel"),
                )
            }
        }
    }
}

// Do not paint a default-themed screen before DataStore resolves the saved preset.
@Composable
internal fun loadedAppearance(source: Flow<WatchioThemeDefinition>): WatchioThemeDefinition? {
    val appearance = remember(source) {
        source.catch { failure ->
            if (failure !is java.io.IOException) throw failure
            emit(WatchioThemeDefinition.WatchioDefault)
        }
    }
    return appearance.collectAsStateWithLifecycle(initialValue = null).value
}

@Composable
private fun XtreamLoginAction(
    text: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    tertiary: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val type = LocalWatchioTypography.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(radii.md)
    val accent = if (primary) colors.liveTvAccent else colors.seriesAccent
    val background = when {
        tertiary && !focused -> Color.Transparent
        focused -> accent.copy(alpha = 0.28f)
        primary -> accent.copy(alpha = 0.18f)
        else -> colors.surfaceElevated.copy(alpha = 0.72f)
    }
    Box(
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (enabled && !loading && event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.DirectionCenter)) {
                    onClick()
                    true
                } else false
            }
            .focusable()
            .clip(shape)
            .background(background)
            .border(if (focused) 3.dp else 1.dp, if (focused) colors.focusBorder else if (tertiary) Color.Transparent else accent.copy(alpha = 0.52f), shape)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = text; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(color = colors.textPrimary, modifier = Modifier.size(20.dp))
        else Text(text, color = if (enabled) colors.textPrimary else colors.textMuted, style = type.cardTitle, fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold)
    }
}

private fun Modifier.tvVerticalFocus(
    up: FocusRequester? = null,
    down: FocusRequester? = null,
    upBringIntoView: BringIntoViewRequester? = null,
    downBringIntoView: BringIntoViewRequester? = null,
    scope: kotlinx.coroutines.CoroutineScope? = null,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    val target = when (event.key) {
        Key.DirectionUp -> up to upBringIntoView
        Key.DirectionDown -> down to downBringIntoView
        else -> null to null
    }
    val focusRequester = target.first ?: return@onPreviewKeyEvent false
    if (target.second != null && scope != null) {
        scope.launch {
            target.second?.bringIntoView()
            focusRequester.requestFocus()
        }
    } else {
        focusRequester.requestFocus()
    }
    true
}

@Composable
private fun LivePlaybackTransitionBackHandler(
    guard: LivePlaybackReturnBackGuard,
) {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher ?: return
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(dispatcher, lifecycleOwner, guard) {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val consumed = guard.consumeIfTransitionProtected()
                if (consumed) return

                // This root callback exists only to cover NavHost destination disposal/attachment.
                // Outside that gap, delegate to the current destination or Activity fallback.
                isEnabled = false
                try {
                    dispatcher.onBackPressed()
                } finally {
                    isEnabled = true
                }
            }
        }
        dispatcher.addCallback(lifecycleOwner, callback)
        onDispose {
            callback.remove()
        }
    }
}

private fun Modifier.trackTvKeyboardRequest(onRequest: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.DirectionCenter)) {
        onRequest()
    }
    false
}

@Composable
private fun QuickLoginScreen(
    state: QuickLoginUiState,
    onStartTvPairing: () -> Unit,
    onScannedCode: (String?) -> Unit,
    onScannerCancelled: () -> Unit,
    onScannerFailed: () -> Unit,
    onBack: () -> Unit,
    onComplete: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val context = LocalContext.current
    val isPhone = remember(context, state.inputMode) {
        when (state.inputMode) {
            InputMode.Touch -> true
            InputMode.TvRemote -> false
            InputMode.Auto -> !context.isTelevisionDevice()
        }
    }
    var nowEpochMs by remember(state.expiresAtEpochMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isPhone) {
        if (!isPhone) onStartTvPairing()
    }
    LaunchedEffect(state.received) {
        if (state.received) onComplete()
    }
    LaunchedEffect(state.expiresAtEpochMs) {
        while (state.expiresAtEpochMs != null && nowEpochMs < state.expiresAtEpochMs) {
            delay(1_000)
            nowEpochMs = System.currentTimeMillis()
        }
    }
    @Composable
    fun Instructions() {
        SettingsHeading("QUICK LOGIN", WatchioIconKind.QuickLogin)
        Text(
            if (isPhone) "Scan QR code shown on your TV." else "Use Watchio on your phone to scan this code.",
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(8.dp))
        if (isPhone) {
            Text("Your password never appears in QR code.", color = colors.textMuted)
            Spacer(Modifier.height(8.dp))
            SettingsRow(
                title = if (state.isBusy) "Sending login..." else "Scan TV QR Code",
                icon = WatchioIconKind.QuickLogin,
                onClick = {
                    if (!state.isBusy) {
                        val options = GmsBarcodeScannerOptions.Builder()
                            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                            .enableAutoZoom()
                            .build()
                        GmsBarcodeScanning.getClient(context, options).startScan()
                            .addOnSuccessListener { barcode -> onScannedCode(barcode.rawValue) }
                            .addOnCanceledListener(onScannerCancelled)
                            .addOnFailureListener { onScannerFailed() }
                    }
                },
                modifier = Modifier.bringIntoViewOnFocus(),
            )
        } else {
            state.expiresAtEpochMs?.let { expiresAtEpochMs ->
                Text("QR expires in ${formatQuickLoginRemaining(expiresAtEpochMs - nowEpochMs)}", color = colors.textMuted)
            }
            if (state.isBusy) CircularProgressIndicator(color = colors.seriesAccent)
            if (state.invitation == null && state.errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                SettingsRow("Start New Code", WatchioIconKind.QuickLogin, Modifier.bringIntoViewOnFocus(), onClick = onStartTvPairing)
            }
        }
        if (state.status.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(state.status, color = colors.textSecondary)
        }
        state.errorMessage?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = colors.liveTvAccent)
        }
        Spacer(Modifier.height(10.dp))
        SettingsRow("Back", WatchioIconKind.Back, Modifier.bringIntoViewOnFocus(), onClick = onBack)
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(watchioScreenBackgroundColor()).padding(16.dp)) {
        val invitation = state.invitation.takeUnless { isPhone }
        val stackedEdge = minOf(maxWidth, 280.dp)
        val scroll = rememberScrollState()
        if (invitation != null && maxWidth >= 560.dp && maxHeight >= 212.dp) {
            val edge = minOf(maxHeight, maxWidth * 0.46f, 340.dp)
            Row(Modifier.align(Alignment.Center).widthIn(max = 850.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                QuickLoginQrCode(invitation, Modifier.size(edge).background(Color.White).padding(8.dp))
                Column(Modifier.weight(1f).verticalScroll(scroll)) { Instructions() }
            }
        } else {
            Column(Modifier.align(Alignment.Center).widthIn(max = 480.dp).fillMaxWidth().verticalScroll(scroll)) {
                invitation?.let {
                    QuickLoginQrCode(it, Modifier.align(Alignment.CenterHorizontally)
                        .size(stackedEdge).background(Color.White).padding(8.dp))
                }
                Instructions()
            }
        }
    }
}

private fun Context.isTelevisionDevice(): Boolean {
    return detectDeviceInput().inputMode == InputMode.TvRemote
}

@Composable
private fun QuickLoginQrCode(value: String, modifier: Modifier = Modifier) {
    val matrix = remember(value) { QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, 0, 0) }
    Canvas(modifier = modifier.semantics { contentDescription = "Watchio Quick Login QR code" }) {
        val moduleSize = minOf(size.width / matrix.width, size.height / matrix.height)
        val left = (size.width - (matrix.width * moduleSize)) / 2f
        val top = (size.height - (matrix.height * moduleSize)) / 2f
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                if (matrix[x, y]) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(left + (x * moduleSize), top + (y * moduleSize)),
                        size = Size(moduleSize, moduleSize),
                    )
                }
            }
        }
    }
}

private fun formatQuickLoginRemaining(remainingMs: Long): String {
    val totalSeconds = (remainingMs.coerceAtLeast(0) / 1_000).toInt()
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
private fun M3uUrlProviderScreen(
    state: com.iamskorpz.watchioiptv.feature.provider.M3uProviderFormState,
    onProviderName: (String) -> Unit,
    onPlaylistUrl: (String) -> Unit,
    onUserAgent: (String) -> Unit,
    onConnect: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val firstFocus = remember { FocusRequester() }
    val urlFocus = remember { FocusRequester() }
    val userAgentFocus = remember { FocusRequester() }
    val connectFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var tvKeyboardRequested by remember { mutableStateOf(false) }
    DismissImeBeforeNavigationBack(
        fallbackFocus = connectFocus,
        onNavigateBack = onBack,
        keyboardRequested = tvKeyboardRequested,
        onKeyboardDismissed = { tvKeyboardRequested = false },
    )
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    ProviderFormContainer {
        Text("M3U URL", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text("Add playlist provider", color = colors.textSecondary)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = state.providerName,
            onValueChange = onProviderName,
            label = { Text("Provider Name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { urlFocus.requestFocus() }),
            modifier = Modifier.fillMaxWidth().trackTvKeyboardRequest { tvKeyboardRequested = true }.focusRequester(firstFocus).focusProperties { down = urlFocus }.tvVerticalFocus(down = urlFocus).bringIntoViewOnFocus(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.playlistUrl,
            onValueChange = onPlaylistUrl,
            label = { Text("Playlist URL") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { userAgentFocus.requestFocus() }),
            modifier = Modifier.fillMaxWidth().trackTvKeyboardRequest { tvKeyboardRequested = true }.focusRequester(urlFocus).focusProperties { up = firstFocus; down = userAgentFocus }.tvVerticalFocus(up = firstFocus, down = userAgentFocus).bringIntoViewOnFocus(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.userAgent,
            onValueChange = onUserAgent,
            label = { Text("Custom User-Agent") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                tvKeyboardRequested = false
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
                connectFocus.requestFocus()
            }),
            modifier = Modifier.fillMaxWidth().trackTvKeyboardRequest { tvKeyboardRequested = true }.focusRequester(userAgentFocus).focusProperties { up = urlFocus; down = connectFocus }.tvVerticalFocus(up = urlFocus, down = connectFocus).bringIntoViewOnFocus(),
        )
        Spacer(Modifier.height(16.dp))
        M3uImportStatus(state)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            WatchioFocusableCard("Connect", accent = colors.seriesAccent, onClick = onConnect, modifier = Modifier.focusRequester(connectFocus).focusProperties { up = userAgentFocus; right = cancelFocus }.bringIntoViewOnFocus())
            WatchioFocusableCard("Cancel", accent = colors.focusGlow, onClick = onBack, modifier = Modifier.focusRequester(cancelFocus).focusProperties { left = connectFocus }.bringIntoViewOnFocus())
        }
    }
}

@Composable
private fun M3uFileProviderScreen(
    state: com.iamskorpz.watchioiptv.feature.provider.M3uProviderFormState,
    onProviderName: (String) -> Unit,
    onFileUri: (String) -> Unit,
    onConnect: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val context = LocalContext.current
    val firstFocus = remember { FocusRequester() }
    val chooseFileFocus = remember { FocusRequester() }
    DismissImeBeforeNavigationBack(chooseFileFocus, onBack)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        onFileUri(uri.toString())
    }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    ProviderFormContainer {
        Text("LOCAL M3U FILE", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text("Add playlist provider", color = colors.textSecondary)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = state.providerName,
            onValueChange = onProviderName,
            label = { Text("Provider Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus).bringIntoViewOnFocus(),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (state.fileUri.isBlank()) "No file selected" else "File selected",
            color = colors.textMuted,
        )
        Spacer(Modifier.height(16.dp))
        M3uImportStatus(state)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            WatchioFocusableCard("Choose File", accent = colors.liveTvAccent, onClick = { launcher.launch(arrayOf("*/*")) }, modifier = Modifier.focusRequester(chooseFileFocus).bringIntoViewOnFocus())
            WatchioFocusableCard("Connect", accent = colors.seriesAccent, onClick = onConnect, modifier = Modifier.bringIntoViewOnFocus())
            WatchioFocusableCard("Cancel", accent = colors.focusGlow, onClick = onBack, modifier = Modifier.bringIntoViewOnFocus())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DismissImeBeforeNavigationBack(
    fallbackFocus: FocusRequester,
    onNavigateBack: () -> Unit,
    imeVisibleOverride: Boolean? = null,
    keyboardRequested: Boolean = false,
    onKeyboardDismissed: () -> Unit = {},
    preserveCurrentFocus: Boolean = false,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val imeVisible = imeVisibleOverride ?: (WindowInsets.ime.getBottom(density) > 0)
    var wasImeVisible by remember { mutableStateOf(false) }
    var imeDismissed by remember { mutableStateOf(false) }

    fun restoreRemoteFocus() {
        keyboardController?.hide()
        onKeyboardDismissed()
        if (!preserveCurrentFocus) {
            focusManager.clearFocus(force = true)
            fallbackFocus.requestFocus()
        }
    }

    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            if (!wasImeVisible) imeDismissed = false
            wasImeVisible = true
        } else if (wasImeVisible) {
            wasImeVisible = false
            imeDismissed = true
            restoreRemoteFocus()
        }
    }

    BackHandler {
        if ((imeVisible || keyboardRequested) && !imeDismissed) {
            imeDismissed = true
            restoreRemoteFocus()
        } else {
            onNavigateBack()
        }
    }
}

@Composable
private fun ProviderFormContainer(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalWatchioColors.current
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(watchioScreenBackgroundColor())
            .verticalScroll(scrollState)
            .imePadding()
            .padding(32.dp),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.bringIntoViewOnFocus(): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    bringIntoViewRequester(requester).onFocusChanged { state ->
        if (state.isFocused) {
            scope.launch { requester.bringIntoView() }
        }
    }
}

@Composable
private fun M3uImportStatus(state: com.iamskorpz.watchioiptv.feature.provider.M3uProviderFormState) {
    val colors = LocalWatchioColors.current
    state.errorMessage?.let { Text(it, color = colors.liveTvAccent) }
    when (val importState = state.importState) {
        is M3uImportState.Importing -> {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = colors.seriesAccent)
                Text(importState.stage.label, color = colors.textSecondary)
            }
            Text(
                "Live ${importState.liveCount}  Movies ${importState.movieCount}  Series ${importState.seriesCount}",
                color = colors.textMuted,
            )
        }
        is M3uImportState.Success -> Text(
            "Imported ${importState.liveCount} live, ${importState.movieCount} movies, ${importState.seriesCount} series",
            color = colors.textSecondary,
        )
        is M3uImportState.Failure -> Text(importState.message, color = colors.liveTvAccent)
        M3uImportState.Idle -> Unit
    }
}

private data class HomeAction(
    val title: String,
    val subtitle: String,
    val status: String,
    val icon: WatchioIconKind,
    val accent: androidx.compose.ui.graphics.Color,
    val onClick: (() -> Unit)?,
)

@Composable
internal fun HomeTopBar(
    now: LocalDateTime,
    activeServerLabel: String? = null,
    activeServerOnline: Boolean = true,
    activeServerStatus: String = if (activeServerOnline) "Connected" else "Connection issue",
    onSearch: () -> Unit,
    onAnnouncements: () -> Unit,
    onSettings: () -> Unit,
    announcementUnreadCount: Int = 0,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    val timeText = now.format(DateTimeFormatter.ofPattern(LocalGeneral.current.clockPattern))
    val dateText = now.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().testTag("home-header")) {
        val compact = maxWidth < 720.dp
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.width(if (compact) 128.dp else 190.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                HeaderLogo(home = true, modifier = Modifier.fillMaxWidth().height(LocalWatchioIconSizes.current.lg + 18.dp)) {
                    WatchioLogoMark()
                    Column {
                        Text("Watchio", color = colors.textPrimary, style = type.screenTitle, fontWeight = FontWeight.Bold, maxLines = 1)
                        if (!compact) Text("IPTV", color = colors.textSecondary, style = type.body, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
            Column(modifier = Modifier.width(if (compact) 92.dp else 132.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(timeText, color = colors.textPrimary, style = type.screenTitle, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(dateText, color = colors.liveTvAccent, style = type.label, maxLines = 1)
            }
            Row(
                modifier = Modifier.width(if (compact) 224.dp else 450.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeTopAction("Search", WatchioIconKind.Search, WatchioIconColors.Search, onSearch, contentDescription = "Search", testTag = "home-search")
                HomeTopAction(
                    "Notifications",
                    WatchioIconKind.Announcements,
                    WatchioIconKind.Announcements.identityColor(),
                    onAnnouncements,
                    contentDescription = "Notifications, ${notificationBadgeLabel(announcementUnreadCount)}",
                    testTag = "home-notifications",
                    badgeCount = announcementUnreadCount,
                )
                HomeTopAction(
                    "Settings",
                    WatchioIconKind.Settings,
                    WatchioIconColors.Settings,
                    onSettings,
                    testTag = "home-settings",
                )
            }
        }
        if (activeServerLabel != null) {
            Row(
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("active-server-indicator"),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(activeServerLabel, color = colors.textSecondary, style = type.label, maxLines = 1)
                Text(
                    activeServerStatus,
                    color = when (activeServerStatus) {
                        "Connected" -> Color(0xFF22C55E)
                        "Connection issue" -> Color(0xFFEF4444)
                        else -> colors.textMuted
                    },
                    style = type.label,
                    maxLines = 1,
                )
            }
        }
    }
}
}

@Composable
private fun WatchioLogoMark() {
    val colors = LocalWatchioColors.current
    val icons = LocalWatchioIconSizes.current
    val radii = LocalWatchioRadii.current
    Box(
        modifier = Modifier
            .size(icons.lg + 18.dp)
            .background(colors.surfaceCard.copy(alpha = 0.72f), RoundedCornerShape(radii.lg))
            .border(1.dp, colors.liveTvAccent.copy(alpha = 0.72f), RoundedCornerShape(radii.lg)),
        contentAlignment = Alignment.Center,
    ) {
        WatchioIcon(WatchioIconKind.LiveTv, WatchioIconColors.LiveTv, Modifier.size(icons.lg))
    }
}

@Composable
private fun NoProviderHome(
    onProviders: () -> Unit,
    onAddXtreamProvider: () -> Unit,
    onAddM3uUrlProvider: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    Box(modifier = modifier.testTag("home-no-provider"), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text("Add a provider to start watching", color = colors.textPrimary, style = type.cardTitle, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                WatchioButton("Add Provider", onClick = onProviders, variant = WatchioButtonVariant.Primary, modifier = Modifier.testTag("home-add-provider"))
                WatchioButton("Add Xtream", onClick = onAddXtreamProvider, variant = WatchioButtonVariant.Secondary)
                WatchioButton("Add M3U", onClick = onAddM3uUrlProvider, variant = WatchioButtonVariant.Secondary)
            }
        }
    }
}

@Composable
private fun HomePlaceholderScreen(title: String, message: String, onBack: () -> Unit) {
    val colors = LocalWatchioColors.current
    Column(
        modifier = Modifier.fillMaxSize().background(watchioScreenBackgroundColor()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WatchioScreenHeader(title = title, subtitle = message)
        Spacer(Modifier.height(20.dp))
        WatchioButton("Back", onClick = onBack, variant = WatchioButtonVariant.Secondary)
    }
}

@Composable
private fun HomeTopAction(
    label: String,
    icon: WatchioIconKind,
    tint: Color,
    onClick: () -> Unit,
    contentDescription: String = label,
    testTag: String = "home-action-${label.lowercase()}",
    badgeCount: Int = 0,
) {
    val spacing = LocalWatchioSpacing.current
    val colors = LocalWatchioColors.current
    Box(Modifier.size(52.dp)) {
        WatchioCard(
            modifier = Modifier.fillMaxSize().testTag(testTag),
            surfaceRole = com.iamskorpz.watchioiptv.ui.components.WatchioSurfaceRole.Control,
            accent = tint,
            minWidth = 0.dp,
            minHeight = 44.dp,
            contentDescription = contentDescription,
            onClick = onClick,
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = spacing.sm),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WatchioIcon(icon, tint, Modifier.size(24.dp).testTag("home-top-icon-${icon.name}"))
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .background(colors.badgeSurface, CircleShape)
                    .testTag("home-announcements-badge"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    color = colors.badgeText,
                    fontWeight = FontWeight.Bold,
                    style = LocalWatchioTypography.current.label,
                )
            }
        }
    }
}

@Composable
private fun TvRootExitBackHandler(
    enabled: Boolean,
    onExit: () -> Unit,
) {
    val gate = remember { TvDoubleBackExitGate() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(enabled) { gate.reset() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) gate.reset()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = enabled) {
        if (gate.onBack(SystemClock.elapsedRealtime())) {
            onExit()
        } else {
            Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun HomePrimaryCard(
    action: HomeAction,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    cardFocusRequester: FocusRequester,
    refreshFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    val controlShape = RoundedCornerShape(LocalWatchioAppearance.current.controls.cornerRadiusDp.dp)
    val festive = LocalWatchioAppearance.current.id == WatchioBuiltInThemes.NewYearsEve.id
    WatchioCard(
        modifier = modifier
            .focusProperties { down = refreshFocusRequester }
            .shadow(if (festive) 0.dp else 10.dp, controlShape, clip = false),
        backgroundAlpha = if (festive) NewYearHomeOpacity else null,
        accent = action.accent,
        surfaceRole = WatchioSurfaceRole.Control,
        focusRequester = cardFocusRequester,
        minWidth = 0.dp,
        minHeight = 0.dp,
        contentDescription = "${action.title}, ${action.status}",
        onClick = action.onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.surfaceCard.copy(alpha = if (festive) 0.12f else 0.72f),
                            colors.surfaceElevated.copy(alpha = if (festive) 0.24f else 0.88f),
                        ),
                    ),
                )
                .newYearHomeTrim(festive),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(top = spacing.lg),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                WatchioIcon(action.icon, action.accent, Modifier.size(52.dp).testTag("home-icon-${action.icon.name}"))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(action.title, color = colors.textPrimary, style = type.screenTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(action.subtitle, color = colors.textSecondary, style = type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(colors.surfaceElevated.copy(alpha = 0.72f))
                        .padding(horizontal = spacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (refreshing) "Refreshing..." else action.status,
                        color = colors.textPrimary,
                        style = type.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    HomeRefreshControl(
                        title = action.title,
                        accent = action.accent,
                        refreshing = refreshing,
                        onRefresh = onRefresh,
                        focusRequester = refreshFocusRequester,
                        upFocusRequester = cardFocusRequester,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeRefreshModal(
    title: String,
    progress: Float?,
    focusRequester: FocusRequester,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val radii = LocalWatchioRadii.current
    val interactionSource = remember { MutableInteractionSource() }
    val reliableProgress = progress?.takeIf { it > 0.08f && it < 1f }?.coerceIn(0f, 1f)
    val updatingLabel = "Updating $title"
    BackHandler { }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.playerOverlay.copy(alpha = 0.72f))
            .focusRequester(focusRequester)
            .onPreviewKeyEvent { true }
            .clickable(interactionSource = interactionSource, indication = null, onClick = {})
            .semantics(mergeDescendants = true) {
                contentDescription = updatingLabel
                stateDescription = reliableProgress?.let { "$updatingLabel ${(it * 100).roundToInt()} percent" } ?: updatingLabel
            }
            .testTag("home-refresh-modal"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.78f)
                .background(colors.surfaceElevated, RoundedCornerShape(radii.lg))
                .border(2.dp, colors.focusBorder, RoundedCornerShape(radii.lg))
                .padding(spacing.xl),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Text("Updating $title…", color = colors.textPrimary, style = LocalWatchioTypography.current.screenTitle, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                if (reliableProgress != null) {
                    LinearProgressIndicator(
                        progress = { reliableProgress },
                        color = colors.focusGlow,
                        trackColor = colors.surfaceCard,
                        modifier = Modifier.fillMaxWidth().progressSemantics(reliableProgress).testTag("home-refresh-modal-progress"),
                    )
                    Text("${(reliableProgress * 100).roundToInt()}%", color = colors.textSecondary, style = LocalWatchioTypography.current.body)
                } else {
                    CircularProgressIndicator(color = colors.focusGlow, modifier = Modifier.size(52.dp).testTag("home-refresh-modal-indeterminate"))
                }
            }
        }
    }
}

@Composable
internal fun HomeRefreshControl(
    title: String,
    accent: Color,
    refreshing: Boolean,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    onRefresh: () -> Unit,
) {
    val focusModifier = if (focusRequester != null && upFocusRequester != null) {
        Modifier
            .focusProperties { up = upFocusRequester }
            .focusRequester(focusRequester)
    } else {
        Modifier
    }
    WatchioCard(
        modifier = Modifier
            .width(44.dp)
            .height(34.dp)
            .testTag("home-${title.lowercase().replace(' ', '-')}-refresh")
            .then(focusModifier),
        surfaceRole = com.iamskorpz.watchioiptv.ui.components.WatchioSurfaceRole.Control,
        accent = accent,
        enabled = !refreshing,
        minWidth = 44.dp,
        minHeight = 34.dp,
        contentDescription = "Refresh $title",
        onClick = onRefresh,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { HomeRefreshIcon(accent) }
    }
}

@Composable
internal fun HomeRefreshProgress(title: String, accent: Color, progress: Float) {
    LinearProgressIndicator(
        progress = { progress },
        color = accent,
        trackColor = LocalWatchioColors.current.surfaceElevated,
        modifier = Modifier.fillMaxWidth().height(4.dp).testTag("home-${title.lowercase().replace(' ', '-')}-refresh-progress"),
    )
}

@Composable
private fun SportsTile(onSports: () -> Unit, modifier: Modifier) {
    HomeSecondaryPill(
        action = HomeAction("Sports", "Fixtures and scores", "", WatchioIconKind.Football, WatchioIconColors.Football, onSports),
        modifier = modifier.testTag("home-action-sports"),
    )
}

@Composable
private fun HomeSecondaryPill(action: HomeAction, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    val festive = LocalWatchioAppearance.current.id == WatchioBuiltInThemes.NewYearsEve.id
    WatchioCard(
        modifier = modifier,
        backgroundAlpha = if (festive) NewYearHomeOpacity else null,
        surfaceRole = com.iamskorpz.watchioiptv.ui.components.WatchioSurfaceRole.Control,
        accent = action.accent,
        minWidth = 0.dp,
        minHeight = 0.dp,
        contentDescription = action.title,
        onClick = action.onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().newYearHomeTrim(festive).padding(spacing.md),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WatchioIcon(action.icon, action.accent, Modifier.size(32.dp).testTag("home-icon-${action.icon.name}"))
            Spacer(Modifier.width(spacing.md))
            Column {
                Text(action.title.uppercase(), color = colors.textPrimary, style = type.cardTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(action.subtitle, color = colors.textSecondary, style = type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeFooter(providerSummary: String, providerExpiryEpochMs: Long?) {
    val colors = LocalWatchioColors.current
    val type = LocalWatchioTypography.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = LocalWatchioSpacing.current.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(formatHomeExpiration(providerExpiryEpochMs), color = colors.textSecondary, style = type.body)
        Text(formatHomeVersion(BuildConfig.VERSION_NAME), color = colors.textMuted, style = type.body)
        Text("Active Provider: $providerSummary", color = colors.textSecondary, style = type.body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 300.dp))
    }
}

internal fun notificationBadgeLabel(count: Int): String = when {
    count <= 0 -> "no unread notifications"
    count == 1 -> "1 unread notification"
    else -> "$count unread notifications"
}

internal fun formatHomeVersion(versionName: String): String = "v$versionName"

private fun formatHomeUpdatedTime(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Updated last: Never"
    val local = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDateTime()
    return "Updated last: ${local.format(DateTimeFormatter.ofPattern("h:mm a"))}"
}

private fun formatHomeExpiration(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Expiration: Not available"
    val local = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    return "Expiration: ${local.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}"
}

private fun formatAccountDate(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Not available"
    val local = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    return local.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
}

private fun formatAccountDateTime(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Not available"
    val local = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDateTime()
    return local.format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a"))
}

@Composable
private fun HomeRefreshIcon(tint: Color) {
    Canvas(Modifier.size(24.dp)) {
        drawArc(tint, startAngle = 35f, sweepAngle = 285f, useCenter = false, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
        val path = Path().apply {
            moveTo(size.width * 0.78f, size.height * 0.20f)
            lineTo(size.width * 0.88f, size.height * 0.44f)
            lineTo(size.width * 0.63f, size.height * 0.38f)
            close()
        }
        drawPath(path, tint)
    }
}

private fun moviesFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MoviesViewModel(
                moviesRepository = container.moviesRepository,
                favoritesRepository = container.favoritesRepository,
                historyRepository = container.historyRepository,
                settingsRepository = container.settingsRepository,
                playerManager = container.playerManager,
                clock = SystemWatchioClock,
                xtreamRepository = container.xtreamRepository,
                searchRepository = container.searchRepository,
                catalogRefreshCoordinator = container.catalogRefreshCoordinator,
                offlineDownloadsRepository = container.offlineMovieDownloadRepository,
                downloadAuthorizationResolver = container.movieDownloadAuthorizationResolver,
            ) as T
        }
    }

private fun downloadsFactory(container: AppContainer, verifiedOnly: Boolean): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DownloadsViewModel(container.offlineMovieDownloadRepository, verifiedOnly) as T
    }

private fun offlinePlaybackFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            OfflinePlaybackViewModel(container.offlineMovieDownloadRepository, container.playerManager) as T
    }

private fun seriesFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SeriesViewModel(
                seriesRepository = container.seriesRepository,
                favoritesRepository = container.favoritesRepository,
                historyRepository = container.historyRepository,
                settingsRepository = container.settingsRepository,
                playerManager = container.playerManager,
                clock = SystemWatchioClock,
                xtreamRepository = container.xtreamRepository,
                searchRepository = container.searchRepository,
                catalogRefreshCoordinator = container.catalogRefreshCoordinator,
                downloadsRepository = container.offlineMovieDownloadRepository,
            ) as T
        }
    }

private fun searchFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GlobalSearchViewModel(container.searchRepository) as T
        }
    }

private fun myListFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MyListViewModel(container.myListRepository) as T
        }
    }

private fun tvGuideFactory(container: AppContainer, initialCategoryId: String? = null): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TvGuideViewModel(
                repository = container.tvGuideRepository,
                playerManager = container.playerManager,
                clock = SystemWatchioClock,
                initialCategoryId = initialCategoryId,
                catalogRefreshCoordinator = container.catalogRefreshCoordinator,
            ) as T
        }
    }

private fun epgCategoriesFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EpgCategoriesViewModel(container.liveTvRepository) as T
    }

private fun accountInformationFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AccountInformationViewModel(
                providerRepository = container.providerRepository,
                settingsRepository = container.settingsRepository,
                credentialStore = container.providerCredentialStore,
            ) as T
        }
    }

private fun updatesFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UpdatesViewModel(container.updateRepository) as T
        }
    }

private fun footballDataSettingsFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FootballDataSettingsViewModel(
                credentialStore = container.footballDataCredentialStore,
                validator = container.footballDataCredentialValidator,
                invalidateSportsCache = container::invalidateSportsCache,
            ) as T
        }
    }

@Composable
private fun SettingsRootScreen(
    onGeneral: () -> Unit,
    onTime: () -> Unit,
    onContent: () -> Unit,
    onProviderManagement: () -> Unit,
    onAccount: () -> Unit,
    onQuickLogin: () -> Unit,
    onPlayer: () -> Unit,
    onEpg: () -> Unit,
    onFootballData: () -> Unit,
    onParental: () -> Unit,
    onStreamFormat: () -> Unit,
    onInputMode: () -> Unit,
    onAppearance: () -> Unit,
    onBackup: () -> Unit,
    onUpdates: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    var group by rememberSaveable { mutableStateOf<SettingsGroup?>(null) }
    var rootTarget by rememberSaveable { mutableStateOf("") }
    var panelTarget by rememberSaveable { mutableStateOf("") }
    var integrations by rememberSaveable { mutableStateOf(false) }
    var comingSoon by rememberSaveable { mutableStateOf<String?>(null) }
    var driveSetup by rememberSaveable { mutableStateOf(false) }
    if (driveSetup) {
        SettingsDetailScreen("Google Drive", onBack = { driveSetup = false }) {
            DriveStorageSettings()
        }
        return
    }
    val panels = remember(colors) {
        listOf(
            SettingsCategory("General Settings", "Playback defaults, guide and storage", WatchioIconKind.Settings, colors.focusGlow, onGeneral, "settings-general"),
            SettingsCategory("Time Format", "Clock and programme guide", WatchioIconKind.Guide, colors.focusGlow, onTime, "settings-time"),
            SettingsCategory("Provider Management", "Manage IPTV providers", WatchioIconKind.Provider, WatchioIconKind.Provider.identityColor(), onProviderManagement, "settings-provider-management"),
            SettingsCategory("Account Information", "View your account details", WatchioIconKind.Account, WatchioIconKind.Account.identityColor(), onAccount, "settings-account-information"),
            SettingsCategory("Quick Login", "Move your login from phone to TV", WatchioIconKind.QuickLogin, WatchioIconKind.QuickLogin.identityColor(), onQuickLogin, "settings-quick-login"),
            SettingsCategory("Player Settings", "Playback and video settings", WatchioIconKind.Player, WatchioIconKind.Player.identityColor(), onPlayer, "settings-player-settings"),
            SettingsCategory("EPG Settings", "Guide and programme settings", WatchioIconKind.Guide, WatchioIconKind.Guide.identityColor(), onEpg, "settings-epg-settings"),
            SettingsCategory("Content Updates", "Sync schedule and refresh all", WatchioIconKind.Guide, WatchioIconKind.Guide.identityColor(), onContent, "settings-content-updates"),
            SettingsCategory("Sports Data", "Configure fixture and broadcast data", WatchioIconKind.Football, WatchioIconColors.Football, onFootballData, "settings-football-data"),
            SettingsCategory("Parental Controls", "Restrict content and settings", WatchioIconKind.Parental, WatchioIconKind.Parental.identityColor(), onParental, "settings-parental-controls"),
            SettingsCategory("Stream Format", "Choose your preferred format", WatchioIconKind.StreamFormat, WatchioIconKind.StreamFormat.identityColor(), onStreamFormat, "settings-stream-format"),
            SettingsCategory("Input Mode", "Mobile touch or TV remote controls", WatchioIconKind.InputMode, WatchioIconKind.InputMode.identityColor(), onInputMode, "settings-input-mode"),
            SettingsCategory("Appearance", "Theme and visual customization", WatchioIconKind.Appearance, WatchioIconKind.Appearance.identityColor(), onAppearance, "settings-appearance"),
            SettingsCategory("Backup & Restore", "Export and restore application data", WatchioIconKind.BackupRestore, WatchioIconKind.BackupRestore.identityColor(), onBackup, "settings-backup-restore"),
            SettingsCategory("Check for Updates", "Check for a newer Watchio version", WatchioIconKind.Updates, WatchioIconKind.Updates.identityColor(), onUpdates, "settings-check-updates"),
            SettingsCategory("Integrations", "Preview upcoming services", WatchioIconKind.Settings, WatchioIconKind.Settings.identityColor(), { integrations = true }, "settings-integrations"),
        )
    }
    val byTag = panels.associateBy { it.testTag }
    val page = group
    val categories = if (integrations) {
        listOf(SettingsCategory("Google Drive integration", "Account and storage",
            WatchioIconKind.Settings, colors.focusGlow, { driveSetup = true }, "integration-google-drive")) +
            listOf("Trakt TV", "OpenSubtitles").map { service ->
            SettingsCategory("$service integration", "Coming soon", WatchioIconKind.ComingSoon,
                colors.focusGlow, { comingSoon = service }, "integration-${service.lowercase().replace(" ", "-")}")
        }
    } else page?.tags?.map(byTag::getValue) ?: SettingsGroup.entries.map { section ->
        val first = byTag.getValue(section.tags.first())
        if (section == SettingsGroup.Parental) first else first.copy(
            title = section.label,
            subtitle = section.summary,
            testTag = "settings-group-${section.name.lowercase()}",
            onClick = { panelTarget = ""; group = section },
        )
    }
    val back = {
        if (integrations) integrations = false else if (page == null) onBack() else group = null
    }
    BackHandler(onBack = back)
    comingSoon?.let { service ->
        val dismiss = { comingSoon = null }
        AlertDialog(
            onDismissRequest = dismiss,
            containerColor = colors.surfaceCard,
            title = { Text("$service integration", color = colors.textPrimary) },
            text = { Text("Coming soon", color = colors.textSecondary, modifier = Modifier.testTag("integration-coming-soon")) },
            confirmButton = {
                val focus = remember { FocusRequester() }
                TextButton(onClick = dismiss, modifier = Modifier.focusRequester(focus).testTag("integration-back")) {
                    Text("Back", color = colors.textPrimary)
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            },
        )
    }
    Box(Modifier.fillMaxSize().testTag("settings-root")) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 34.dp, vertical = 24.dp),
        ) {
            SettingsHeader(title = if (integrations) "INTEGRATIONS" else page?.label?.uppercase() ?: "SETTINGS", onBack = back)
            Spacer(Modifier.height(spacing.md))
            androidx.compose.runtime.key(page, integrations) {
                val target = remember { if (page == null) rootTarget else panelTarget }
                val index = categories.indexOfFirst { it.testTag == target }.coerceAtLeast(0)
                val focus = remember { FocusRequester() }
                val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                val width = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
                LaunchedEffect(Unit) {
                    if (grid.layoutInfo.visibleItemsInfo.none { it.index == index }) grid.scrollToItem(index)
                    focus.requestFocus()
                }
                LazyVerticalGrid(
                    state = grid,
                    columns = GridCells.Fixed(when { page != null -> 1; width >= 800 -> 3; width >= 560 -> 2; else -> 1 }),
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("settings-category-grid"),
                    horizontalArrangement = Arrangement.spacedBy(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    items(categories, key = { it.testTag }) { category ->
                        val targetModifier = if (category == categories[index]) Modifier.focusRequester(focus) else Modifier
                        if (page == null) {
                            SettingsCategoryCard(
                                category.copy(onClick = { rootTarget = category.testTag; category.onClick() }),
                                Modifier.height(148.dp).then(targetModifier),
                            )
                        } else {
                            SettingsRow(category.title, category.icon, targetModifier.testTag(category.testTag),
                                subtitle = category.subtitle) {
                                if (!integrations) panelTarget = category.testTag
                                category.onClick()
                            }
                        }
                    }
                }
            }
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                color = colors.textMuted,
                modifier = Modifier.fillMaxWidth().padding(top = spacing.sm).testTag("settings-version"),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SettingsCategoryCard(category: SettingsCategory, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    WatchioCard(
        modifier = modifier.testTag(category.testTag),
        accent = category.accent,
        minWidth = 0.dp,
        minHeight = 0.dp,
        contentDescription = "${category.title}, ${category.subtitle}",
        onClick = category.onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(colors.surfaceCard.copy(alpha = 0.76f), colors.surfaceElevated.copy(alpha = 0.86f))))
                .padding(spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            WatchioIcon(category.icon, category.accent, Modifier.size(38.dp).testTag("settings-icon-${category.icon.name}"))
            Spacer(Modifier.height(spacing.sm))
            Text(category.title, color = colors.textPrimary, style = type.cardTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(category.subtitle, color = colors.textSecondary, style = type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SettingsDetailScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalWatchioColors.current
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().testTag("settings-detail")) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SettingsHeader(title = title.uppercase(), onBack = onBack)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SettingsPlaceholderScreen(title: String, message: String, onBack: () -> Unit) {
    SettingsDetailScreen(title = title, onBack = onBack) {
        val colors = LocalWatchioColors.current
        val type = LocalWatchioTypography.current
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SettingsHeading(title, WatchioIconKind.Parental)
            Text(message, color = colors.textSecondary, style = type.body)
        }
    }
}

@Composable
private fun FootballDataSettingsContent(
    state: FootballDataSettingsUiState,
    broadcastState: SportsBroadcastSettingsState,
    onInputChanged: (String) -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
    onCancelRemove: () -> Unit,
    onConfirmRemove: () -> Unit,
    onGetFreeApiKey: () -> Unit,
    onOpenAttribution: () -> Unit,
    onGetProviderKey: (SportsDataSource) -> Unit,
    onBroadcastApiKeyChanged: (String) -> Unit,
    onSaveBroadcast: () -> Unit,
    onRemoveBroadcast: () -> Unit,
    onApiFootballChanged: (String) -> Unit,
    onSaveApiFootball: () -> Unit,
    onSportsDbChanged: (String) -> Unit,
    onSaveSportsDb: () -> Unit,
    onRemoveProvider: (SportsDataSource) -> Unit,
    onToggleProvider: (SportsDataSource, Boolean) -> Unit,
    onMoveProvider: (SportsDataSource, Int) -> Unit,
    onTestProvider: (SportsDataSource) -> Unit,
    onChooseCapability: (SportsCapability, SportsDataSource) -> Unit,
    onRefreshMinutes: (Int) -> Unit,
    onMappingBroadcaster: (String) -> Unit,
    onChannelQuery: (String) -> Unit,
    onAddMapping: (com.iamskorpz.watchioiptv.data.live.LiveTvChannel, String?) -> Unit,
    onRemoveMapping: (com.iamskorpz.watchioiptv.feature.sports.v2.ManualChannelMapping) -> Unit,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val checking = state.status == FootballDataConnectionStatus.Checking
    Column(
        modifier = Modifier.fillMaxWidth().testTag("football-data-settings"),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text("Football fixtures in Watchio use football-data.org.", color = colors.textSecondary)
        WatchioButton("Get Free API Key", onGetFreeApiKey, modifier = Modifier.testTag("football-data-register"), variant = WatchioButtonVariant.Secondary)
        OutlinedTextField(
            value = state.input,
            onValueChange = onInputChanged,
            label = { Text("API Key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (state.input.isNotBlank() && !checking) onSave() }),
            enabled = !checking,
            modifier = Modifier.fillMaxWidth().testTag("football-data-api-key"),
        )
        Text(footballDataStatusText(state.status), color = if (state.status == FootballDataConnectionStatus.Invalid) colors.liveTvAccent else colors.textSecondary, modifier = Modifier.testTag("football-data-status"))
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            WatchioButton(
                if (checking) "Checking..." else "Save",
                onSave,
                enabled = state.input.isNotBlank() && !checking,
                modifier = Modifier.testTag("football-data-save"),
            )
            if (state.configured) WatchioButton("Remove Key", onRemove, modifier = Modifier.testTag("football-data-remove"), variant = WatchioButtonVariant.Secondary)
        }
        TextButton(onClick = onOpenAttribution, modifier = Modifier.testTag("football-data-attribution")) {
            Text("Data provided by football-data.org")
        }
        HorizontalDivider(color = colors.surfaceElevated)
        Text("Football API Providers", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text("Add your own credentials, choose priority, and test each real Watchio adapter. Secrets are encrypted and never displayed again.", color = colors.textSecondary)
        broadcastState.providers.forEach { provider ->
            val info = sportsProviderInfo(provider.source)
            WatchioCard(modifier = Modifier.fillMaxWidth().testTag("sports-provider-${provider.source.value}")) {
                Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(provider.name, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                            Text(info.purpose, color = colors.textSecondary)
                            Text("Supported: ${info.features}", color = colors.textSecondary)
                        }
                        Switch(checked = provider.enabled, onCheckedChange = { onToggleProvider(provider.source, it) }, modifier = Modifier.testTag("sports-provider-enabled-${provider.source.value}"))
                    }
                    Text(info.accessNote, color = colors.textSecondary)
                    Text(
                        if (provider.configured) "Credentials configured - saved securely" else "Credentials not configured",
                        color = colors.textSecondary,
                        modifier = Modifier.testTag("sports-provider-configured-${provider.source.value}"),
                    )
                    Text("Priority ${provider.priority + 1} · ${sportsConnectionText(provider.connection)}", color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        WatchioButton("Get API Key", { onGetProviderKey(provider.source) }, modifier = Modifier.testTag("sports-provider-register-${provider.source.value}"), variant = WatchioButtonVariant.Secondary)
                        WatchioButton("Up", { onMoveProvider(provider.source, -1) }, modifier = Modifier.testTag("sports-provider-up-${provider.source.value}"), variant = WatchioButtonVariant.Secondary)
                        WatchioButton("Down", { onMoveProvider(provider.source, 1) }, modifier = Modifier.testTag("sports-provider-down-${provider.source.value}"), variant = WatchioButtonVariant.Secondary)
                        WatchioButton("Test Connection", { onTestProvider(provider.source) }, enabled = provider.configured, modifier = Modifier.testTag("sports-provider-test-${provider.source.value}"))
                        if (provider.configured && provider.source != SportsDataSource.FootballData) WatchioButton("Remove", { onRemoveProvider(provider.source) }, variant = WatchioButtonVariant.Secondary)
                    }
                }
            }
        }
        OutlinedTextField(
            value = broadcastState.apiFootballInput,
            onValueChange = onApiFootballChanged,
            label = { Text("API-Football API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("sports-api-football-key"),
        )
        WatchioButton("Save API-Football", onSaveApiFootball, enabled = broadcastState.apiFootballInput.isNotBlank(), modifier = Modifier.testTag("sports-api-football-save"))
        Text("SoccersAPI credentials (current API uses both account user and token)", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = broadcastState.soccersApiKeyInput,
            onValueChange = onBroadcastApiKeyChanged,
            label = { Text("SoccersAPI account user") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("sports-broadcast-user"),
        )
        OutlinedTextField(
            value = broadcastState.soccersApiKeyInput,
            onValueChange = onBroadcastApiKeyChanged,
            label = { Text("SoccersAPI API token") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSaveBroadcast() }),
            modifier = Modifier.fillMaxWidth().testTag("sports-broadcast-token"),
        )
        Text(
            when {
                broadcastState.saved -> "Broadcast credentials saved"
                broadcastState.configured -> "Broadcast matching configured"
                else -> "Broadcast matching not configured"
            },
            color = colors.textSecondary,
            modifier = Modifier.testTag("sports-broadcast-status"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            WatchioButton(
                "Save Broadcast Access",
                onSaveBroadcast,
                enabled = broadcastState.soccersApiKeyInput.isNotBlank(),
                modifier = Modifier.testTag("sports-broadcast-save"),
            )
            if (broadcastState.configured) WatchioButton("Remove Broadcast Access", onRemoveBroadcast, modifier = Modifier.testTag("sports-broadcast-remove"), variant = WatchioButtonVariant.Secondary)
        }
        OutlinedTextField(
            value = broadcastState.theSportsDbInput,
            onValueChange = onSportsDbChanged,
            label = { Text("TheSportsDB user API key (free or premium)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("sports-thesportsdb-key"),
        )
        WatchioButton("Save TheSportsDB", onSaveSportsDb, enabled = broadcastState.theSportsDbInput.isNotBlank(), modifier = Modifier.testTag("sports-thesportsdb-save"))

        HorizontalDivider(color = colors.surfaceElevated)
        Text("Data Sources", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        SportsCapability.entries.forEach { capability ->
            val choices = broadcastState.providers.filter { capability in it.capabilities && it.enabled }
            if (choices.isNotEmpty()) {
                Text(capability.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase), color = colors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    choices.forEach { provider ->
                        val selected = broadcastState.settings.capabilities.firstOrNull { it.capability == capability.name }?.source == provider.source.value
                        WatchioButton(
                            provider.name,
                            { onChooseCapability(capability, provider.source) },
                            variant = if (selected) WatchioButtonVariant.Primary else WatchioButtonVariant.Secondary,
                            modifier = Modifier.testTag("sports-capability-${capability.name}-${provider.source.value}"),
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = colors.surfaceElevated)
        Text("Channel Mappings", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text("Saved mappings apply only to the active IPTV provider and never create channels.", color = colors.textSecondary)
        OutlinedTextField(value = broadcastState.mappingBroadcaster, onValueChange = onMappingBroadcaster, label = { Text("Official broadcaster") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("sports-mapping-broadcaster"))
        OutlinedTextField(value = broadcastState.channelQuery, onValueChange = onChannelQuery, label = { Text("Search provider channels") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("sports-mapping-channel-search"))
        broadcastState.availableChannels.asSequence().filter { broadcastState.channelQuery.isBlank() || it.name.contains(broadcastState.channelQuery, true) }.take(8).forEach { channel ->
            WatchioButton(channel.name, { onAddMapping(channel, null) }, enabled = broadcastState.mappingBroadcaster.isNotBlank(), modifier = Modifier.fillMaxWidth().testTag("sports-mapping-channel-${channel.id}"), variant = WatchioButtonVariant.Secondary)
        }
        broadcastState.settings.manualMappings.filter { it.providerId == broadcastState.activeProviderId }.forEach { mapping ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${mapping.broadcaster} → ${mapping.channelName}", color = colors.textSecondary, modifier = Modifier.weight(1f))
                WatchioButton("Remove", { onRemoveMapping(mapping) }, variant = WatchioButtonVariant.Secondary)
            }
        }

        HorizontalDivider(color = colors.surfaceElevated)
        Text("Data & Refresh", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text("Refresh interval: ${broadcastState.settings.refreshMinutes} minutes", color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            listOf(15, 30, 60).forEach { minutes -> WatchioButton("${minutes}m", { onRefreshMinutes(minutes) }, variant = if (broadcastState.settings.refreshMinutes == minutes) WatchioButtonVariant.Primary else WatchioButtonVariant.Secondary) }
        }
        Text("Cached fixture and broadcaster data is reused during outages and rate limits. Refreshing Sports updates it safely.", color = colors.textSecondary)

        HorizontalDivider(color = colors.surfaceElevated)
        Text("Diagnostics", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text(broadcastState.diagnostic ?: "No recent connection or matching problem.", color = colors.textSecondary, modifier = Modifier.testTag("sports-diagnostics"))
        Text("Diagnostics never include API keys, provider credentials, stream URLs, or account details.", color = colors.textSecondary)
    }
    if (state.removeConfirmationVisible) {
        AlertDialog(
            onDismissRequest = onCancelRemove,
            title = { Text("Remove Football Data API key?") },
            text = { Text("Sports fixture data will require setup again. IPTV providers and other Watchio data are not affected.") },
            confirmButton = { TextButton(onClick = onConfirmRemove) { Text("Remove Key") } },
            dismissButton = { TextButton(onClick = onCancelRemove) { Text("Cancel") } },
        )
    }
}

private fun footballDataStatusText(status: FootballDataConnectionStatus): String = when (status) {
    FootballDataConnectionStatus.NotConfigured -> "Not configured"
    FootballDataConnectionStatus.Configured -> "Credentials saved - connection not tested"
    FootballDataConnectionStatus.Checking -> "Checking..."
    FootballDataConnectionStatus.Connected -> "Verified connection"
    FootballDataConnectionStatus.Invalid -> "Invalid key"
    FootballDataConnectionStatus.RateLimited -> "The key appears configured, but football-data.org is temporarily rate limiting requests. Try again shortly."
    FootballDataConnectionStatus.UnableToVerify -> "Unable to verify API key. Check your connection and try again."
}

private fun sportsConnectionText(status: SportsConnectionState): String = when (status) {
    SportsConnectionState.NOT_CONFIGURED -> "not configured"
    SportsConnectionState.READY -> "ready to test"
    SportsConnectionState.TESTING -> "testing connection"
    SportsConnectionState.CONNECTED -> "connected"
    SportsConnectionState.INVALID -> "invalid credentials"
    SportsConnectionState.RATE_LIMITED -> "quota exhausted or rate limited"
    SportsConnectionState.UNSUPPORTED_TIER -> "subscription tier does not support this feature"
    SportsConnectionState.UNAVAILABLE -> "service unavailable or network error"
}

private fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(intent) }.isSuccess
    if (!opened) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Sports API registration URL", url))
        Toast.makeText(context, "No browser available. API registration URL copied.", Toast.LENGTH_LONG).show()
    }
}

private const val FOOTBALL_DATA_REGISTRATION_URL = "https://www.football-data.org/client/register"
private const val FOOTBALL_DATA_HOME_URL = "https://www.football-data.org/"

@Composable
private fun AccountInformationContent(state: AccountInformationUiState) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account-information-content"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WatchioCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account-status-card"),
            accent = if (state.accountStatus == "Active") colors.liveTvAccent else colors.moviesAccent,
            minWidth = 0.dp,
            minHeight = 0.dp,
            contentDescription = "Account Status ${state.accountStatus}",
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(colors.surfaceCard.copy(alpha = 0.78f), colors.surfaceElevated.copy(alpha = 0.88f))))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsHeading("Account Status", WatchioIconKind.Account, Modifier.weight(1f))
                    Text(state.accountStatus, color = colors.textPrimary, style = type.body, fontWeight = FontWeight.Bold)
                }
                state.unavailableReason?.let {
                    Text(it, color = colors.textMuted, style = type.body)
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 760.dp
            if (twoColumns) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountInfoSection("ACCOUNT", accountRows(state), Modifier.weight(1f))
                    AccountInfoSection("CONNECTIONS", connectionRows(state), Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountInfoSection("ACCOUNT", accountRows(state), Modifier.fillMaxWidth())
                    AccountInfoSection("CONNECTIONS", connectionRows(state), Modifier.fillMaxWidth())
                }
            }
        }
        AccountInfoSection("WATCHIO", watchioRows(state), Modifier.fillMaxWidth())
    }
}

@Composable
private fun AccountInfoSection(title: String, rows: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    WatchioCard(
        modifier = modifier.testTag("account-section-${title.lowercase()}"),
        accent = colors.seriesAccent,
        minWidth = 0.dp,
        minHeight = 0.dp,
        contentDescription = title,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceCard.copy(alpha = 0.72f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SettingsHeading(title, when (title) {
                "CONNECTIONS" -> WatchioIconKind.Provider
                "WATCHIO" -> WatchioIconKind.Settings
                else -> WatchioIconKind.Account
            })
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) HorizontalDivider(color = colors.textPrimary.copy(alpha = 0.12f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = colors.textSecondary, style = type.body, modifier = Modifier.weight(0.45f))
                    Text(
                        value,
                        color = colors.textPrimary,
                        style = type.body,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(0.55f),
                    )
                }
            }
        }
    }
}

private fun accountRows(state: AccountInformationUiState): List<Pair<String, String>> = listOf(
    "Provider Name" to state.providerName,
    "Username" to state.username,
    "Account Status" to state.accountStatus,
    "Expiration Date" to formatAccountDate(state.expirationEpochMs),
    "Provider Type" to state.providerType,
)

private fun connectionRows(state: AccountInformationUiState): List<Pair<String, String>> = listOf(
    "Maximum Connections" to state.maximumConnections,
    "Active Connections" to state.activeConnections,
    "Output Formats" to state.outputFormats,
)

private fun watchioRows(state: AccountInformationUiState): List<Pair<String, String>> = listOf(
    "Added to Watchio" to formatAccountDateTime(state.addedAtEpochMs),
    "Last Provider Refresh" to formatAccountDateTime(state.providerRefreshAtEpochMs),
    "Last Live Refresh" to formatAccountDateTime(state.liveRefreshAtEpochMs),
    "Last Movies Refresh" to formatAccountDateTime(state.moviesRefreshAtEpochMs),
    "Last Series Refresh" to formatAccountDateTime(state.seriesRefreshAtEpochMs),
)

@Composable
private fun SettingsHeader(title: String, onBack: () -> Unit) {
    WatchioPageHeader(title = title, onBack = onBack, testTagPrefix = "settings")
}

@Composable
private fun SettingsBackIconButton(onClick: () -> Unit) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        modifier = Modifier
            .size(48.dp)
            .testTag("settings-back-icon"),
        surfaceRole = com.iamskorpz.watchioiptv.ui.components.WatchioSurfaceRole.Control,
        accent = colors.liveTvAccent,
        minWidth = 48.dp,
        minHeight = 48.dp,
        contentDescription = "Back",
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            WatchioIcon(WatchioIconKind.Back, colors.textPrimary, Modifier.size(24.dp))
        }
    }
}

@Composable
private fun AppearanceSettingsContent(
    state: SettingsUiState,
    onTheme: (WatchioThemeState) -> Unit,
) {
    val colors = LocalWatchioColors.current
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(state.selectedTheme.id) { firstFocus.requestFocus() }
    Text("Theme: ${state.themeLabel}", color = colors.textMuted)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 720.dp) 2 else 4
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.themes.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { theme ->
                        val selected = theme.id == state.selectedTheme.id
                        WatchioFocusableCard(
                            title = if (selected) "Selected\n${theme.id.label}" else theme.id.label,
                            accent = if (selected) colors.focusGlow else theme.seriesAccent,
                            onClick = { onTheme(theme) },
                            modifier = Modifier
                                .weight(1f)
                                .then(if (theme == state.themes.first()) Modifier.focusRequester(firstFocus) else Modifier),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun InputModeSettingsContent(
    state: SettingsUiState,
    onInputMode: (InputMode) -> Unit,
) {
    val colors = LocalWatchioColors.current
    val context = LocalContext.current
    val detection = remember(context) { context.detectDeviceInput() }
    ChoiceSettingRow("Input mode", "input-mode", InputMode.entries, state.inputMode,
        { it.label() }, { it.name }, onInputMode, icon = WatchioIconKind.InputMode)
    Text("Detected: ${detection.label()}", color = colors.textSecondary)
}

@Composable
internal fun StreamFormatSettingsContent(
    state: SettingsUiState,
    onStreamFormat: (StreamFormat) -> Unit,
) {
    val colors = LocalWatchioColors.current
    SettingsHeading("Xtream Live TV", WatchioIconKind.StreamFormat)
    Column(Modifier.fillMaxWidth().selectableGroup().testTag("stream-format"),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StreamFormat.entries.forEach { format ->
            val description = when (format) {
                StreamFormat.Auto -> "Default · Uses MPEG transport stream (TS)."
                StreamFormat.Ts -> "Request a direct MPEG transport stream (.ts)."
                StreamFormat.Hls -> "Request an HLS playlist (.m3u8) if supported by your provider."
            }
            SettingsRow(format.label(), WatchioIconKind.StreamFormat,
                Modifier.testTag("stream-format-${format.name}"), subtitle = description,
                chosen = format == state.streamFormat) { onStreamFormat(format) }
        }
    }
    Text("M3U playlists, movies and series keep their original formats.",
        color = LocalWatchioColors.current.textSecondary)
}

@Composable
internal fun UnavailableDriveAccount() {
    val colors = LocalWatchioColors.current
    Text("Disconnected", color = colors.textPrimary, modifier = Modifier.testTag("drive-status"))
    Text("Google Drive sign-in is unavailable in this build. No files are uploaded.",
        color = colors.textSecondary)
}

@Composable
private fun DriveStorageSettings() {
    val storage = remember { DriveStorage() }
    SettingsSection("ACCOUNT")
    UnavailableDriveAccount()
    SettingsSection("STORAGE")
    SettingsRow("This device", WatchioIconKind.Downloads, Modifier.testTag("storage-device"),
        subtitle = "Keep downloads on this device.",
        chosen = storage.destination == StorageDestination.Device) {
    }
    SettingsRow("Google Drive", WatchioIconKind.Settings, Modifier.testTag("storage-drive"),
        subtitle = "Cloud transfers are not available yet.", enabled = false,
        chosen = storage.destination == StorageDestination.GoogleDrive) {
    }
}

@Composable
private fun GeneralSettingsContent(autoplay: Boolean, vm: SettingsViewModel) {
    val settings = LocalGeneral.current
    val app = LocalContext.current.applicationContext as WatchioNativeApplication
    val scope = rememberCoroutineScope()
    val languages = mapOf("" to "Device default", "en" to "English", "fr" to "French", "de" to "German",
        "it" to "Italian", "pl" to "Polish", "es" to "Spanish", "pt" to "Portuguese", "ar" to "Arabic")
    SettingsSection("CHANNEL LIST")
    BooleanSettingCard("Show channel numbers", "Show the position in the current list.", settings.channelNumbers) {
        vm.updateGeneral { it.copy(channelNumbers = !it.channelNumbers) }
    }
    BooleanSettingCard("Show EPG in channel list", "Show the current programme when available.", settings.channelGuide) {
        vm.updateGeneral { it.copy(channelGuide = !it.channelGuide) }
    }
    if (settings.channelGuide) {
        BooleanSettingCard("Show next programme", "Include what follows the current programme.", settings.fullGuide) {
            vm.updateGeneral { it.copy(fullGuide = !it.fullGuide) }
        }
    }
    ChoiceSettingRow("Channel history limit", "history-limit", listOf(0, 10, 20, 30, 50, 100), settings.historyLimit,
        { if (it == 0) "All saved" else "$it" }, { "$it" },
        { limit -> vm.updateGeneral { it.copy(historyLimit = limit) } })
    SettingsSection("PLAYBACK")
    BooleanSettingCard("Auto Play Next Episode", "Automatically continue to the next episode.", autoplay) {
        vm.setAutoPlayNextEpisode(!autoplay)
    }
    ChoiceSettingRow("Next episode countdown", "next-delay", listOf(5, 10, 15, 20, 30), settings.nextDelay,
        { "$it seconds" }, { "$it" }, { delay -> vm.updateGeneral { it.copy(nextDelay = delay) } }, enabled = autoplay)
    ChoiceSettingRow("Preferred audio language", "audio-language", languages.keys.toList(), settings.language,
        { languages[it] ?: "Device default" }, { it.ifEmpty { "default" } },
        { language -> vm.updateGeneral { it.copy(language = language) } })
    ChoiceSettingRow("Subtitles", "subtitle-mode", listOf("auto", "on", "off"), settings.subtitles,
        { when (it) { "on" -> "On when available"; "off" -> "Off"; else -> "Automatic" } }, { it },
        { mode -> vm.updateGeneral { it.copy(subtitles = mode) } })
    SettingsSection("PLAYLISTS")
    var editing by remember { mutableStateOf(false) }
    SettingsRow("Playlist HTTP User-Agent", WatchioIconKind.StreamFormat, Modifier.testTag("playlist-agent"),
        subtitle = "For URL playlists without a custom override", value = settings.playlistAgent.ifBlank { "Watchio default" }) { editing = true }
    if (editing) {
        var agent by remember { mutableStateOf(settings.playlistAgent) }
        AlertDialog(onDismissRequest = { editing = false }, title = { Text("Playlist HTTP User-Agent") },
            text = {
                OutlinedTextField(value = agent, onValueChange = { agent = it }, singleLine = true,
                    isError = !GeneralSettings.validAgent(agent), placeholder = { Text("Watchio default") },
                    supportingText = { Text("Up to 160 printable ASCII characters. Leave blank to reset.") })
            },
            confirmButton = {
                TextButton(enabled = GeneralSettings.validAgent(agent), onClick = {
                    val saved = agent.trim()
                    vm.updateGeneral { it.copy(playlistAgent = saved) }
                    editing = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } })
    }
    SettingsSection("ARTWORK CACHE")
    BooleanSettingCard("Automatic cleanup", "Clear cached images on cold launch. Downloads stay saved.", settings.autoClean) {
        vm.updateGeneral { it.copy(autoClean = !it.autoClean) }
    }
    var cacheStatus by remember { mutableStateOf("Only cached artwork will be removed.") }
    var clearing by remember { mutableStateOf(false) }
    SettingsRow("Clear Now", WatchioIconKind.Settings, Modifier.testTag("clear-artwork"), subtitle = cacheStatus, enabled = !clearing) {
        clearing = true
        scope.launch {
            try {
                app.clearArtworkCache()
                cacheStatus = "Artwork cache cleared."
            } catch (_: java.io.IOException) {
                cacheStatus = "Could not clear the artwork cache. Try again."
            } finally {
                clearing = false
            }
        }
    }
}

@Composable
private fun PlayerSettingsContent(
    state: SettingsUiState,
    onAutoResume: (Boolean) -> Unit,
    onAutoPlayLive: (Boolean) -> Unit,
    onRememberLastLive: (Boolean) -> Unit,
    onShowControls: (Boolean) -> Unit,
    onAutoHideDelay: (ControlAutoHideDelay) -> Unit,
    onAutoRetry: (Boolean) -> Unit,
    onRetryAttempts: (Int) -> Unit,
    onVideoScaling: (VideoScalingMode) -> Unit,
) {
    val settings = state.playerSettings
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().testTag("player-settings-content"),
    ) {
        SettingsSection("PLAYBACK")
        BooleanSettingCard(
            title = "Auto Resume",
            description = "Use saved movie and episode progress for normal play.",
            checked = settings.autoResume,
            onClick = { onAutoResume(!settings.autoResume) },
        )
        BooleanSettingCard(
            title = "Auto Play Live Channel",
            description = "Start remembered live channel when Live TV opens.",
            checked = settings.autoPlayLiveChannel,
            onClick = { onAutoPlayLive(!settings.autoPlayLiveChannel) },
        )
        BooleanSettingCard(
            title = "Remember Last Live Channel",
            description = "Save last played channel identity per provider.",
            checked = settings.rememberLastLiveChannel,
            onClick = { onRememberLastLive(!settings.rememberLastLiveChannel) },
        )

        SettingsSection("CONTROLS")
        BooleanSettingCard(
            title = "Show Player Controls",
            description = "Show playback controls when overlay opens.",
            checked = settings.showPlayerControls,
            onClick = { onShowControls(!settings.showPlayerControls) },
        )
        ChoiceSettingRow(
            title = "Control Auto-Hide Delay",
            tagPrefix = "player-autohide",
            choices = ControlAutoHideDelay.entries.toList(),
            selected = settings.controlAutoHideDelay,
            label = { it.label },
            tagValue = {
                when (it) {
                    ControlAutoHideDelay.ThreeSeconds -> "3"
                    ControlAutoHideDelay.FiveSeconds -> "5"
                    ControlAutoHideDelay.EightSeconds -> "8"
                    ControlAutoHideDelay.Never -> "never"
                }
            },
            onSelect = onAutoHideDelay,
        )

        SettingsSection("RECOVERY")
        BooleanSettingCard(
            title = "Auto Retry Streams",
            description = "Retry recoverable player errors with bounded attempts.",
            checked = settings.autoRetryStreams,
            onClick = { onAutoRetry(!settings.autoRetryStreams) },
        )
        ChoiceSettingRow(
            title = "Retry Attempts",
            tagPrefix = "player-retry",
            choices = listOf(1, 2, 3),
            selected = settings.retryAttempts,
            label = { it.toString() },
            tagValue = { it.toString() },
            onSelect = onRetryAttempts,
            enabled = settings.autoRetryStreams,
        )

        SettingsSection("VIDEO")
        ChoiceSettingRow(
            title = "Video Scaling",
            tagPrefix = "player-scaling",
            choices = VideoScalingMode.entries.toList(),
            selected = settings.videoScalingMode,
            label = { it.label },
            tagValue = { it.persisted },
            onSelect = onVideoScaling,
        )
    }
}

@Composable
private fun SettingsSection(title: String) {
    SettingsHeading(title, when (title) {
        "CONTROLS" -> WatchioIconKind.InputMode
        "RECOVERY" -> WatchioIconKind.Updates
        "VIDEO" -> WatchioIconKind.StreamFormat
        else -> WatchioIconKind.Player
    })
}

@Composable
private fun BooleanSettingCard(title: String, description: String, checked: Boolean, onClick: () -> Unit) {
    SettingsRow(title, WatchioIconKind.Player,
        Modifier.testTag("player-setting-${title.lowercase().replace(" ", "-")}"),
        subtitle = description, checked = checked, onClick = onClick)
}

@Composable
internal fun <T : Any> ChoiceSettingRow(
    title: String,
    tagPrefix: String,
    choices: List<T>,
    selected: T?,
    label: (T) -> String,
    tagValue: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
    icon: WatchioIconKind = WatchioIconKind.Player,
) {
    var open by rememberSaveable(enabled) { mutableStateOf(false) }
    SettingsRow(title, icon, Modifier.testTag(tagPrefix), value = selected?.let(label) ?: "Default", enabled = enabled,
        expanded = open) { open = true }
    if (open) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { open = false }) {
            SettingsSurface {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsHeading(title, icon, ink = androidx.compose.material3.LocalContentColor.current)
                    val focus = remember { FocusRequester() }
                    val initial = remember { selected?.takeIf { it in choices } ?: choices.firstOrNull() }
                    choices.forEach { choice ->
                        SettingsRow(label(choice), icon, Modifier.testTag("$tagPrefix-${tagValue(choice)}")
                            .then(if (choice == initial) Modifier.focusRequester(focus) else Modifier),
                            chosen = choice == selected) {
                            open = false
                            onSelect(choice)
                        }
                    }
                    if (initial != null) LaunchedEffect(Unit) { focus.requestFocus() }
                }
            }
        }
    }
}

@Composable
internal fun EpgSettingsContent(
    state: SettingsUiState,
    onAutomaticContentRefresh: (Boolean) -> Unit = {},
    onEpgAutoRefresh: (Boolean) -> Unit,
    onEpgRefreshInterval: (EpgRefreshInterval) -> Unit,
    onRefreshEpgNow: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    SettingsHeading("CATALOGUE", WatchioIconKind.Updates)
    SettingsRow("Automatic Content Refresh", WatchioIconKind.Updates,
        Modifier.testTag("automatic-content-refresh"), checked = state.automaticContentRefreshEnabled) {
        onAutomaticContentRefresh(!state.automaticContentRefreshEnabled)
    }
    SettingsHeading("TV Guide / EPG", WatchioIconKind.Guide)
    SettingsRow("Auto Refresh", WatchioIconKind.Guide, Modifier.testTag("epg-auto-refresh"),
        checked = state.epgAutoRefreshEnabled) { onEpgAutoRefresh(!state.epgAutoRefreshEnabled) }
    ChoiceSettingRow("Refresh interval", "epg-interval", EpgRefreshInterval.entries, state.epgRefreshInterval,
        { it.label }, { it.name }, onEpgRefreshInterval, icon = WatchioIconKind.History)
    SettingsRow(if (state.epgRefreshing) "Refreshing..." else "Refresh Now", WatchioIconKind.Updates,
        subtitle = "Last successful refresh: ${formatEpgRefreshTime(state.lastSuccessfulEpgRefreshEpochMs)}",
        onClick = onRefreshEpgNow)
    state.epgRefreshMessage?.let { Text(it, color = colors.textPrimary) }
}

@Composable
internal fun ContentPreparationScreen(
    state: Preparation,
    retry: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val first = remember { FocusRequester() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp).testTag("content-preparation"),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeaderLogo(home = true, modifier = Modifier.widthIn(max = 210.dp).fillMaxWidth().aspectRatio(3f)) {
            Text("Watchio", color = colors.liveTvAccent, fontWeight = FontWeight.Bold)
        }
        Text(when {
            state.guideUnavailable -> "TV Guide unavailable"
            state.failed -> "Couldn’t finish setup"
            state.dueOnly -> "Updating content"
            else -> "Preparing your content"
        }, color = colors.textPrimary,
            style = LocalWatchioTypography.current.cardTitle)
        if (!state.failed) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(0.7f), color = colors.liveTvAccent)
        Text(if (state.dueOnly) state.stage else "${state.stage}  •  ${state.completed} of 5 steps complete", color = colors.textSecondary)
        if (state.counts.size == 3) {
            Text("Live TV  ${state.counts[0]}     Movies  ${state.counts[1]}     TV Shows  ${state.counts[2]}",
                color = colors.textPrimary)
        }
        if (state.failed) {
            Text(if (state.guideUnavailable) "Your catalogue is saved. Retry to finish updating the guide."
                else "Check your connection and available storage, then retry.", color = colors.textSecondary)
            WatchioFocusableCard("Retry", focusRequester = first, onClick = retry)
            LaunchedEffect(Unit) { first.requestFocus() }
        }
    }
}

@Composable
private fun ContentUpdateOptions(container: AppContainer) {
    val settings = container.settingsRepository
    val scope = rememberCoroutineScope()
    val colors = LocalWatchioColors.current
    val enabled by settings.automaticContentRefreshEnabled.collectAsStateWithLifecycle(initialValue = true)
    val hours by settings.refreshHours.collectAsStateWithLifecycle(initialValue = 24)
    val startup by settings.refreshOnStart.collectAsStateWithLifecycle(initialValue = false)
    val mobile by settings.refreshOnMobile.collectAsStateWithLifecycle(initialValue = false)
    val id by settings.selectedProviderId.collectAsStateWithLifecycle(initialValue = null)
    var work by remember(id) { mutableStateOf<Preparation?>(null) }
    @Composable fun toggle(title: String, tag: String, value: Boolean, update: suspend (Boolean) -> Unit) {
        SettingsRow(title, WatchioIconKind.Updates, Modifier.testTag(tag), checked = value) {
            scope.launch { update(!value) }
        }
    }
    id?.let { provider ->
        val type = LocalWatchioTypography.current
        @Composable
        fun Status(modifier: Modifier) {
            WatchioCard(
                modifier = modifier.testTag("sync-status"),
                accent = colors.seriesAccent,
                minWidth = 0.dp,
                minHeight = 0.dp,
                contentDescription = "Last sync",
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth().background(colors.surfaceCard.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 8.dp)) {
                    val inline = maxWidth >= 540.dp
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        SettingsHeading("LAST SYNC", WatchioIconKind.Updates)
                        syncSections.forEachIndexed { index, section ->
                            val time by remember(provider, section) { settings.observeSectionRefreshEpochMs(provider, section) }
                                .collectAsStateWithLifecycle(initialValue = null)
                            val next = if (enabled) nextRefresh(time, hours)?.let(::formatEpgRefreshTime) ?: "When available" else "Manual"
                            val label = listOf("Live TV", "Movies", "TV Shows")[index]
                            val lastText = "Last: ${formatEpgRefreshTime(time)}"
                            val nextText = "Next: $next"
                            if (index > 0) HorizontalDivider(color = colors.textPrimary.copy(alpha = 0.12f))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(label, Modifier.weight(1f), color = colors.textPrimary, style = type.body, fontWeight = FontWeight.Medium)
                                if (inline) {
                                    Text(lastText, Modifier.weight(2.2f), color = colors.textSecondary, style = type.body)
                                    Text(nextText, Modifier.weight(2.2f), color = colors.textSecondary, style = type.body)
                                } else {
                                    Column(Modifier.weight(2.5f)) {
                                        Text(lastText, color = colors.textSecondary, style = type.body)
                                        Text(nextText, color = colors.textSecondary, style = type.body)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        @Composable
        fun UpdateAction(modifier: Modifier) {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val current = work
                if (current == null || current.ready || current.failed) {
                    SettingsRow("Update all content now", WatchioIconKind.Updates, onClick = {
                        if (work == null || work?.ready == true || work?.failed == true) {
                            work = Preparation()
                            scope.launch { container.contentSync.prepare(provider, manual = true) { work = it } }
                        }
                    })
                }
                if (current != null) Text(if (current.failed) "Update failed at ${current.stage}. Try again." else current.stage,
                    color = colors.textSecondary)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 820.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Status(Modifier.weight(1f))
                    UpdateAction(Modifier.widthIn(max = 228.dp))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Status(Modifier.fillMaxWidth())
                    UpdateAction(Modifier.fillMaxWidth())
                }
            }
        }
    }
    SettingsHeading("SCHEDULE", WatchioIconKind.History)
    toggle("Automatic content updates", "sync-auto", enabled, settings::setAutomaticContentRefreshEnabled)
    ChoiceSettingRow("Refresh interval", "sync-hours", listOf(6, 12, 24, 48), hours,
        { "${it}h" }, { it.toString() }, { scope.launch { settings.setRefreshHours(it) } }, enabled, WatchioIconKind.History)
    toggle("Refresh on app startup", "sync-start", startup, settings::setRefreshOnStart)
    toggle("Automatic updates over mobile data", "sync-mobile", mobile, settings::setRefreshOnMobile)
    Text("Automatic catalogue updates wait for playback to finish. Manage guide timing in EPG Settings.",
        color = colors.textSecondary)
}

internal enum class SettingsGroup(val label: String, val summary: String, vararg val tags: String) {
    Accounts("Accounts", "Providers, account and Quick Login",
        "settings-provider-management", "settings-account-information", "settings-quick-login"),
    Playback("Playback", "Player and stream format", "settings-player-settings", "settings-stream-format"),
    Content("Content", "EPG, updates and sports", "settings-epg-settings", "settings-content-updates", "settings-football-data"),
    Preferences("Preferences", "Input, appearance, general and time", "settings-input-mode", "settings-appearance", "settings-general", "settings-time"),
    Parental("Parental Controls", "Restrict content and settings", "settings-parental-controls"),
    System("System", "Backup, updates and integrations", "settings-backup-restore", "settings-check-updates", "settings-integrations"),
}

private data class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: WatchioIconKind,
    val accent: Color,
    val onClick: () -> Unit,
    val testTag: String,
)

private fun formatEpgRefreshTime(epochMs: Long?): String {
    epochMs ?: return "Never"
    return DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
        .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
}

private fun InputMode.label(): String = when (this) {
    InputMode.Auto -> "Auto"
    InputMode.TvRemote -> "TV Remote"
    InputMode.Touch -> "Touch"
}

private fun StreamFormat.label(): String = when (this) {
    StreamFormat.Auto -> "AUTO"
    StreamFormat.Ts -> "TS"
    StreamFormat.Hls -> "HLS"
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
private fun providersFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProviderManagementViewModel(
                providerRepository = container.providerRepository,
                settingsRepository = container.settingsRepository,
                xtreamRepository = container.xtreamRepository,
                m3uRepository = container.m3uRepository,
                endpointManager = container.endpointManager,
                catalogRefreshCoordinator = container.catalogRefreshCoordinator,
                hasPlayableDownloads = container.offlineMovieDownloadRepository::hasPlayableDownloads,
                stopPlayback = container.playerManager::stop,
                invalidateProviderState = { providerId ->
                    container.moviesRepository.invalidateCache(providerId)
                    container.seriesRepository.invalidateCache(providerId)
                    container.searchRepository.invalidate(providerId)
                    container.sportsRepository.invalidateProviderChannelCache(providerId)
                },
            ) as T
        }
    }

private fun settingsFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(container.settingsRepository, container.epgRefreshCoordinator) as T
        }
    }

private fun appearanceFactory(container: AppContainer): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppearanceViewModel(container.settingsRepository) as T
    }

private fun liveTvFactory(container: AppContainer, initialChannel: LiveTvChannel? = null, searchChannel: Array<String>? = null): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LiveTvViewModel(
                liveTvRepository = container.liveTvRepository,
                favoritesRepository = container.favoritesRepository,
                historyRepository = container.historyRepository,
                settingsRepository = container.settingsRepository,
                epgRefreshCoordinator = container.epgRefreshCoordinator,
                playerManager = container.playerManager,
                clock = SystemWatchioClock,
                initialChannel = initialChannel,
                searchChannel = searchChannel,
                searchRepository = container.searchRepository,
                catalogRefreshCoordinator = container.catalogRefreshCoordinator,
            ) as T
        }
    }

private fun formatEpochToTime(epochMs: Long?, clockPattern: String): String? {
    if (epochMs == null || epochMs <= 0L) return null
    return try {
        DateTimeFormatter.ofPattern(clockPattern)
            .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
    } catch (_: Exception) {
        null
    }
}
