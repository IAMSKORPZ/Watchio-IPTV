package com.iamskorpz.watchioiptv.feature.series

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.iamskorpz.watchioiptv.data.series.SeriesCardUiModel
import com.iamskorpz.watchioiptv.data.series.SeriesCategory
import com.iamskorpz.watchioiptv.data.series.SeriesCategoryKind
import com.iamskorpz.watchioiptv.data.series.SeriesDetails
import com.iamskorpz.watchioiptv.data.series.SeriesRepository
import com.iamskorpz.watchioiptv.data.series.WatchioEpisodeItem
import com.iamskorpz.watchioiptv.core.database.OfflineDownloadEntity
import com.iamskorpz.watchioiptv.data.downloads.OfflineDownloadState
import com.iamskorpz.watchioiptv.data.series.WatchioSeason
import com.iamskorpz.watchioiptv.data.series.WatchioSeriesItem
import com.iamskorpz.watchioiptv.data.library.WatchioSearchResult
import com.iamskorpz.watchioiptv.data.xtream.CatalogSyncState
import com.iamskorpz.watchioiptv.feature.movies.HeartIcon
import com.iamskorpz.watchioiptv.feature.movies.extractReleaseYear
import com.iamskorpz.watchioiptv.feature.movies.formatRating
import com.iamskorpz.watchioiptv.feature.movies.formatRuntime
import com.iamskorpz.watchioiptv.ui.components.ResumePlaybackDialog
import com.iamskorpz.watchioiptv.ui.components.ResumePlaybackRequest
import com.iamskorpz.watchioiptv.ui.components.WatchioCard
import com.iamskorpz.watchioiptv.ui.components.WatchioSurfaceRole
import com.iamskorpz.watchioiptv.ui.icons.WatchioIcon
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconColors
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconKind
import com.iamskorpz.watchioiptv.ui.components.watchioSemanticBorder
import com.iamskorpz.watchioiptv.ui.components.WatchioFocusableCard
import com.iamskorpz.watchioiptv.ui.components.WatchioPageHeader
import com.iamskorpz.watchioiptv.ui.components.rememberCategorySidebar
import com.iamskorpz.watchioiptv.ui.components.WatchioSearchTextField
import com.iamskorpz.watchioiptv.ui.components.UnifiedSearchLayout
import com.iamskorpz.watchioiptv.ui.components.UnifiedSearchOverlay
import com.iamskorpz.watchioiptv.ui.focus.CategoryContentFocusTransferEffect
import com.iamskorpz.watchioiptv.ui.focus.optionsKeyGuard
import androidx.compose.ui.focus.focusProperties as categoryFocusProperties
import com.iamskorpz.watchioiptv.ui.focus.rememberCategoryContentFocusTransferState
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioColors
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioRadii
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioTypography
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioPosterTokens
import com.iamskorpz.watchioiptv.ui.theme.watchioScreenBackgroundColor
import com.iamskorpz.watchioiptv.ui.theme.BrowseLayer
import com.iamskorpz.watchioiptv.ui.theme.browsePanel
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioAppearance
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun SeriesScreen(
    state: SeriesUiState,
    onCategory: (SeriesCategory) -> Unit,
    onCategorySearch: (String) -> Unit = {},
    onSearch: (String) -> Unit,
    onSeries: (SeriesCardUiModel) -> Unit,
    onBack: () -> Unit,
    onLoadMore: () -> Unit = {},
    initialSearchVisible: Boolean = false,
    onSearchResult: (WatchioSearchResult) -> Unit = {},
) {
    val colors = LocalWatchioColors.current
    val posterTokens = LocalWatchioPosterTokens.current
    val sidebar = rememberCategorySidebar()
    val firstCategoryFocus = sidebar.leftTarget
    val firstSeriesFocus = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    var initialFocusRequested by remember { mutableStateOf(false) }
    val contentFocusTransfer = rememberCategoryContentFocusTransferState()
    var searchVisible by remember { mutableStateOf(initialSearchVisible) }
    var optionsSeries by remember { mutableStateOf<SeriesCardUiModel?>(null) }
    val gridState = rememberLazyGridState()
    LaunchedEffect(gridState, state.series.size, state.hasMore) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (state.hasMore && lastVisible >= state.series.size - 20) onLoadMore()
            }
    }
    BackHandler {
        if (searchVisible) {
            searchVisible = false
            onSearch("")
        } else {
            onBack()
        }
    }
    if (state.loading) {
        Box(Modifier.fillMaxSize().background(watchioScreenBackgroundColor()), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.seriesAccent)
        }
        return
    }
    LaunchedEffect(state.categories, state.selectedCategory?.id, inputModeManager.inputMode) {
        if (!initialFocusRequested && state.categories.isNotEmpty() && inputModeManager.inputMode == InputMode.Keyboard) {
            initialFocusRequested = if (state.series.isNotEmpty()) {
                firstSeriesFocus.requestFocus()
            } else firstCategoryFocus.requestFocus()
        }
    }
    CategoryContentFocusTransferEffect(
        state = contentFocusTransfer,
        selectedCategoryId = state.selectedCategory?.id,
        targetContentId = state.series.firstOrNull()?.series?.id,
        targetFocusRequester = firstSeriesFocus,
    )
    Box(Modifier.fillMaxSize().background(watchioScreenBackgroundColor()).testTag("series-screen")) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
            WatchioPageHeader(title = "SERIES", onBack = onBack, testTagPrefix = "series",
                categoryToggle = { sidebar.Toggle("series") }) {
                SeriesSearchIconButton(
                    accent = colors.moviesAccent,
                    onClick = { searchVisible = true },
                    modifier = Modifier.testTag("series-search"),
                )
                SeriesMoreButton(
                    accent = colors.seriesAccent,
                    onClick = {},
                    modifier = Modifier.testTag("series-more"),
                )
            }
            optionsSeries?.let { series ->
                SeriesOptionsDialog(
                    item = series,
                    onDetails = {
                        optionsSeries = null
                        onSeries(series)
                    },
                    onDismiss = { optionsSeries = null },
                )
            }
            state.errorMessage?.let { Text(it, color = colors.liveTvAccent) }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compactLandscape = maxWidth < 980.dp
                val categoryWidth = if (compactLandscape) 154.dp else 220.dp
                val gap = if (compactLandscape) 12.dp else 16.dp
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    sidebar.Rail {
                        SeriesCategoryRail(
                            state = state,
                            firstFocus = firstCategoryFocus,
                            onCategory = { category, categoryWasFocused ->
                                initialFocusRequested = true
                                contentFocusTransfer.onCategoryActivated(category.id, categoryWasFocused)
                                onCategory(category)
                            },
                            modifier = Modifier.width(categoryWidth).fillMaxHeight(),
                        )
                    }
                    WatchioCard(
                        browseLayer = BrowseLayer.OuterPanel,
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("series-grid-panel"),
                        surfaceRole = WatchioSurfaceRole.Panel,
                        accent = colors.seriesAccent,
                        minWidth = 0.dp,
                        minHeight = 0.dp,
                    ) {
                        Column(Modifier.fillMaxSize().padding(12.dp)) {
                            if (state.series.isEmpty()) {
                                Box(Modifier.fillMaxSize().testTag("series-empty"), contentAlignment = Alignment.Center) {
                                    when (state.catalogSyncState) {
                                        CatalogSyncState.Syncing -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = colors.seriesAccent, modifier = Modifier.testTag("series-sync-progress"))
                                            Spacer(Modifier.height(16.dp))
                                            Text("Series are loading…", color = colors.textPrimary)
                                            Text("Your provider is still syncing. This screen will update automatically.", color = colors.textSecondary)
                                        }
                                        CatalogSyncState.Failed -> Text("Series couldn't finish syncing.", color = colors.liveTvAccent)
                                        else -> Text(
                                            if (state.selectedCategory?.kind == SeriesCategoryKind.ContinueWatching || state.selectedCategory?.id == "continue_watching") "Nothing to continue watching"
                                            else if (state.selectedCategory?.kind == SeriesCategoryKind.Favorites || state.selectedCategory?.id == "favorites") "No favourite series yet."
                                            else if (state.selectedCategory?.kind == SeriesCategoryKind.History || state.selectedCategory?.id == "history") "No series history yet."
                                            else "No series in this category.",
                                            color = colors.textSecondary,
                                        )
                                    }
                                }
                            } else {
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Adaptive(minSize = if (compactLandscape) posterTokens.gridMinWidth * 0.70f else posterTokens.gridMinWidth),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    modifier = Modifier.fillMaxSize().testTag("series-grid"),
                                ) {
                                    itemsIndexed(state.series, key = { _, item -> "${item.series.providerId.value}:${item.series.id}" }) { index, item ->
                                        SeriesCard(
                                            item = item,
                                            onSeries = onSeries,
                                            onSeriesOptions = { optionsSeries = it },
                                            modifier = if (index == 0) Modifier.focusRequester(firstSeriesFocus)
                                                .categoryFocusProperties { left = firstCategoryFocus } else Modifier,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (searchVisible) {
            UnifiedSearchOverlay(
                title = "Search series",
                query = state.searchQuery,
                results = if (state.searchQuery.isBlank()) emptyList() else state.searchResults,
                loading = state.searchLoading,
                layout = UnifiedSearchLayout.Posters,
                testTagPrefix = "series-search",
                onQuery = onSearch,
                onResult = { result ->
                    searchVisible = false
                    onSearch("")
                    onSearchResult(result)
                },
                onDismiss = {
                    searchVisible = false
                    onSearch("")
                },
            )
        }
    }
}

// --------------------------------------------------------------------------
// Header action composables
// --------------------------------------------------------------------------

/**
 * Compact Search icon button for the Series header (Phase 14.2J).
 * Renders a magnifying glass icon matching the compact 44x44dp [SeriesMoreButton].
 */
@Composable
private fun SeriesSearchIconButton(accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        modifier = modifier
            .size(44.dp)
            .semantics { onClick(label = "Search Series") { onClick(); true } },
        surfaceRole = WatchioSurfaceRole.Control,
        accent = accent,
        minWidth = 44.dp,
        minHeight = 44.dp,
        contentDescription = "Search Series",
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            WatchioIcon(WatchioIconKind.Search, WatchioIconColors.Search, Modifier.size(20.dp))
        }
    }
}

/**
 * Compact three-dot More button for the Series header.
 * Renders a vertical ⋮ ellipsis (Unicode 22EE) — matches Movies header.
 */
@Composable
private fun SeriesMoreButton(accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        modifier = modifier
            .size(44.dp)
            .semantics { onClick(label = "More options") { onClick(); true } },
        surfaceRole = WatchioSurfaceRole.Control,
        accent = accent,
        minWidth = 44.dp,
        minHeight = 44.dp,
        contentDescription = "More options",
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

// --------------------------------------------------------------------------
// Category rail
// --------------------------------------------------------------------------

/**
 * Series category rail (Phase 14.2J).
 *
 * Sizing & Alignment:
 *  - Compact category cards (48dp height) with 6dp spacing.
 *  - Vertically centered text via [Alignment.CenterStart].
 *  - Preserves standard [WatchioCard] with WHITE focus border.
 *  - Active overflowing category smoothly marquees left; short/inactive categories remain static/ellipsized.
 */
@Composable
private fun SeriesCategoryRail(
    state: SeriesUiState,
    firstFocus: FocusRequester,
    onCategory: (SeriesCategory, Boolean) -> Unit,
    modifier: Modifier,
) {
    val colors = LocalWatchioColors.current
    val visible = state.categories
    val selectedIndex = visible.indexOfFirst { it.id == state.selectedCategory?.id }.coerceAtLeast(0)
    val rail = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    LaunchedEffect(selectedIndex) {
        if (visible.isNotEmpty() && rail.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex }) {
            rail.scrollToItem(selectedIndex)
        }
    }
    WatchioCard(browseLayer = BrowseLayer.OuterPanel, modifier = modifier.testTag("series-category-panel"), surfaceRole = WatchioSurfaceRole.Panel, accent = colors.seriesAccent, minWidth = 0.dp, minHeight = 0.dp) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp).testTag("series-categories"), state = rail) {
            itemsIndexed(visible, key = { _, item -> item.id }) { index, category ->
                SeriesCategoryRow(
                    category = category,
                    selected = category.id == state.selectedCategory?.id,
                    onClick = { categoryWasFocused -> onCategory(category, categoryWasFocused) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .then(if (category.id == state.selectedCategory?.id || (state.selectedCategory == null && index == 0)) Modifier.focusRequester(firstFocus) else Modifier)
                        .testTag("series-category-${category.id}"),
                )
            }
        }
    }
}

@Composable
private fun SeriesCategoryRow(
    category: SeriesCategory,
    selected: Boolean,
    onClick: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val typography = LocalWatchioTypography.current
    var isOverflowing by remember(category.name) { mutableStateOf(false) }
    var categoryHasFocus by remember(category.id) { mutableStateOf(false) }

    WatchioCard(
        browseLayer = BrowseLayer.Row,
        modifier = modifier.height(48.dp).onFocusChanged { categoryHasFocus = it.hasFocus },
        accent = if (selected) colors.seriesAccent else colors.focusGlow,
        selected = selected,
        minWidth = 0.dp,
        minHeight = 48.dp,
        contentDescription = category.name,
        focusedBackgroundAlpha = 0.04f,
        onClick = { onClick(categoryHasFocus) },
    ) { focused ->
        val shouldMarquee = (focused || selected) && isOverflowing
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = category.name,
                color = colors.textPrimary,
                style = typography.cardTitle,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = if (shouldMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                onTextLayout = { textLayoutResult ->
                    if (!isOverflowing && (textLayoutResult.hasVisualOverflow || textLayoutResult.didOverflowWidth)) {
                        isOverflowing = true
                    }
                },
                modifier = (if (shouldMarquee) {
                    Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 600,
                        repeatDelayMillis = 1200,
                    )
                } else {
                    Modifier
                }).testTag("series-category-text-${category.id}"),
            )
        }
    }
}

// --------------------------------------------------------------------------
// Series search overlay
// --------------------------------------------------------------------------

@Composable
private fun SeriesSearchOverlay(
    query: String,
    results: List<SeriesCardUiModel>,
    onSearch: (String) -> Unit,
    onSelect: (SeriesCardUiModel) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    BackHandler(onBack = onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.54f))
            .imePadding()
            .testTag("series-search-overlay"),
        contentAlignment = Alignment.Center,
    ) {
        WatchioCard(
            modifier = Modifier.fillMaxWidth(0.76f).fillMaxHeight(0.84f).testTag("series-search-panel"),
            surfaceRole = WatchioSurfaceRole.Panel,
            accent = colors.seriesAccent,
            minWidth = 0.dp,
            minHeight = 0.dp,
        ) {
            Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Search series", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("series-search-close")) { Text("Close") }
                }
                WatchioSearchTextField(
                    value = query,
                    onValueChange = onSearch,
                    label = "Search series",
                    testTag = "series-search-field",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onSearch("") }, modifier = Modifier.testTag("series-search-clear")) { Text("Clear") }
                    Text(
                        text = if (query.isBlank()) "Type to search series" else "${results.size} results",
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 118.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize().testTag("series-search-results"),
                ) {
                    items(results.take(120), key = { "${it.series.providerId.value}:${it.series.id}" }) { item ->
                        Box(Modifier.testTag("series-search-result")) {
                            SeriesCard(item = item, onSeries = onSelect, onSeriesOptions = { onSelect(it) })
                        }
                    }
                }
            }
        }
    }
}

// --------------------------------------------------------------------------
// Series options dialog
// --------------------------------------------------------------------------

@Composable
private fun SeriesOptionsDialog(item: SeriesCardUiModel, onDetails: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = optionsKeyGuard(),
        title = { Text("Series Options") },
        text = { Text(item.series.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        confirmButton = {
            TextButton(onClick = onDetails) { Text("View Details") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

// --------------------------------------------------------------------------
// Series card
// --------------------------------------------------------------------------

/**
 * Poster card for the Series grid and search overlay (Phase 14.2J).
 *
 * Layout:
 *  - 2:3 aspect-ratio poster (dominant) with compact rating badge overlay at top-right
 *  - Fixed-height title region (52dp — reserves space for up to 2 lines at normal text sizes)
 *
 * Rating is formatted as "★ 8.2" in a dark translucent badge on the poster.
 * Zero, null, blank, or unparseable values are hidden (no badge).
 * There is no separate rating line below the title.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SeriesCard(
    item: SeriesCardUiModel,
    modifier: Modifier = Modifier,
    onSeries: (SeriesCardUiModel) -> Unit,
    onSeriesOptions: (SeriesCardUiModel) -> Unit = {},
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val formattedRating = item.series.formattedRating ?: formatRating(item.series.rating)
    val showProgress = item.isContinueWatching && item.progress != null && item.progress > 0f
    val shape = RoundedCornerShape(radii.md)
    Column(
        modifier
            .watchioSemanticBorder(WatchioSurfaceRole.Card, shape, focused = focused)
            .background(if (focused) colors.seriesAccent.copy(alpha = 0.12f).browsePanel(true) else Color.Transparent, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onSeries(item) },
                onLongClick = { onSeriesOptions(item) },
                onLongClickLabel = "Series Options",
            )
            .focusable(interactionSource = interactionSource)
            .testTag("series-card")
            .padding(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            Poster(item.series.coverUrl, Modifier.fillMaxSize().testTag("series-poster"))
            if (formattedRating != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .background(Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("series-rating-badge"),
                ) {
                    Text(
                        text = formattedRating,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.testTag("series-rating"),
                    )
                }
            }
            if (showProgress) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .testTag("series-progress-bar-track"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(item.progress ?: 0f)
                            .background(colors.moviesAccent)
                            .testTag("series-progress-bar"),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // Fixed-height title region — all cards reserve identical vertical space.
        Box(Modifier.fillMaxWidth().height(52.dp).testTag("series-title-region")) {
            Column {
                Text(
                    text = item.series.name,
                    color = colors.textPrimary,
                    maxLines = if (item.isContinueWatching && item.episodeLabel != null) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.isContinueWatching && item.episodeLabel != null) {
                    Text(
                        text = item.episodeLabel,
                        color = colors.seriesAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("series-episode-label"),
                    )
                }
            }
        }
    }
}

// --------------------------------------------------------------------------
// Series details screen
// --------------------------------------------------------------------------

@Composable
fun SeriesDetailsScreen(
    state: SeriesDetailsUiState,
    onPlay: (Boolean) -> Unit,
    onTrailer: (String) -> Unit,
    onFavorite: () -> Unit,
    onSeason: (Int) -> Unit,
    onTab: (String) -> Unit,
    onEpisode: (WatchioEpisodeItem) -> Unit,
    onDownloadEpisode: (WatchioEpisodeItem) -> Unit = {},
    onDownloadSeason: (Int) -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val type = LocalWatchioTypography.current
    BackHandler(onBack = onBack)
    if (state.loading && state.details == null) {
        Box(Modifier.fillMaxSize().background(watchioScreenBackgroundColor()), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.seriesAccent)
        }
        return
    }
    val details = state.details ?: return
    val resumeEpisode = state.resumeEpisode
    val firstFocus = remember { FocusRequester() }
    val seasonSelectorFocus = remember { FocusRequester() }
    var resumeDialogRequest by remember { mutableStateOf<ResumePlaybackRequest?>(null) }
    var showSeasonDialog by remember { mutableStateOf(false) }
    var pendingSeasonDownload by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    var hasAutoScrolledTarget by remember(details.series.id, state.targetEpisodeId) { mutableStateOf(false) }

    LaunchedEffect(details.series.id) { firstFocus.requestFocus() }

    // Auto-scroll target episode into view once when entering via Continue Watching
    LaunchedEffect(state.targetEpisodeId, state.selectedEpisodes) {
        if (!hasAutoScrolledTarget && state.targetEpisodeId != null && state.selectedEpisodes.isNotEmpty()) {
            val targetIdx = state.selectedEpisodes.indexOfFirst { it.episodeId == state.targetEpisodeId }
            if (targetIdx >= 0) {
                hasAutoScrolledTarget = true
                // In LazyColumn: index 0 is hero, index 1 is episodes section header, so target is targetIdx + 2
                listState.animateScrollToItem(targetIdx + 2)
            }
        }
    }

    val festive = LocalWatchioAppearance.current.id == WatchioBuiltInThemes.NewYearsEve.id
    Box(Modifier.fillMaxSize().background(if (festive) Color.Transparent else Color.Black).testTag("series-details")) {
        details.backdropUrl?.let { backdrop ->
            AsyncImage(
                model = backdrop,
                alpha = if (festive) BrowseLayer.Panel.opacity else 1f,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.88f),
                        0.45f to Color.Black.copy(alpha = 0.72f),
                        0.75f to Color.Black.copy(alpha = 0.45f),
                        1.0f to Color.Black.copy(alpha = 0.35f),
                    )
                )
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            WatchioPageHeader(
                title = "SERIES",
                onBack = onBack,
                testTagPrefix = "series-details",
                artworkReadability = true,
            )
            Spacer(Modifier.height(14.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().testTag("series-details-list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Item 0: Hero / Details panel
                item(key = "series_hero") {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val compactLandscape = maxWidth < 980.dp
                        val posterWidth = if (compactLandscape) 120.dp else 150.dp
                        val gap = if (compactLandscape) 18.dp else 26.dp

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            // Left column: Poster, Rating, Tabs
                            Column(
                                modifier = Modifier.width(posterWidth),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SeriesDetailsPoster(
                                    url = details.posterUrl,
                                    modifier = Modifier
                                        .width(posterWidth)
                                        .aspectRatio(2f / 3f)
                                        .testTag("series-poster"),
                                )
                                val ratingDisplay = formatRating(details.rating)
                                if (ratingDisplay != null) {
                                    Text(
                                        text = ratingDisplay,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("series-details-rating"),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SeriesDetailsTabButton(
                                        title = "Episodes",
                                        count = if (state.loading) null else details.episodes.size,
                                        selected = state.activeTab == "episodes",
                                        onClick = { onTab("episodes") },
                                        modifier = Modifier.weight(1f).testTag("series-tab-episodes"),
                                    )
                                    SeriesDetailsTabButton(
                                        title = "Cast",
                                        count = null,
                                        selected = state.activeTab == "cast",
                                        onClick = { onTab("cast") },
                                        modifier = Modifier.weight(1f).testTag("series-tab-cast"),
                                    )
                                }
                                if (details.seasons.isNotEmpty()) {
                                    val currentSeason = details.seasons.firstOrNull { it.seasonNumber == state.selectedSeasonNumber }
                                        ?: details.seasons.firstOrNull()
                                    val seasonBtnText = currentSeason?.name ?: "Season ${state.selectedSeasonNumber ?: 1}"
                                    SeasonSelectorButton(
                                        title = "$seasonBtnText ▼",
                                        accent = colors.seriesAccent,
                                        onClick = {
                                            showSeasonDialog = true
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(seasonSelectorFocus)
                                            .testTag("series-season-selector-button"),
                                    )
                                }
                            }

                            // Right column: Title, Meta, Actions, Details, Plot
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = details.title,
                                    color = colors.artworkTextPrimary,
                                    style = type.screenTitle,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("series-title"),
                                )
                                val metaSummary = formatSeriesMetaLine(details)
                                if (metaSummary.isNotBlank()) {
                                    Text(
                                        text = metaSummary,
                                        color = colors.artworkTextSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("series-details-meta"),
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SeriesDetailsActionButton(
                                        title = "Play",
                                        accent = colors.seriesAccent,
                                        isPrimary = true,
                                        onClick = {
                                            if (resumeEpisode != null) {
                                                resumeDialogRequest = ResumePlaybackRequest(
                                                    title = details.title,
                                                    subtitle = "${SeriesRepository.formatEpisodeLabel(resumeEpisode.seasonNumber, resumeEpisode.episodeNumber, null) ?: "Episode"} - ${resumeEpisode.title}",
                                                    resumePositionMs = resumeEpisode.resumePositionMs ?: 0L,
                                                    durationMs = resumeEpisode.resumeDurationMs,
                                                    onResume = {
                                                        resumeDialogRequest = null
                                                        onPlay(true)
                                                    },
                                                    onRestart = {
                                                        resumeDialogRequest = null
                                                        onPlay(false)
                                                    },
                                                    onDismiss = {
                                                        resumeDialogRequest = null
                                                    },
                                                )
                                            } else {
                                                onPlay(false)
                                            }
                                        },
                                        modifier = Modifier
                                            .focusRequester(firstFocus)
                                            .testTag("series-play-button"),
                                    )
                                    details.trailerKey?.takeIf { it.isNotBlank() }?.let { key ->
                                        SeriesDetailsActionButton(
                                            title = "Trailer",
                                            accent = colors.liveTvAccent,
                                            onClick = { onTrailer(key) },
                                            modifier = Modifier.testTag("series-trailer-button"),
                                        )
                                    }
                                    SeriesDetailsActionButton(
                                        title = if (details.series.isFavorite) "Favourited" else "Favourite",
                                        accent = colors.focusGlow,
                                        icon = {
                                            HeartIcon(
                                                filled = details.series.isFavorite,
                                                color = if (details.series.isFavorite) colors.seriesAccent else colors.textPrimary,
                                            )
                                        },
                                        onClick = onFavorite,
                                        modifier = Modifier.testTag("series-favorite-button"),
                                    )
                                    SeriesDetailsActionButton(
                                        title = "Download Season",
                                        accent = colors.seriesAccent,
                                        onClick = { pendingSeasonDownload = state.selectedSeasonNumber ?: 1 },
                                        modifier = Modifier.testTag("series-download-season"),
                                    )
                                }
                                SeriesDetailRow("Director", details.director)
                                SeriesDetailRow("Release Date", details.releaseDate)
                                SeriesDetailRow("Genre", details.genre)
                                if (state.activeTab != "cast") {
                                    SeriesDetailRow("Cast", details.cast)
                                }
                                if (!details.plot.isNullOrBlank()) {
                                    Text(
                                        text = details.plot,
                                        color = colors.artworkTextSecondary,
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.5.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth(0.95f)
                                            .testTag("series-plot-text"),
                                    )
                                }
                            }
                        }
                    }
                }

                // Lower section: Cast tab or Episodes list
                if (state.activeTab == "cast") {
                    item(key = "series_cast_tab") {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = details.cast?.takeIf { it.isNotBlank() } ?: "No cast information available",
                            color = colors.artworkTextSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(vertical = 8.dp).testTag(if (details.cast.isNullOrBlank()) "series-cast-empty" else "series-cast-content"),
                        )
                    }
                } else {
                    val currentSeason = details.seasons.firstOrNull { it.seasonNumber == state.selectedSeasonNumber }
                    val seasonName = currentSeason?.name ?: "Season ${state.selectedSeasonNumber ?: 1}"
                    val epCount = state.selectedEpisodes.size
                    val epCountText = when {
                        state.loading -> "Loading episodes..."
                        state.errorMessage != null -> "Episodes unavailable"
                        epCount == 1 -> "1 Episode"
                        else -> "$epCount Episodes"
                    }

                    item(key = "series_episodes_section_header") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$seasonName • $epCountText",
                            color = colors.textPrimary,
                            style = type.cardTitle,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("series-episodes-header"),
                        )
                    }

                    if (state.loading) {
                        item(key = "series_loading_episodes") {
                            Row(
                                modifier = Modifier.padding(24.dp).testTag("series-episodes-loading"),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(color = colors.seriesAccent, modifier = Modifier.size(24.dp))
                                Text("Loading series details", color = colors.textSecondary)
                            }
                        }
                    } else if (state.errorMessage != null) {
                        item(key = "series_episodes_error") {
                            Text(state.errorMessage, color = colors.textSecondary, modifier = Modifier.padding(24.dp).testTag("series-episodes-error"))
                        }
                    } else if (state.selectedEpisodes.isEmpty()) {
                        item(key = "series_no_episodes") {
                            Text("No episodes available", color = colors.textSecondary, modifier = Modifier.padding(24.dp).testTag("series-no-episodes"))
                        }
                    } else {
                        items(state.selectedEpisodes, key = { it.episodeId }) { episode ->
                            val isResumable = SeriesRepository.shouldResumePosition(episode.resumePositionMs, episode.resumeDurationMs)
                            val isCompleted = SeriesRepository.isCompletedPosition(episode.resumePositionMs, episode.resumeDurationMs)
                            val isTarget = episode.episodeId == state.targetEpisodeId

                            EpisodeCard(
                                episode = episode,
                                backdropFallback = details.backdropUrl ?: details.posterUrl,
                                isResumable = isResumable,
                                isCompleted = isCompleted,
                                isTarget = isTarget,
                                download = state.episodeDownloads[episode.episodeId],
                                onDownload = { onDownloadEpisode(episode) },
                                onPauseDownload = onPauseDownload,
                                onResumeDownload = onResumeDownload,
                                onRetryDownload = onRetryDownload,
                                onCancelDownload = onCancelDownload,
                                onClick = {
                                    if (isResumable) {
                                        resumeDialogRequest = ResumePlaybackRequest(
                                            title = details.title,
                                            subtitle = "${SeriesRepository.formatEpisodeLabel(episode.seasonNumber, episode.episodeNumber, null) ?: "Episode"} - ${episode.title}",
                                            resumePositionMs = episode.resumePositionMs ?: 0L,
                                            durationMs = episode.resumeDurationMs,
                                            onResume = {
                                                resumeDialogRequest = null
                                                onEpisode(episode)
                                            },
                                            onRestart = {
                                                resumeDialogRequest = null
                                                onEpisode(episode.copy(resumePositionMs = 0L))
                                            },
                                            onDismiss = {
                                                resumeDialogRequest = null
                                            },
                                        )
                                    } else {
                                        onEpisode(episode)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // Season selection dialog
        if (showSeasonDialog) {
            SeasonSelectionDialog(
                seasons = details.seasons,
                selectedSeasonNumber = state.selectedSeasonNumber ?: details.seasons.firstOrNull()?.seasonNumber ?: 1,
                onSelectSeason = { seasonNum ->
                    showSeasonDialog = false
                    onSeason(seasonNum)
                },
                onDismiss = { showSeasonDialog = false },
                onDisposed = { seasonSelectorFocus.requestFocus() },
            )
        }

        resumeDialogRequest?.let { request ->
            ResumePlaybackDialog(request = request)
        }
        pendingSeasonDownload?.let { season ->
            val episodes = details.episodes.filter { it.seasonNumber == season }
            AlertDialog(
                onDismissRequest = { pendingSeasonDownload = null },
                title = { Text("Download Season $season?") },
                text = { Text("Queue ${episodes.size} episodes. Total size is unknown until downloads start.") },
                confirmButton = {
                    TextButton(onClick = {
                        pendingSeasonDownload = null
                        onDownloadSeason(season)
                    }) { Text("Download") }
                },
                dismissButton = { TextButton(onClick = { pendingSeasonDownload = null }) { Text("Cancel") } },
            )
        }
    }
}

// --------------------------------------------------------------------------
// Episode card
// --------------------------------------------------------------------------

@Composable
private fun EpisodeCard(
    episode: WatchioEpisodeItem,
    backdropFallback: String?,
    isResumable: Boolean,
    isCompleted: Boolean,
    isTarget: Boolean,
    download: OfflineDownloadEntity?,
    onDownload: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onRetryDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onClick: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(radii.md)

    val progress = if (isResumable && episode.resumeDurationMs != null && episode.resumeDurationMs > 0L) {
        ((episode.resumePositionMs ?: 0L).toFloat() / episode.resumeDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .shadow(
                elevation = if (focused) 10.dp else 0.dp,
                shape = shape,
                ambientColor = colors.focusGlow,
                spotColor = colors.focusGlow,
            )
            .watchioSemanticBorder(
                role = WatchioSurfaceRole.Card,
                shape = shape,
                focused = focused,
                selected = isTarget,
                selectedColor = colors.seriesAccent,
                selectedWidth = 1.5.dp,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .testTag("series-episode-card"),
        color = (if (focused) colors.seriesAccent.copy(alpha = 0.16f)
        else if (isTarget) colors.seriesAccent.copy(alpha = 0.08f)
        else colors.surfaceCard).browsePanel(focused, isTarget),
        shape = shape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 16:9 Thumbnail
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .aspectRatio(16f / 9f)
                    .background(colors.surfaceElevated, RoundedCornerShape(radii.sm))
                    .border(1.dp, colors.cardOutline, RoundedCornerShape(radii.sm)),
            ) {
                AsyncImage(
                    model = episode.imageUrl ?: backdropFallback,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().testTag("series-episode-thumbnail"),
                )
                if (isCompleted) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("series-episode-watched-badge"),
                    ) {
                        Text("Watched", color = colors.seriesAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (isResumable && progress > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .testTag("series-episode-progress-track"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .background(colors.seriesAccent)
                                .testTag("series-episode-progress-bar"),
                        )
                    }
                }
            }

            // Episode info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val epLabel = SeriesRepository.formatEpisodeLabel(episode.seasonNumber, episode.episodeNumber, null)
                    if (!epLabel.isNullOrBlank()) {
                        Text(
                            text = epLabel,
                            color = colors.seriesAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("series-episode-number"),
                        )
                    }
                    Text(
                        text = episode.title,
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).testTag("series-episode-title"),
                    )
                }
                val runtimeFormatted = formatRuntime(episode.duration)
                if (!runtimeFormatted.isNullOrBlank()) {
                    Text(
                        text = runtimeFormatted,
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        modifier = Modifier.testTag("series-episode-runtime"),
                    )
                }
                if (!episode.plot.isNullOrBlank()) {
                    Text(
                        text = episode.plot,
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 16.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("series-episode-plot"),
                    )
                }
            }
            val downloadState = download?.state?.let { runCatching { OfflineDownloadState.valueOf(it) }.getOrNull() }
            SeriesDetailsActionButton(
                title = when (downloadState) {
                    OfflineDownloadState.Queued -> "Queued"
                    OfflineDownloadState.Downloading -> "${download?.percentDownloaded?.toInt()?.coerceIn(0, 100) ?: 0}%"
                    OfflineDownloadState.Paused -> "Resume"
                    OfflineDownloadState.Completed -> "Downloaded"
                    OfflineDownloadState.Failed -> "Retry"
                    OfflineDownloadState.Removing -> "Removing"
                    null -> "Download"
                },
                accent = colors.seriesAccent,
                onClick = {
                    when (downloadState) {
                        OfflineDownloadState.Downloading, OfflineDownloadState.Queued -> onPauseDownload(download!!.downloadId)
                        OfflineDownloadState.Paused -> onResumeDownload(download!!.downloadId)
                        OfflineDownloadState.Failed -> onRetryDownload(download!!.downloadId)
                        OfflineDownloadState.Completed, OfflineDownloadState.Removing -> Unit
                        null -> onDownload()
                    }
                },
                modifier = Modifier.testTag("series-episode-download-${episode.episodeId}"),
            )
            if (downloadState != null && downloadState != OfflineDownloadState.Completed && downloadState != OfflineDownloadState.Removing) {
                SeriesDetailsActionButton(
                    title = "Cancel",
                    accent = colors.moviesAccent,
                    onClick = { onCancelDownload(download!!.downloadId) },
                    modifier = Modifier.testTag("series-episode-cancel-${episode.episodeId}"),
                )
            }
        }
    }
}

// --------------------------------------------------------------------------
// Season selection dialog
// --------------------------------------------------------------------------

@Composable
private fun SeasonSelectionDialog(
    seasons: List<WatchioSeason>,
    selectedSeasonNumber: Int,
    onSelectSeason: (Int) -> Unit,
    onDismiss: () -> Unit,
    onDisposed: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val selectedFocus = remember { FocusRequester() }
    LaunchedEffect(selectedSeasonNumber) { selectedFocus.requestFocus() }
    DisposableEffect(Unit) {
        onDispose(onDisposed)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 320.dp, max = 460.dp)
            .testTag("series-season-dialog"),
        shape = RoundedCornerShape(radii.lg),
        containerColor = colors.surfaceCard.browsePanel(),
        title = {
            Text(
                text = "Select Season",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(seasons, key = { it.seasonNumber }) { season ->
                    val isSelected = season.seasonNumber == selectedSeasonNumber
                    val interactionSource = remember { MutableInteractionSource() }
                    val focused by interactionSource.collectIsFocusedAsState()
                    val shape = RoundedCornerShape(radii.md)

                    val epCountText = if (season.episodeCount == 1) "1 Episode" else "${season.episodeCount} Episodes"

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .then(if (isSelected) Modifier.focusRequester(selectedFocus) else Modifier)
                            .watchioSemanticBorder(
                                role = WatchioSurfaceRole.Control,
                                shape = shape,
                                focused = focused,
                                selected = isSelected,
                                selectedColor = colors.seriesAccent.copy(alpha = 0.6f),
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = { onSelectSeason(season.seasonNumber) },
                            )
                            .focusable(interactionSource = interactionSource)
                            .semantics { selected = isSelected }
                            .testTag("series-season-option-${season.seasonNumber}"),
                        color = (if (focused) colors.seriesAccent.copy(alpha = 0.28f)
                        else if (isSelected) colors.seriesAccent.copy(alpha = 0.16f)
                        else colors.surfaceElevated).browsePanel(focused, isSelected),
                        shape = shape,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = season.name,
                                color = colors.textPrimary,
                                fontWeight = if (isSelected || focused) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 14.5.sp,
                            )
                            if (season.episodeCount > 0) {
                                Text(
                                    text = epCountText,
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("series-season-dialog-close")) {
                Text("Close", color = colors.seriesAccent)
            }
        },
    )
}

// --------------------------------------------------------------------------
// UI Components & Buttons
// --------------------------------------------------------------------------

@Composable
private fun Poster(url: String?, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    val shape = RoundedCornerShape(8.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.surfaceElevated,
    ) {
        if (url.isNullOrBlank()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No Image", color = colors.textSecondary, fontSize = 11.sp)
            }
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SeriesDetailsPoster(url: String?, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    val shape = RoundedCornerShape(LocalWatchioRadii.current.md)
    Surface(
        modifier = modifier
            .shadow(elevation = 10.dp, shape = shape)
            .watchioSemanticBorder(WatchioSurfaceRole.Card, shape),
        shape = shape,
        color = colors.surfaceElevated,
    ) {
        if (url.isNullOrBlank()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No Image", color = colors.textSecondary, fontSize = 13.sp)
            }
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SeriesDetailsTabButton(
    title: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(radii.sm)

    val label = if (count != null) "$title ($count)" else title

    Surface(
        modifier = modifier
            .height(34.dp)
            .watchioSemanticBorder(
                role = WatchioSurfaceRole.Control,
                shape = shape,
                focused = focused,
                selected = selected,
                selectedColor = colors.seriesAccent,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        color = (if (focused) colors.seriesAccent.copy(alpha = 0.28f)
        else if (selected) colors.seriesAccent.copy(alpha = 0.20f)
        else colors.surfaceElevated).browsePanel(focused, selected),
        shape = shape,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (selected || focused) colors.textPrimary else colors.textSecondary,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SeasonSelectorButton(
    title: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(radii.md)

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = 140.dp, minHeight = 38.dp)
            .shadow(
                elevation = if (focused) 8.dp else 0.dp,
                shape = shape,
                ambientColor = colors.focusGlow,
                spotColor = colors.focusGlow,
            )
            .watchioSemanticBorder(
                role = WatchioSurfaceRole.Control,
                shape = shape,
                focused = focused,
                normalColor = accent.copy(alpha = 0.5f),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        color = (if (focused) accent.copy(alpha = 0.28f) else colors.surfaceElevated).browsePanel(focused),
        shape = shape,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SeriesDetailsActionButton(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(radii.md)

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = if (isPrimary) 120.dp else 100.dp, minHeight = 44.dp)
            .shadow(
                elevation = if (focused) 12.dp else 0.dp,
                shape = shape,
                ambientColor = colors.focusGlow,
                spotColor = colors.focusGlow,
            )
            .watchioSemanticBorder(
                role = WatchioSurfaceRole.Control,
                shape = shape,
                focused = focused,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource),
        color = if (isPrimary && !focused) accent.copy(alpha = 0.22f) else colors.surfaceCard,
        shape = shape,
    ) {
        Box(
            modifier = Modifier
                .background(
                    if (focused) accent.copy(alpha = if (isPrimary) 0.32f else 0.20f)
                    else if (isPrimary) accent.copy(alpha = 0.18f)
                    else colors.surfaceCard
                )
                .padding(horizontal = 20.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon?.invoke()
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontWeight = if (isPrimary || focused) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SeriesDetailRow(label: String, value: String?) {
    value?.takeIf { it.isNotBlank() } ?: return
    val colors = LocalWatchioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "$label:",
            color = colors.artworkTextSecondary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(96.dp),
            maxLines = 1,
        )
        Text(
            text = value,
            color = colors.artworkTextPrimary,
            fontSize = 13.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

// --------------------------------------------------------------------------
// Formatting helpers
// --------------------------------------------------------------------------

internal fun formatSeriesMetaLine(details: SeriesDetails): String {
    val year = extractReleaseYear(details.releaseDate)
    val genre = details.genre?.takeIf { it.isNotBlank() }
    val rating = formatRating(details.rating)

    return listOfNotNull(year, genre, rating)
        .joinToString(" • ")
}
