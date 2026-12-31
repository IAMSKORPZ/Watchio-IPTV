package com.iamskorpz.watchioiptv.feature.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioAppearance
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import com.iamskorpz.watchioiptv.ui.theme.toComposeColor
import com.iamskorpz.watchioiptv.ui.theme.newYearHomeTrim
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import com.iamskorpz.watchioiptv.data.live.LiveTvCategory
import com.iamskorpz.watchioiptv.data.live.LiveTvChannel
import com.iamskorpz.watchioiptv.data.live.LiveTvNowNext
import com.iamskorpz.watchioiptv.data.library.WatchioSearchResult
import com.iamskorpz.watchioiptv.domain.repository.ControlAutoHideDelay
import com.iamskorpz.watchioiptv.domain.repository.PlayerSettings
import com.iamskorpz.watchioiptv.ui.components.WatchioButton
import com.iamskorpz.watchioiptv.ui.components.WatchioButtonVariant
import com.iamskorpz.watchioiptv.ui.components.WatchioCard
import com.iamskorpz.watchioiptv.ui.components.WatchioSurfaceRole
import com.iamskorpz.watchioiptv.ui.icons.WatchioIcon
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconColors
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconKind
import com.iamskorpz.watchioiptv.ui.components.WatchioFocusableCard
import com.iamskorpz.watchioiptv.ui.components.WatchioSearchTextField
import com.iamskorpz.watchioiptv.ui.components.WatchioPageHeader
import com.iamskorpz.watchioiptv.ui.components.rememberCategorySidebar
import com.iamskorpz.watchioiptv.ui.components.WatchioPlayerSurface
import com.iamskorpz.watchioiptv.ui.components.UnifiedSearchLayout
import com.iamskorpz.watchioiptv.ui.components.UnifiedSearchOverlay
import com.iamskorpz.watchioiptv.ui.focus.CategoryContentFocusTransferEffect
import com.iamskorpz.watchioiptv.ui.focus.optionsKeyGuard
import androidx.compose.ui.focus.focusProperties as categoryFocusProperties
import com.iamskorpz.watchioiptv.ui.focus.rememberCategoryContentFocusTransferState
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioColors
import com.iamskorpz.watchioiptv.ui.theme.watchioScreenBackgroundColor
import com.iamskorpz.watchioiptv.ui.theme.BrowseLayer
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun LiveTvScreen(
    uiState: LiveTvUiState,
    playerState: WatchioPlayerState,
    playerManager: WatchioPlayerManager,
    onCategory: (LiveTvCategory) -> Unit,
    onCategorySearch: (String) -> Unit,
    onLiveSearch: (String) -> Unit,
    onChannel: (LiveTvChannel) -> Unit,
    onChannelBrowsed: (LiveTvChannel) -> Unit = {},
    onFavorite: (LiveTvChannel) -> Unit,
    onRetry: () -> Unit,
    onRefreshEpg: () -> Unit,
    onFullscreen: () -> Unit,
    onBack: () -> Unit,
    onSearchChannel: (String) -> Unit = {},
    returningFromPlayer: Boolean = false,
) {
    val colors = LocalWatchioColors.current
    val sidebar = rememberCategorySidebar()
    val firstCategoryFocus = sidebar.leftTarget
    val contentFocus = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    var initialFocusRequested by remember { mutableStateOf(false) }
    var restoreRow by remember { mutableStateOf(false) }
    val contentFocusTransfer = rememberCategoryContentFocusTransferState()
    var liveSearchVisible by remember { mutableStateOf(false) }
    var optionsChannel by remember { mutableStateOf<LiveTvChannel?>(null) }
    var isLongBackHandled by remember { mutableStateOf(false) }

    if (uiState.loading) {
        Box(Modifier.fillMaxSize().background(watchioScreenBackgroundColor()), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.liveTvAccent)
        }
        return
    }
    LaunchedEffect(uiState.categories, uiState.selectedCategory?.id, inputModeManager.inputMode) {
        if (!initialFocusRequested && uiState.categories.isNotEmpty() &&
            (returningFromPlayer || inputModeManager.inputMode == InputMode.Keyboard)
        ) {
            if (uiState.channels.any { it.id == uiState.selectedChannel?.id }) {
                restoreRow = true
                initialFocusRequested = true
            } else initialFocusRequested = firstCategoryFocus.requestFocus()
        }
    }
    CategoryContentFocusTransferEffect(
        state = contentFocusTransfer,
        selectedCategoryId = uiState.selectedCategory?.id,
        targetContentId = uiState.selectedChannel?.id ?: uiState.channels.firstOrNull()?.id,
        targetFocusRequester = contentFocus,
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(watchioScreenBackgroundColor())
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("live-tv-screen")
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Back || event.key == Key.Escape) {
                    val nativeEvent = event.nativeKeyEvent
                    if (event.type == KeyEventType.KeyDown) {
                        val hasActivePreview = uiState.playingChannel != null &&
                            (playerState is WatchioPlayerState.Playing ||
                             playerState is WatchioPlayerState.Buffering ||
                             playerState is WatchioPlayerState.Connecting ||
                             playerState is WatchioPlayerState.Recovering)
                        if (hasActivePreview && (nativeEvent.isLongPress || nativeEvent.repeatCount >= 1)) {
                            if (!isLongBackHandled) {
                                isLongBackHandled = true
                                onFullscreen()
                            }
                            return@onPreviewKeyEvent true
                        }
                    } else if (event.type == KeyEventType.KeyUp) {
                        if (isLongBackHandled) {
                            isLongBackHandled = false
                            return@onPreviewKeyEvent true
                        }
                        if (liveSearchVisible) {
                            liveSearchVisible = false
                            onLiveSearch("")
                        } else {
                            onBack()
                        }
                        return@onPreviewKeyEvent true
                    }
                }
                false
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            LiveHeader(
                sidebar = sidebar,
                onSearchVisible = {
                    onLiveSearch("")
                    liveSearchVisible = true
                },
                onRefreshEpg = onRefreshEpg,
                onBack = onBack,
            )
            if (liveSearchVisible) {
                UnifiedSearchOverlay(
                    title = "Search channels",
                    query = uiState.liveSearchQuery,
                    results = if (uiState.liveSearchQuery.isBlank()) emptyList() else uiState.liveSearchResults,
                    loading = uiState.liveSearchLoading,
                    layout = UnifiedSearchLayout.Channels,
                    testTagPrefix = "live-search",
                    onQuery = onLiveSearch,
                    metadata = { result ->
                        val guide = uiState.channelProgrammes[result.contentId]
                        listOfNotNull(
                            guide?.currentTitle?.let { "Now: $it" },
                            guide?.nextTitle?.let { "Next: $it" },
                        )
                    },
                    onResult = { result ->
                        liveSearchVisible = false
                        onLiveSearch("")
                        if (result.contentId != uiState.selectedChannel?.id) onSearchChannel(result.contentId)
                    },
                    onDismiss = {
                        liveSearchVisible = false
                        onLiveSearch("")
                    },
                )
            }
            optionsChannel?.let { channel ->
                ChannelOptionsDialog(
                    channel = channel,
                    nowNext = if (channel.id == uiState.selectedChannel?.id) uiState.nowNext else LiveTvNowNext(null, null, 0f),
                    showRetry = playerState is WatchioPlayerState.Failed && channel.id == uiState.selectedChannel?.id,
                    onFavorite = { onFavorite(channel) },
                    onRetry = onRetry,
                    onDismiss = { optionsChannel = null },
                )
            }
            uiState.errorMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = colors.liveTvAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compact = maxWidth < 980.dp
                val gap = if (compact) 10.dp else 14.dp
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    sidebar.Rail {
                        CategoryPanel(
                            state = uiState,
                            firstFocus = firstCategoryFocus,
                            onCategory = { category, categoryWasFocused ->
                                initialFocusRequested = true
                                contentFocusTransfer.onCategoryActivated(category.id, categoryWasFocused)
                                onCategory(category)
                            },
                            modifier = Modifier.weight(if (compact) 0.22f else 0.22f).fillMaxHeight(),
                        )
                    }
                    ChannelListPanel(
                        restoreRow = restoreRow,
                        onRestored = { restoreRow = false },
                        channels = uiState.channels,
                        programmes = uiState.channelProgrammes,
                        selectedChannel = uiState.selectedChannel,
                        initialScrollIndex = uiState.initialScrollIndex,
                        onChannel = { channel ->
                            val playing = uiState.playingChannel
                            if (playing != null && playing.providerId == channel.providerId && playing.id == channel.id &&
                                playerState !is WatchioPlayerState.Idle && playerState !is WatchioPlayerState.Released
                            ) onFullscreen() else onChannel(channel)
                        },
                        onChannelOptions = { optionsChannel = it },
                        onChannelBrowsed = onChannelBrowsed,
                        contentFocus = contentFocus,
                        categoryFocus = firstCategoryFocus,
                        modifier = Modifier.weight(if (compact) 0.28f else 0.28f).fillMaxHeight(),
                    )
                    RightLivePanel(
                        uiState = uiState,
                        playerState = playerState,
                        playerManager = playerManager,
                        compact = compact,
                        onFullscreen = {
                            if (uiState.playingChannel != null) onFullscreen()
                            else uiState.selectedChannel?.let(onChannel)
                        },
                        onRetry = onRetry,
                        onRefreshEpg = onRefreshEpg,
                        modifier = Modifier.weight(if (compact) 0.50f else 0.50f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveHeader(
    sidebar: com.iamskorpz.watchioiptv.ui.components.CategorySidebar,
    onSearchVisible: () -> Unit,
    onRefreshEpg: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    WatchioPageHeader(title = "LIVE TV", onBack = onBack, testTagPrefix = "live", sidebar = sidebar) {
        LiveSearchIconButton(
            accent = colors.seriesAccent,
            onClick = onSearchVisible,
            modifier = Modifier.testTag("live-search"),
        )
        LiveMoreButton(
            accent = colors.liveTvAccent,
            onClick = onRefreshEpg,
            modifier = Modifier.testTag("live-more"),
        )
    }
}

/**
 * Compact Search icon button for the Live TV header (Phase 14.2H.6).
 * Matches the 44x44dp square icon button from Movies and Series.
 */
@Composable
private fun LiveSearchIconButton(accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        modifier = modifier
            .size(44.dp)
            .semantics { onClick(label = "Search Live TV") { onClick(); true } },
        surfaceRole = WatchioSurfaceRole.Control,
        accent = accent,
        minWidth = 44.dp,
        minHeight = 44.dp,
        contentDescription = "Search Live TV",
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            WatchioIcon(WatchioIconKind.Search, WatchioIconColors.Search, Modifier.size(20.dp))
        }
    }
}

/**
 * Compact three-dot More button for the Live TV header (Phase 14.2H.6).
 * Renders a vertical ⋮ ellipsis (Unicode 22EE) — matches Movies and Series header.
 */
@Composable
private fun LiveMoreButton(accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        modifier = modifier
            .size(44.dp)
            .semantics { onClick(label = "More Live TV Options") { onClick(); true } },
        surfaceRole = WatchioSurfaceRole.Control,
        accent = accent,
        minWidth = 44.dp,
        minHeight = 44.dp,
        contentDescription = "More Live TV Options",
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(20.dp)) {
                val dotRadius = size.width * 0.12f
                val cx = size.width / 2f
                val topY = size.height * 0.18f
                val midY = size.height * 0.50f
                val botY = size.height * 0.82f
                drawCircle(colors.textPrimary, dotRadius, androidx.compose.ui.geometry.Offset(cx, topY))
                drawCircle(colors.textPrimary, dotRadius, androidx.compose.ui.geometry.Offset(cx, midY))
                drawCircle(colors.textPrimary, dotRadius, androidx.compose.ui.geometry.Offset(cx, botY))
            }
        }
    }
}

@Composable
private fun LiveChannelSearchOverlay(
    query: String,
    results: List<LiveTvChannel>,
    selectedChannel: LiveTvChannel?,
    onSearch: (String) -> Unit,
    onSelect: (LiveTvChannel) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .imePadding()
                .testTag("live-search-overlay"),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val compact = maxWidth < 900.dp
            WatchioCard(
                modifier = Modifier
                    .fillMaxWidth(if (compact) 0.96f else 0.72f)
                    .fillMaxHeight(if (compact) 0.98f else 0.82f)
                    .testTag("live-search-panel"),
                surfaceRole = WatchioSurfaceRole.Panel,
                accent = colors.liveTvAccent,
                minWidth = 0.dp,
                minHeight = 0.dp,
            ) {
                Column(
                    Modifier.fillMaxSize().padding(if (compact) 8.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 12.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(if (compact) 36.dp else 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Search channels", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(if (compact) 36.dp else 48.dp).testTag("live-search-close"),
                        ) { Text("Close") }
                    }
                    WatchioSearchTextField(
                        value = query,
                        onValueChange = onSearch,
                        label = "Search channels",
                        testTag = "live-search-field",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.height(if (compact) 36.dp else 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { onSearch("") },
                            modifier = Modifier.height(if (compact) 36.dp else 48.dp).testTag("live-search-clear"),
                        ) { Text("Clear") }
                        Text(
                            text = if (query.isBlank()) "Type to search channels" else "${results.size} results",
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    LazyColumn(Modifier.fillMaxSize().testTag("live-search-results")) {
                        items(results.take(100), key = { it.id }) { channel ->
                            SearchResultRow(
                                channel = channel,
                                selected = channel.id == selectedChannel?.id,
                                onClick = { onSelect(channel) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(channel: LiveTvChannel, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .testTag("live-search-result"),
        accent = if (selected) colors.liveTvAccent else colors.focusGlow,
        selected = selected,
        minWidth = 0.dp,
        minHeight = 58.dp,
        contentDescription = channel.name,
        onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogo(channel.logoUrl)
            Text(
                channel.name,
                color = colors.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CategoryPanel(
    state: LiveTvUiState,
    firstFocus: FocusRequester,
    onCategory: (LiveTvCategory, Boolean) -> Unit,
    modifier: Modifier,
) {
    val colors = LocalWatchioColors.current
    val visible = state.categories
    val listState = rememberLazyListState()
    LaunchedEffect(state.selectedCategory?.id) {
        val index = visible.indexOfFirst { it.id == state.selectedCategory?.id }
        if (index > 0) {
            listState.scrollToItem((index - 1).coerceAtLeast(0))
        }
    }
    WatchioCard(browseLayer = BrowseLayer.OuterPanel, modifier = modifier.testTag("live-category-panel"), surfaceRole = WatchioSurfaceRole.Panel, accent = colors.liveTvAccent, minWidth = 0.dp, minHeight = 0.dp) {
        Column(Modifier.fillMaxSize().padding(7.dp)) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag("live-categories")) {
                itemsIndexed(visible, key = { _, item -> item.id }) { index, category ->
                    val isSelected = category.id == state.selectedCategory?.id
                    val isDefaultFocus = if (state.selectedCategory != null) isSelected else index == 0
                    CategoryRow(
                        category = category,
                        selected = isSelected,
                        onClick = { categoryWasFocused -> onCategory(category, categoryWasFocused) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                            .then(if (isDefaultFocus) Modifier.focusRequester(firstFocus) else Modifier)
                            .testTag(categoryTag(category)),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(category: LiveTvCategory, selected: Boolean, onClick: (Boolean) -> Unit, modifier: Modifier) {
    val colors = LocalWatchioColors.current
    var categoryHasFocus by remember(category.id) { mutableStateOf(false) }
    WatchioCard(
        browseLayer = BrowseLayer.Row,
        modifier = modifier.onFocusChanged { categoryHasFocus = it.hasFocus },
        accent = if (selected) colors.liveTvAccent else colors.focusGlow,
        selected = selected,
        minWidth = 0.dp,
        minHeight = 46.dp,
        contentDescription = category.name,
        focusedBackgroundAlpha = 0.04f,
        onClick = { onClick(categoryHasFocus) },
    ) {
        Text(
            category.name,
            color = colors.textPrimary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun ChannelListPanel(
    categoryFocus: FocusRequester,
    restoreRow: Boolean,
    onRestored: () -> Unit,
    channels: List<LiveTvChannel>,
    programmes: Map<String, LiveTvNowNext>,
    selectedChannel: LiveTvChannel?,
    initialScrollIndex: Int,
    onChannel: (LiveTvChannel) -> Unit,
    onChannelOptions: (LiveTvChannel) -> Unit,
    onChannelBrowsed: (LiveTvChannel) -> Unit,
    contentFocus: FocusRequester,
    modifier: Modifier,
) {
    val colors = LocalWatchioColors.current
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (initialScrollIndex - 1).coerceAtLeast(0),
    )

    LaunchedEffect(selectedChannel?.id) {
        val targetIndex = channels.indexOfFirst { it.id == selectedChannel?.id }
        if (targetIndex >= 0) {
            val visibleStart = listState.firstVisibleItemIndex
            val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            if (targetIndex < visibleStart || targetIndex >= visibleStart + visibleCount) {
                listState.scrollToItem((targetIndex - 1).coerceAtLeast(0))
            }
        }
    }

    WatchioCard(browseLayer = BrowseLayer.OuterPanel, modifier = modifier.testTag("live-channel-list"), surfaceRole = WatchioSurfaceRole.Panel, accent = colors.seriesAccent, minWidth = 0.dp, minHeight = 0.dp) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(10.dp).testTag("live-channels"),
        ) {
            itemsIndexed(channels, key = { _, item -> item.id }) { index, channel ->
                if (restoreRow && channel.id == selectedChannel?.id) {
                    LaunchedEffect(channel.id) {
                        contentFocus.requestFocus()
                        onRestored()
                    }
                }
                ChannelRow(
                    channel = channel,
                    guide = programmes[channel.id],
                    channelNumber = (index + 1).toString(),
                    selected = channel.id == selectedChannel?.id,
                    onChannel = onChannel,
                    onChannelOptions = onChannelOptions,
                    onChannelBrowsed = onChannelBrowsed,
                    modifier = Modifier.categoryFocusProperties { left = categoryFocus }.then(
                        if (channel.id == (selectedChannel?.id ?: channels.firstOrNull()?.id)) Modifier.focusRequester(contentFocus) else Modifier,
                    ),
                )
            }
        }
    }
}

@Composable
private fun RightLivePanel(
    uiState: LiveTvUiState,
    playerState: WatchioPlayerState,
    playerManager: WatchioPlayerManager,
    compact: Boolean,
    onFullscreen: () -> Unit,
    onRetry: () -> Unit,
    onRefreshEpg: () -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier) {
        val compactTopRowHeight = (maxWidth * 0.68f * 9f / 16f)
            .coerceAtLeast(112.dp)
            .coerceAtMost(maxHeight * 0.56f)
        val panelGap = if (compact) 8.dp else 12.dp
        val appearance = LocalWatchioAppearance.current
        val radius = appearance.surfaces.cornerRadiusDp.dp
        val shape = RoundedCornerShape(radius)
        val frame = Modifier.clip(shape).then(
            if (appearance.id == WatchioBuiltInThemes.NewYearsEve.id)
                Modifier.newYearHomeTrim(true, radius, sparkles = false)
            else Modifier.border(appearance.surfaces.outlineWidthDp.dp.coerceAtLeast(1.dp),
                appearance.surfaces.outlineColor.toComposeColor(), shape)
        )
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(panelGap)) {
            if (compact) {
                Row(
                    Modifier.fillMaxWidth().height(compactTopRowHeight),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WatchioPlayerSurface(
                        playerManager = playerManager,
                        playerState = playerState,
                        modifier = Modifier.weight(0.68f).fillMaxHeight().then(frame).testTag("live-preview"),
                        onClick = if (uiState.selectedChannel == null) ({}) else onFullscreen,
                        useFitScaling = true,
                    )
                    ChannelInfoCard(
                        uiState = uiState,
                        playerState = playerState,
                        onFullscreen = onFullscreen,
                        onRetry = onRetry,
                        showActions = false,
                        compact = true,
                        modifier = Modifier.weight(0.32f).fillMaxHeight().testTag("live-channel-info"),
                    )
                }
                EpgPanel(
                    uiState = uiState,
                    compact = true,
                    onRefreshEpg = onRefreshEpg,
                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("live-epg-panel"),
                )
            } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WatchioPlayerSurface(
                    playerManager = playerManager,
                    playerState = playerState,
                    modifier = Modifier.weight(1.35f).aspectRatio(16f / 9f).then(frame).testTag("live-preview"),
                    onClick = onFullscreen,
                    useFitScaling = true,
                )
                ChannelInfoCard(
                    uiState = uiState,
                    playerState = playerState,
                    onFullscreen = onFullscreen,
                    onRetry = onRetry,
                    showActions = true,
                    compact = false,
                    modifier = Modifier.weight(0.95f).testTag("live-channel-info"),
                )
            }
            EpgPanel(
                uiState = uiState,
                compact = false,
                onRefreshEpg = onRefreshEpg,
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("live-epg-panel"),
            )
            }
        }
    }
}

@Composable
private fun ChannelInfoCard(
    uiState: LiveTvUiState,
    playerState: WatchioPlayerState,
    onFullscreen: () -> Unit,
    onRetry: () -> Unit,
    showActions: Boolean,
    compact: Boolean,
    modifier: Modifier,
) {
    val colors = LocalWatchioColors.current
    val channel = uiState.browsedChannel ?: uiState.selectedChannel
    val range = programmeTimeRange(uiState.nowNext.currentStartEpochMs, uiState.nowNext.currentEndEpochMs)
    WatchioCard(browseLayer = BrowseLayer.OuterPanel, modifier = modifier, accent = colors.liveTvAccent, minWidth = 0.dp, minHeight = 0.dp) {
        Column(
            Modifier.fillMaxSize().padding(if (compact) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 7.dp),
        ) {
            Text("LIVE TV", color = colors.liveTvAccent, fontWeight = FontWeight.Bold, maxLines = 1)
            if (channel == null) {
                Text("No channel selected", color = colors.textPrimary, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(channel.name, color = colors.textPrimary, fontWeight = FontWeight.Bold, maxLines = if (compact) 3 else 2, overflow = TextOverflow.Ellipsis)
                    if (!compact) {
                        Text(uiState.nowNext.currentTitle ?: "No programme information", color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (range.isNotBlank()) Text(range, color = colors.textSecondary, maxLines = 1)
                        if (range.isNotBlank()) LinearProgressIndicator(
                            progress = { uiState.nowNext.progress },
                            color = colors.liveTvAccent,
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                        )
                        uiState.nowNext.nextTitle?.let {
                            Text("Next: $it", color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpgPanel(uiState: LiveTvUiState, compact: Boolean, onRefreshEpg: () -> Unit, modifier: Modifier) {
    val colors = LocalWatchioColors.current
    WatchioCard(browseLayer = BrowseLayer.OuterPanel, modifier = modifier, surfaceRole = WatchioSurfaceRole.Panel, accent = colors.seriesAccent, minWidth = 0.dp, minHeight = 0.dp) {
        val guide = uiState.nowNext
        if (guide.currentTitle != null && (uiState.browsedChannel ?: uiState.selectedChannel) != null) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val size = ((maxHeight.value - 16f) / 5f).coerceIn(10f, 16f)
                Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceEvenly) {
                    Text("CURRENT PROGRAMME", fontSize = size.sp, lineHeight = (size * 1.2f).sp,
                        color = colors.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                    @Composable fun slot(label: String, time: String, title: String) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(label, color = if (label == "NOW") colors.liveTvAccent else colors.textSecondary,
                                fontSize = size.sp, lineHeight = (size * 1.2f).sp, maxLines = 1, fontWeight = FontWeight.Bold)
                            if (time.isNotBlank()) Text(time, color = colors.textSecondary,
                                fontSize = size.sp, lineHeight = (size * 1.2f).sp, maxLines = 1)
                            Text(title, color = colors.textPrimary, fontSize = size.sp, lineHeight = (size * 1.2f).sp,
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val range = programmeTimeRange(guide.currentStartEpochMs, guide.currentEndEpochMs)
                    slot("NOW", range, guide.currentTitle)
                    if (range.isNotBlank()) LinearProgressIndicator(progress = { guide.progress }, color = colors.liveTvAccent,
                        modifier = Modifier.fillMaxWidth().height(3.dp))
                    guide.nextTitle?.let { slot("NEXT", formatStartTime(guide.nextStartEpochMs), it) }
                    guide.laterTitle?.let { slot("LATER", formatStartTime(guide.laterStartEpochMs), it) }
                }
            }
            return@WatchioCard
        }
        Column(Modifier.fillMaxSize().padding(if (compact) 12.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
            val channel = uiState.browsedChannel ?: uiState.selectedChannel
            Text("CURRENT PROGRAMME", color = colors.textPrimary, fontWeight = FontWeight.Bold)
            if (channel == null) {
                Text("No programme selected", color = colors.textSecondary)
            } else if (uiState.nowNext.currentTitle == null) {
                Text("No programme information", color = colors.textSecondary)
                uiState.epgRefreshMessage?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (compact) {
                    TextButton(onClick = onRefreshEpg, modifier = Modifier.testTag("live-refresh-epg")) {
                        Text(if (uiState.epgRefreshing) "Refreshing..." else "Refresh EPG")
                    }
                } else {
                    WatchioButton(
                        text = if (uiState.epgRefreshing) "Refreshing..." else "Refresh EPG",
                        onClick = onRefreshEpg,
                        loading = uiState.epgRefreshing,
                        variant = WatchioButtonVariant.Secondary,
                        modifier = Modifier.testTag("live-refresh-epg"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelOptionsDialog(
    channel: LiveTvChannel,
    nowNext: LiveTvNowNext,
    showRetry: Boolean,
    onFavorite: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = optionsKeyGuard(),
        title = { Text("Channel Options") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(channel.name, fontWeight = FontWeight.Bold)
                Text(nowNext.currentTitle ?: "No programme information available.")
                val range = programmeTimeRange(nowNext.currentStartEpochMs, nowNext.currentEndEpochMs)
                if (range.isNotBlank()) Text(range)
                nowNext.currentDescription?.takeIf { it.isNotBlank() }?.let { Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                nowNext.nextTitle?.let {
                    val nextTime = formatStartTime(nowNext.nextStartEpochMs)
                    val label = if (nextTime.isNotBlank()) "Next: $nextTime • $it" else "Next: $it"
                    Text(label)
                }
                nowNext.laterTitle?.let {
                    val laterTime = formatStartTime(nowNext.laterStartEpochMs)
                    val label = if (laterTime.isNotBlank()) "Later: $laterTime • $it" else "Later: $it"
                    Text(label)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onFavorite()
                onDismiss()
            }) {
                Text(if (channel.isFavorite) "Remove from Favourites" else "Add to Favourites")
            }
        },
        dismissButton = {
            Row {
                if (showRetry) {
                    TextButton(onClick = {
                        onRetry()
                        onDismiss()
                    }) { Text("Retry Stream") }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
fun FullscreenPlayerScreen(
    playerState: WatchioPlayerState,
    playerSettings: PlayerSettings,
    playerManager: WatchioPlayerManager,
    onPlayPause: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    var controlsVisible by remember { mutableStateOf(true) }
    val firstFocus = remember { FocusRequester() }
    val surfaceFocus = remember { FocusRequester() }
    BackHandler(onBack = onClose)
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            firstFocus.requestFocus()
            if (playerSettings.controlAutoHideDelay != ControlAutoHideDelay.Never) {
                delay(playerSettings.controlAutoHideDelay.seconds * 1_000L)
                controlsVisible = false
                surfaceFocus.requestFocus()
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("live-fullscreen")
            .focusRequester(surfaceFocus)
            .focusable()
            .clickable { controlsVisible = !controlsVisible }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
                        controlsVisible = true
                        true
                    }
                    Key.Escape, Key.Back -> {
                        onClose()
                        true
                    }
                    else -> false
                }
            },
    ) {
        WatchioPlayerSurface(
            playerManager = playerManager,
            playerState = playerState,
            modifier = Modifier.fillMaxSize(),
            onClick = { controlsVisible = !controlsVisible },
        )
        if (controlsVisible && playerSettings.showPlayerControls) {
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(28.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WatchioFocusableCard(
                    title = if (playerState is WatchioPlayerState.Playing) "Pause" else "Play",
                    accent = LocalWatchioColors.current.liveTvAccent,
                    onClick = onPlayPause,
                    modifier = Modifier.focusRequester(firstFocus),
                )
                WatchioFocusableCard("Retry", accent = LocalWatchioColors.current.seriesAccent, onClick = onRetry)
                WatchioFocusableCard("Back", accent = LocalWatchioColors.current.focusGlow, onClick = onClose)
            }
        } else if (controlsVisible) {
            WatchioFocusableCard(
                title = if (playerState is WatchioPlayerState.Playing) "Pause" else "Play",
                accent = LocalWatchioColors.current.liveTvAccent,
                onClick = onPlayPause,
                modifier = Modifier.align(Alignment.BottomCenter).padding(28.dp).focusRequester(firstFocus),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(
    channel: LiveTvChannel,
    guide: LiveTvNowNext?,
    channelNumber: String,
    selected: Boolean,
    onChannel: (LiveTvChannel) -> Unit,
    onChannelOptions: (LiveTvChannel) -> Unit,
    onChannelBrowsed: (LiveTvChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        browseLayer = BrowseLayer.Row,
        accent = if (selected) colors.liveTvAccent else colors.focusGlow,
        selected = selected,
        minWidth = 0.dp,
        minHeight = 52.dp,
        contentDescription = channel.name,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .onFocusChanged { if (it.isFocused) onChannelBrowsed(channel) }
            .testTag("live-channel-card"),
        // Keep the combined click focus target inside WatchioCard's focus observer.
        interactionModifier = Modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onChannel(channel) },
                onLongClick = { onChannelOptions(channel) },
                onLongClickLabel = "Channel Options",
            ),
    ) { focused ->
        Row(
            Modifier.fillMaxWidth()
                .then(if (selected && focused) Modifier.background(colors.selectedCardSurface) else Modifier)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogo(channel.logoUrl)
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val settings = com.iamskorpz.watchioiptv.LocalGeneral.current
                    if (settings.channelNumbers) Text(
                        text = channelNumber,
                        modifier = Modifier.testTag("live-channel-number"),
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Column(Modifier.weight(1f, fill = false)) {
                        val current = guide?.currentTitle?.takeIf { settings.channelGuide }
                        val nameSize = if (channel.name.length > 24) 13.sp else 15.sp
                        Text(channel.name, color = colors.textPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = nameSize, lineHeight = nameSize * 1.2f, softWrap = true)
                        if (current != null) {
                            val next = guide.nextTitle?.takeIf { settings.fullGuide }
                            Text(if (next == null) current else "$current · Next: $next",
                                color = colors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (channel.isFavorite) {
                        Text("★", color = colors.liveTvAccent, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelLogo(url: String?) {
    val colors = LocalWatchioColors.current
    Box(
        Modifier
            .size(36.dp)
            .background(colors.surfaceElevated, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNullOrBlank()) {
            Text("TV", color = colors.textSecondary, fontWeight = FontWeight.Bold)
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }
    }
}

private fun categoryTag(category: LiveTvCategory): String = when (category.id) {
    "all" -> "live-category-all"
    "favorites" -> "live-category-favorites"
    "history" -> "live-category-history"
    else -> "live-category-${category.id}"
}

@Composable
private fun programmeTimeRange(startEpochMs: Long?, endEpochMs: Long?): String {
    if (startEpochMs == null || endEpochMs == null) return ""
    val formatter = DateTimeFormatter.ofPattern(com.iamskorpz.watchioiptv.LocalGeneral.current.clockPattern).withZone(ZoneId.systemDefault())
    return "${formatter.format(Instant.ofEpochMilli(startEpochMs))} - ${formatter.format(Instant.ofEpochMilli(endEpochMs))}"
}

@Composable
private fun formatStartTime(startEpochMs: Long?): String {
    if (startEpochMs == null) return ""
    val formatter = DateTimeFormatter.ofPattern(com.iamskorpz.watchioiptv.LocalGeneral.current.clockPattern).withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(startEpochMs))
}
