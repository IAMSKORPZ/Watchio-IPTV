package com.iamskorpz.watchioiptv.feature.movies

import android.content.Intent
import androidx.core.net.toUri
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.iamskorpz.watchioiptv.ui.externalActionError
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import com.iamskorpz.watchioiptv.core.player.shouldKeepScreenOn
import com.iamskorpz.watchioiptv.data.movies.MovieCategory
import com.iamskorpz.watchioiptv.data.movies.MovieCategoryKind
import com.iamskorpz.watchioiptv.data.movies.MovieDetails
import com.iamskorpz.watchioiptv.data.movies.WatchioMovieItem
import com.iamskorpz.watchioiptv.data.library.WatchioSearchResult
import com.iamskorpz.watchioiptv.data.xtream.CatalogSyncState
import com.iamskorpz.watchioiptv.domain.repository.ControlAutoHideDelay
import com.iamskorpz.watchioiptv.domain.repository.PlayerSettings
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
import com.iamskorpz.watchioiptv.ui.components.SearchFocusDialog
import com.iamskorpz.watchioiptv.ui.components.UnifiedPosterSearchCard
import com.iamskorpz.watchioiptv.ui.focus.CategoryContentFocusTransferEffect
import com.iamskorpz.watchioiptv.ui.focus.optionsKeyGuard
import androidx.compose.ui.focus.focusProperties as categoryFocusProperties
import com.iamskorpz.watchioiptv.ui.focus.rememberCategoryContentFocusTransferState
import com.iamskorpz.watchioiptv.ui.components.WatchioProgressBar
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioColors
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioRadii
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioTypography
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioPosterTokens
import com.iamskorpz.watchioiptv.ui.theme.watchioScreenBackgroundColor
import com.iamskorpz.watchioiptv.ui.theme.BrowseLayer
import com.iamskorpz.watchioiptv.ui.theme.browsePanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun MoviesScreen(
    state: MoviesUiState,
    onCategory: (MovieCategory) -> Unit,
    onCategorySearch: (String) -> Unit,
    onSearch: (String) -> Unit,
    onMovie: (WatchioMovieItem) -> Unit,
    onBack: () -> Unit,
    onLoadMore: () -> Unit = {},
    initialSearchVisible: Boolean = false,
    onSearchResult: (WatchioSearchResult) -> Unit = { result -> state.movies.firstOrNull { it.id == result.contentId }?.let(onMovie) },
) {
    val colors = LocalWatchioColors.current
    val posterTokens = LocalWatchioPosterTokens.current
    val sidebar = rememberCategorySidebar()
    val firstCategoryFocus = sidebar.leftTarget
    val firstMovieFocus = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    var initialFocusRequested by remember { mutableStateOf(false) }
    val contentFocusTransfer = rememberCategoryContentFocusTransferState()
    var searchVisible by remember { mutableStateOf(initialSearchVisible) }
    var optionsMovie by remember { mutableStateOf<WatchioMovieItem?>(null) }
    val gridState = rememberLazyGridState()
    LaunchedEffect(gridState, state.movies.size, state.hasMore) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (state.hasMore && lastVisible >= state.movies.size - 20) onLoadMore()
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
            CircularProgressIndicator(color = colors.moviesAccent)
        }
        return
    }
    LaunchedEffect(state.categories, state.selectedCategory?.id, inputModeManager.inputMode) {
        if (!initialFocusRequested && state.categories.isNotEmpty() && inputModeManager.inputMode == InputMode.Keyboard) {
            initialFocusRequested = if (state.movies.isNotEmpty()) {
                firstMovieFocus.requestFocus()
            } else firstCategoryFocus.requestFocus()
        }
    }
    CategoryContentFocusTransferEffect(
        state = contentFocusTransfer,
        selectedCategoryId = state.selectedCategory?.id,
        targetContentId = state.movies.firstOrNull()?.id,
        targetFocusRequester = firstMovieFocus,
    )
    Box(Modifier.fillMaxSize().background(watchioScreenBackgroundColor()).testTag("movies-screen")) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
            WatchioPageHeader(title = "MOVIES", onBack = onBack, testTagPrefix = "movies",
                categoryToggle = { sidebar.Toggle("movies") }) {
                MoviesSearchIconButton(
                    accent = colors.seriesAccent,
                    onClick = { searchVisible = true },
                    modifier = Modifier.testTag("movies-search"),
                )
                MoviesMoreButton(
                    accent = colors.moviesAccent,
                    onClick = {},
                    modifier = Modifier.testTag("movies-more"),
                )
            }
            optionsMovie?.let { movie ->
                MovieOptionsDialog(
                    movie = movie,
                    onDetails = {
                        optionsMovie = null
                        onMovie(movie)
                    },
                    onDismiss = { optionsMovie = null },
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
                        MovieCategoryRail(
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
                    WatchioCard(browseLayer = BrowseLayer.OuterPanel, modifier = Modifier.weight(1f).fillMaxHeight().testTag("movie-grid-panel"), surfaceRole = WatchioSurfaceRole.Panel, accent = colors.moviesAccent, minWidth = 0.dp, minHeight = 0.dp) {
                        Column(Modifier.fillMaxSize().padding(12.dp)) {
                            if (state.movies.isEmpty()) {
                                Box(Modifier.fillMaxSize().testTag("movie-empty"), contentAlignment = Alignment.Center) {
                                    when (state.catalogSyncState) {
                                        CatalogSyncState.Syncing -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = colors.moviesAccent, modifier = Modifier.testTag("movies-sync-progress"))
                                            Spacer(Modifier.height(16.dp))
                                            Text("Movies are loading…", color = colors.textPrimary)
                                            Text("Your provider is still syncing. This screen will update automatically.", color = colors.textSecondary)
                                        }
                                        CatalogSyncState.Failed -> Text("Movies couldn't finish syncing.", color = colors.liveTvAccent)
                                        else -> Text(
                                            if (state.selectedCategory?.kind == MovieCategoryKind.ContinueWatching || state.selectedCategory?.id == "continue_watching") "Nothing to continue watching"
                                            else if (state.selectedCategory?.id == "favorites") "No favourite movies yet."
                                            else if (state.selectedCategory?.id == "history") "No movie history yet."
                                            else "No movies in this category.",
                                            color = colors.textSecondary,
                                        )
                                    }
                                }
                            } else {
                                val isContinueWatching = state.selectedCategory?.kind == MovieCategoryKind.ContinueWatching || state.selectedCategory?.id == "continue_watching"
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Adaptive(minSize = if (compactLandscape) posterTokens.gridMinWidth * 0.70f else posterTokens.gridMinWidth),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    modifier = Modifier.fillMaxSize().testTag("movie-grid"),
                                ) {
                                    itemsIndexed(
                                        items = state.movies,
                                        key = { _, item -> "${item.providerId.value}:${item.id}" },
                                        contentType = { _, _ -> "movie_card" },
                                    ) { index, movie ->
                                        MovieCard(
                                            movie = movie,
                                            showProgress = isContinueWatching,
                                            onMovie = onMovie,
                                            onMovieOptions = { optionsMovie = it },
                                            modifier = if (index == 0) Modifier.focusRequester(firstMovieFocus)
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
            MovieSearchOverlay(
                query = state.searchQuery,
                results = if (state.searchQuery.isBlank()) emptyList() else state.searchResults,
                loading = state.searchLoading,
                searchStartedAtElapsedMs = state.searchStartedAtElapsedMs,
                onSearch = onSearch,
                onSelect = { result ->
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
 * Compact Search icon button for the Movies header (Phase 14.2I.3).
 * Renders a magnifying glass icon matching the compact 44x44dp [MoviesMoreButton].
 */
@Composable
private fun MoviesSearchIconButton(accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    WatchioCard(
        modifier = modifier
            .size(44.dp)
            .semantics { onClick(label = "Search Movies") { onClick(); true } },
        surfaceRole = WatchioSurfaceRole.Control,
        accent = accent,
        minWidth = 44.dp,
        minHeight = 44.dp,
        contentDescription = "Search Movies",
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            WatchioIcon(WatchioIconKind.Search, WatchioIconColors.Search, Modifier.size(20.dp))
        }
    }
}

/**
 * Compact three-dot More button for the Movies header.
 * Renders a vertical ⋮ ellipsis (Unicode 22EE) — no text, no large card.
 * Matches the compact style of the header Back button.
 */
@Composable
private fun MoviesMoreButton(accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
// Category rail — no left category search field
// --------------------------------------------------------------------------

/**
 * Movies category rail.
 *
 * The left-panel "Search categories" field has been intentionally removed.
 * Category filtering by name is available internally through [state.categorySearchQuery]
 * driven by [onCategorySearch] but is NOT exposed as a visible UI control here.
 * Header Search owns the primary movie-search UX.
 *
 * The rail begins with system categories (ALL MOVIES / FAVOURITES / HISTORY) which are
 * prepended by [MoviesRepository.categories] and therefore appear first in [state.categories].
 */
@Composable
private fun MovieCategoryRail(
    state: MoviesUiState,
    firstFocus: FocusRequester,
    onCategory: (MovieCategory, Boolean) -> Unit,
    modifier: Modifier,
) {
    val colors = LocalWatchioColors.current
    // No category search field — show all categories as returned by the repository.
    // Repository always prepends: ALL MOVIES, FAVOURITES, HISTORY, then provider categories.
    val visible = state.categories
    val listState = rememberLazyListState()
    LaunchedEffect(visible, state.selectedCategory?.id) {
        val selectedIndex = visible.indexOfFirst { it.id == state.selectedCategory?.id }
        if (selectedIndex >= 0) {
            val layout = listState.layoutInfo
            val selectedItem = layout.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
            val fullyVisible = selectedItem != null &&
                selectedItem.offset >= layout.viewportStartOffset &&
                selectedItem.offset + selectedItem.size <= layout.viewportEndOffset
            if (!fullyVisible) listState.scrollToItem(selectedIndex)
        }
    }
    WatchioCard(browseLayer = BrowseLayer.OuterPanel, modifier = modifier.testTag("movie-category-panel"), surfaceRole = WatchioSurfaceRole.Panel, accent = colors.moviesAccent, minWidth = 0.dp, minHeight = 0.dp) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp).testTag("movie-categories")) {
            itemsIndexed(visible, key = { _, item -> item.id }) { index, category ->
                MovieCategoryRow(
                    category = category,
                    selected = category.id == state.selectedCategory?.id,
                    onClick = { categoryWasFocused -> onCategory(category, categoryWasFocused) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .then(if (category.id == state.selectedCategory?.id || (state.selectedCategory == null && index == 0)) Modifier.focusRequester(firstFocus) else Modifier)
                        .testTag("movie-category-${category.id}"),
                )
            }
        }
    }
}

/**
 * Compact category row for Movies category rail (Phase 14.2I.4).
 *
 * Sizing & Alignment:
 *  - Reduced rendered height (48dp) allowing significantly more category rows to fit vertically.
 *  - Vertically centered text via [Alignment.CenterStart] inside a full-height container.
 *  - Left horizontal text alignment with comfortable [12.dp] horizontal padding.
 *  - Preserves existing background, corner radius, and WHITE focus border from [WatchioCard].
 *  - Preserves existing theme colours: [colors.moviesAccent] when selected, [colors.focusGlow] glow.
 *
 * Text & Overflow Behaviour:
 *  - Inactive / unfocused: standard 1-line text with [TextOverflow.Ellipsis].
 *  - Focused / selected:
 *      * If text fits available width: stays static (no animation).
 *      * If text overflows available width: smoothly marquees left with [Modifier.basicMarquee].
 *  - When focus moves away: marquee stops immediately, resets to start position with ellipsis.
 */
@Composable
private fun MovieCategoryRow(
    category: MovieCategory,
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
        accent = if (selected) colors.moviesAccent else colors.focusGlow,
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
                }).testTag("movie-category-text-${category.id}"),
            )
        }
    }
}

// --------------------------------------------------------------------------
// Movie search overlay
// --------------------------------------------------------------------------

@Composable
private fun MovieSearchOverlay(
    query: String,
    results: List<WatchioSearchResult>,
    loading: Boolean,
    searchStartedAtElapsedMs: Long?,
    onSearch: (String) -> Unit,
    onSelect: (WatchioSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    var firstCardsReported by remember(query) { mutableStateOf(false) }
    var firstPosterReported by remember(query) { mutableStateOf(false) }
    LaunchedEffect(query, results) {
        if (!firstCardsReported && query.isNotBlank() && results.isNotEmpty() && searchStartedAtElapsedMs != null) {
            firstCardsReported = true
            android.util.Log.d(
                "WatchioMovieSearchUi",
                "event=first_cards elapsedMs=${android.os.SystemClock.elapsedRealtime() - searchStartedAtElapsedMs} resultCount=${results.size}",
            )
        }
    }
    SearchFocusDialog(
        onDismiss = onDismiss,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.54f))
            .imePadding()
            .testTag("movie-search-overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.76f).fillMaxHeight(0.98f).testTag("movie-search-panel"),
            color = colors.dialogSurface,
            shape = RoundedCornerShape(LocalWatchioRadii.current.lg),
        ) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().height(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Search movies", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onDismiss, modifier = Modifier.height(36.dp).testTag("movie-search-close")) { Text("Close") }
                }
                WatchioSearchTextField(
                    value = query,
                    onValueChange = onSearch,
                    label = "Search movies",
                    testTag = "movie-search-field",
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                )
                Row(
                    modifier = Modifier.height(36.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { onSearch("") }, modifier = Modifier.height(36.dp).testTag("movie-search-clear")) { Text("Clear") }
                    Text(
                        text = when {
                            query.isBlank() -> "Type to search movies"
                            loading -> "Searching…"
                            else -> "${results.size} results"
                        },
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.fillMaxSize().testTag("movie-search-results"),
                ) {
                    items(
                        items = results,
                        key = { "${it.providerId.value}:${it.contentId}" },
                        contentType = { "movie_card" },
                    ) { movie ->
                        Box(Modifier.testTag("movie-search-result")) {
                            MovieCard(
                                movie = movie,
                                onMovie = onSelect,
                                onMovieOptions = { onSelect(it) },
                                onPosterLoaded = {
                                    if (!firstPosterReported && searchStartedAtElapsedMs != null) {
                                        firstPosterReported = true
                                        android.util.Log.d(
                                            "WatchioMovieSearchUi",
                                            "event=first_poster elapsedMs=${android.os.SystemClock.elapsedRealtime() - searchStartedAtElapsedMs}",
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieCard(
    movie: WatchioSearchResult,
    onMovie: (WatchioSearchResult) -> Unit,
    onMovieOptions: (WatchioSearchResult) -> Unit,
    onPosterLoaded: (() -> Unit)? = null,
) {
    UnifiedPosterSearchCard(
        result = movie,
        testTagPrefix = "movie-search",
        onResult = onMovie,
        onArtworkLoaded = onPosterLoaded,
    )
}

// --------------------------------------------------------------------------
// Movie options dialog
// --------------------------------------------------------------------------

@Composable
private fun MovieOptionsDialog(movie: WatchioMovieItem, onDetails: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = optionsKeyGuard(),
        title = { Text("Movie Options") },
        text = { Text(movie.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        confirmButton = { TextButton(onClick = onDetails) { Text("View Details") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

// --------------------------------------------------------------------------
// Movie details screen
// --------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovieDetailsScreen(
    state: MovieDetailsUiState,
    onPlay: (Boolean) -> Unit,
    onTrailer: (String) -> Unit,
    onFavorite: () -> Unit,
    onDownload: () -> Unit = {},
    onBack: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val type = LocalWatchioTypography.current
    BackHandler(onBack = onBack)
    if (state.loading) {
        Box(Modifier.fillMaxSize().background(watchioScreenBackgroundColor()), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.moviesAccent)
        }
        return
    }
    val details = state.details ?: return
    val firstFocus = remember { FocusRequester() }
    var resumeDialogRequest by remember { mutableStateOf<ResumePlaybackRequest?>(null) }
    val resumable = remember(details.movie.resumePositionMs, details.movie.resumeDurationMs) {
        com.iamskorpz.watchioiptv.data.movies.MoviesRepository.shouldResumePosition(
            details.movie.resumePositionMs,
            details.movie.resumeDurationMs,
        )
    }

    LaunchedEffect(details.movie.id) { firstFocus.requestFocus() }
    Box(Modifier.fillMaxSize().background(Color.Black).testTag("movie-details")) {
        details.backdropUrl?.let {
            AsyncImage(
                model = it,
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
                title = "MOVIES",
                onBack = onBack,
                testTagPrefix = "movie-details",
                artworkReadability = true,
            )
            Spacer(Modifier.height(16.dp))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compactLandscape = maxWidth < 980.dp
                val posterWidth = if (compactLandscape) 140.dp else 165.dp
                val gap = if (compactLandscape) 20.dp else 28.dp

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    MovieDetailsPoster(
                        url = details.posterUrl,
                        modifier = Modifier
                            .width(posterWidth)
                            .aspectRatio(2f / 3f)
                            .testTag("movie-poster"),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 6.dp else 10.dp),
                    ) {
                        Text(
                            text = details.title,
                            color = colors.artworkTextPrimary,
                            style = type.screenTitle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("movie-title"),
                        )
                        val metaSummary = formatMovieMetaLine(details)
                        if (metaSummary.isNotBlank()) {
                            Text(
                                text = metaSummary,
                                color = colors.artworkTextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("movie-details-meta"),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MovieDetailsActionButton(
                                title = "Play",
                                accent = colors.moviesAccent,
                                isPrimary = true,
                                onClick = {
                                    if (resumable) {
                                        resumeDialogRequest = ResumePlaybackRequest(
                                            title = details.title,
                                            subtitle = "Movie",
                                            resumePositionMs = details.movie.resumePositionMs ?: 0L,
                                            durationMs = details.movie.resumeDurationMs,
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
                                    .testTag("movie-play-button"),
                            )
                            details.trailerKey?.takeIf { it.isNotBlank() }?.let { key ->
                                MovieDetailsActionButton(
                                    title = "Trailer",
                                    accent = colors.liveTvAccent,
                                    onClick = { onTrailer(key) },
                                    modifier = Modifier.testTag("movie-trailer-button"),
                                )
                            }
                            MovieDetailsActionButton(
                                title = if (details.movie.isFavorite) "Favourited" else "Favourite",
                                accent = colors.focusGlow,
                                icon = {
                                    HeartIcon(
                                        filled = details.movie.isFavorite,
                                        color = if (details.movie.isFavorite) colors.moviesAccent else colors.textPrimary,
                                    )
                                },
                                onClick = onFavorite,
                                modifier = Modifier.testTag("movie-favorite-button"),
                            )
                            MovieDetailsActionButton(
                                title = state.download.label,
                                accent = colors.focusGlow,
                                enabled = state.download.enabled,
                                onClick = onDownload,
                                modifier = Modifier.testTag("movie-download-button"),
                            )
                        }
                        Text(
                            text = state.download.message,
                            color = colors.artworkTextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.testTag("movie-download-status"),
                        )
                        Spacer(Modifier.height(4.dp))
                        MovieDetailRow("Director", details.director)
                        MovieDetailRow("Release Date", details.releaseDate)
                        MovieDetailRow("Genre", details.genre)
                        MovieDetailRow("Cast", details.cast)
                        if (!details.plot.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Plot",
                                color = colors.artworkTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                modifier = Modifier.testTag("movie-plot-header"),
                            )
                            Text(
                                text = details.plot,
                                color = colors.artworkTextSecondary,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth(0.95f)
                                    .testTag("movie-plot-text"),
                            )
                        }
                    }
                }
            }
        }
        resumeDialogRequest?.let { request ->
            ResumePlaybackDialog(request = request)
        }
    }
}

// --------------------------------------------------------------------------
// Movie player screen
// --------------------------------------------------------------------------

@Composable
fun MoviePlayerScreen(
    playerState: WatchioPlayerState,
    playerSettings: PlayerSettings,
    playerManager: WatchioPlayerManager,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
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
        Modifier.fillMaxSize().background(Color.Black).testTag("movie-player").focusRequester(surfaceFocus).focusable().clickable { controlsVisible = !controlsVisible }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { onSeek(-10_000L); true }
                    Key.DirectionRight -> { onSeek(10_000L); true }
                    Key.DirectionCenter, Key.Enter, Key.Spacebar -> { controlsVisible = true; true }
                    Key.Escape, Key.Back -> { onClose(); true }
                    else -> false
                }
            },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context -> FrameLayout(context).also { view ->
                view.keepScreenOn = shouldKeepScreenOn(playerState)
                playerManager.attachSurface(view)
            } },
            update = { view ->
                view.keepScreenOn = shouldKeepScreenOn(playerState)
                playerManager.attachSurface(view)
            },
            onRelease = { view ->
                view.keepScreenOn = false
                playerManager.detachSurface(view)
            },
        )
        val snapshot = playerManager.snapshot()
        if (controlsVisible && playerSettings.showPlayerControls) {
            Column(Modifier.align(Alignment.BottomCenter).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (snapshot.durationMs != null && snapshot.durationMs > 0L) {
                    LinearProgressIndicator(
                        progress = { (snapshot.positionMs.toFloat() / snapshot.durationMs).coerceIn(0f, 1f) },
                        color = LocalWatchioColors.current.moviesAccent,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WatchioFocusableCard("<< 10s", accent = LocalWatchioColors.current.focusGlow, onClick = { onSeek(-10_000L) })
                    WatchioFocusableCard(if (playerState is WatchioPlayerState.Playing) "Pause" else "Play", accent = LocalWatchioColors.current.moviesAccent, onClick = onPlayPause, modifier = Modifier.focusRequester(firstFocus))
                    WatchioFocusableCard("10s >>", accent = LocalWatchioColors.current.focusGlow, onClick = { onSeek(10_000L) })
                    WatchioFocusableCard("Back", accent = LocalWatchioColors.current.seriesAccent, onClick = onClose)
                }
            }
        } else if (controlsVisible) {
            WatchioFocusableCard(
                if (playerState is WatchioPlayerState.Playing) "Pause" else "Play",
                accent = LocalWatchioColors.current.moviesAccent,
                onClick = onPlayPause,
                modifier = Modifier.align(Alignment.BottomCenter).padding(28.dp).focusRequester(firstFocus),
            )
        }
        when (playerState) {
            is WatchioPlayerState.Connecting -> Text("Connecting...", color = Color.White, modifier = Modifier.align(Alignment.Center))
            is WatchioPlayerState.Buffering -> Text("Buffering...", color = Color.White, modifier = Modifier.align(Alignment.Center))
            is WatchioPlayerState.Failed -> Text(playerState.message, color = Color.White, modifier = Modifier.align(Alignment.Center))
            else -> Unit
        }
    }
}

// --------------------------------------------------------------------------
// Movie card
// --------------------------------------------------------------------------

/**
 * Poster card for the movie grid and search overlay (Phase 14.2I.3).
 *
 * Layout:
 *  - 2:3 aspect-ratio poster (dominant) with compact rating badge overlay at top-right
 *  - Fixed-height title region (52dp — reserves space for up to 2 lines at normal text sizes)
 *
 * Rating is formatted as "★ 6.5" in a dark translucent badge on the poster.
 * Zero, null, blank, or unparseable values are hidden (no badge).
 * There is no separate rating line below the title.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MovieCard(
    movie: WatchioMovieItem,
    modifier: Modifier = Modifier,
    showProgress: Boolean = false,
    onMovie: (WatchioMovieItem) -> Unit,
    onMovieOptions: (WatchioMovieItem) -> Unit,
    onPosterLoaded: () -> Unit = {},
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val formattedRating = movie.formattedRating ?: formatRating(movie.rating)
    val shape = RoundedCornerShape(radii.md)
    Column(
        modifier
            .watchioSemanticBorder(WatchioSurfaceRole.Card, shape, focused = focused)
            .background(if (focused) colors.moviesAccent.copy(alpha = 0.12f).browsePanel(true) else Color.Transparent, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onMovie(movie) },
                onLongClick = { onMovieOptions(movie) },
                onLongClickLabel = "Movie Options",
            )
            .focusable(interactionSource = interactionSource)
            .testTag("movie-card")
            .padding(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            Poster(movie.posterUrl, Modifier.fillMaxSize().testTag("movie-poster"), onPosterLoaded)
            if (formattedRating != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .background(Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("movie-rating-badge"),
                ) {
                    Text(
                        text = formattedRating,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.testTag("movie-rating"),
                    )
                }
            }
            if (showProgress) {
                val progress = remember(movie.resumePositionMs, movie.resumeDurationMs) {
                    val pos = movie.resumePositionMs
                    val dur = movie.resumeDurationMs
                    if (pos != null && dur != null && dur > 0L) {
                        (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    } else null
                }
                if (progress != null) {
                    WatchioProgressBar(
                        progress = progress,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .testTag("movie-progress-bar"),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // Fixed-height title region — all cards reserve identical vertical space.
        Box(Modifier.fillMaxWidth().height(52.dp).testTag("movie-title-region")) {
            Text(
                text = movie.name,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// --------------------------------------------------------------------------
// Poster & Movie Details Components
// --------------------------------------------------------------------------

@Composable
private fun Poster(url: String?, modifier: Modifier, onLoaded: () -> Unit = {}) {
    val colors = LocalWatchioColors.current
    Box(modifier.background(colors.surfaceElevated), contentAlignment = Alignment.Center) {
        if (url.isNullOrBlank()) Text("No Image", color = colors.textPrimary) else AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onSuccess = { onLoaded() },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun MovieDetailsPoster(url: String?, modifier: Modifier = Modifier) {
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
fun HeartIcon(
    filled: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    WatchioIcon(
        kind = WatchioIconKind.Favourite,
        tint = color,
        modifier = modifier.size(16.dp),
        filled = filled,
    )
}

@Composable
private fun MovieDetailsActionButton(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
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
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .focusable(enabled = enabled, interactionSource = interactionSource),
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
                    color = if (enabled) colors.textPrimary else colors.textMuted,
                    fontWeight = if (isPrimary || focused) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

// --------------------------------------------------------------------------
// Detail helpers
// --------------------------------------------------------------------------

@Composable
private fun MovieDetailRow(label: String, value: String?) {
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

@Suppress("unused")
@Composable
private fun DetailRow(label: String, value: String?) {
    value?.takeIf { it.isNotBlank() } ?: return
    Text("$label: $value", color = LocalWatchioColors.current.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Suppress("unused")
private fun metaLine(details: MovieDetails): String = listOfNotNull(details.releaseDate, details.runtime, details.genre, details.rating)
    .filter { it.isNotBlank() }
    .joinToString("  |  ")

// --------------------------------------------------------------------------
// Metadata & Rating formatting
// --------------------------------------------------------------------------

/**
 * Extracts a 4-digit release year from various date string formats.
 *
 * Supports: "2016-01-01", "2016/01/01", "2016", "Jan 2016".
 * Returns null if no valid 4-digit year is present.
 */
internal fun extractReleaseYear(dateStr: String?): String? {
    if (dateStr.isNullOrBlank()) return null
    val trimmed = dateStr.trim()
    val match = Regex("""\b(19\d{2}|20\d{2})\b""").find(trimmed)
    return match?.value
}

/**
 * Parses and formats movie runtime into a clean, human-readable display string.
 *
 * Examples:
 *  - "01:51:15" or "1:51:15" -> "1h 51m"
 *  - "00:45:00" -> "45m"
 *  - "111" or "111 min" or "111 mins" -> "1h 51m"
 *  - "45" -> "45m"
 *  - "1h 51m" -> "1h 51m"
 *  - null / blank / invalid -> null
 */
internal fun formatRuntime(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim()

    // Case 1: HH:MM:SS or H:MM:SS
    val hmsMatch = Regex("""^(\d{1,2}):(\d{2}):(\d{2})$""").matchEntire(trimmed)
    if (hmsMatch != null) {
        val hours = hmsMatch.groupValues[1].toIntOrNull() ?: 0
        val mins = hmsMatch.groupValues[2].toIntOrNull() ?: 0
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            mins > 0 -> "${mins}m"
            else -> null
        }
    }

    // Case 2: MM:SS or M:SS
    val msMatch = Regex("""^(\d{1,3}):(\d{2})$""").matchEntire(trimmed)
    if (msMatch != null) {
        val totalMins = msMatch.groupValues[1].toIntOrNull() ?: 0
        val hours = totalMins / 60
        val mins = totalMins % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            mins > 0 -> "${mins}m"
            else -> null
        }
    }

    // Case 3: "111 min" or "111 mins" or "111m"
    val minWordMatch = Regex("""^(\d+)\s*(?:min|mins|minute|minutes|m)$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
    if (minWordMatch != null) {
        val totalMins = minWordMatch.groupValues[1].toIntOrNull() ?: 0
        if (totalMins <= 0) return null
        val hours = totalMins / 60
        val mins = totalMins % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    // Case 4: Already formatted like "1h 51m" or "2h" or "45m"
    val formattedMatch = Regex("""^(\d+h(?:\s*\d+m)?|\d+m)$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
    if (formattedMatch != null) {
        return trimmed
    }

    // Case 5: Raw numeric value (either minutes or seconds)
    val num = trimmed.toIntOrNull()
    if (num != null && num > 0) {
        // If > 300, treat as seconds (e.g. 6660s = 111m = 1h 51m)
        val totalMins = if (num > 300) num / 60 else num
        if (totalMins <= 0) return null
        val hours = totalMins / 60
        val mins = totalMins % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    return null
}

/**
 * Builds a clean, bullet-separated metadata summary line from valid movie fields.
 *
 * Example: "2016 • 1h 51m • Crime, Thriller • ★ 5.0"
 */
internal fun formatMovieMetaLine(details: MovieDetails): String {
    val year = extractReleaseYear(details.releaseDate)
    val runtime = formatRuntime(details.runtime)
    val genre = details.genre?.takeIf { it.isNotBlank() }
    val rating = formatRating(details.rating)

    return listOfNotNull(year, runtime, genre, rating)
        .joinToString(" • ")
}

/**
 * Formats a raw rating string from the provider into a display string.
 *
 * Rules:
 *  - null / blank → null (hidden)
 *  - parse failure → null (hidden)
 *  - value ≤ 0 or NaN → null (hidden)
 *  - value > 0 → "★ X.X" (one decimal place)
 *
 * Examples: "6.458" → "★ 6.5", "7" → "★ 7.0", "0" → null, "" → null.
 */
internal fun formatRating(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val value = raw.trim().toDoubleOrNull() ?: return null
    if (value <= 0.0 || value.isNaN() || value.isInfinite()) return null
    return "★ ${"%.1f".format(value)}"
}

// --------------------------------------------------------------------------
// YouTube trailer
// --------------------------------------------------------------------------

fun openYoutubeTrailer(context: android.content.Context, key: String) {
    val error = externalActionError("No app can open this trailer. Enable YouTube or a web browser.") {
        context.startActivity(Intent(Intent.ACTION_VIEW, "https://www.youtube.com/watch?v=$key".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    if (error != null) android.widget.Toast.makeText(context, error, android.widget.Toast.LENGTH_LONG).show()
}

@Suppress("unused")
private fun resumeTitle(movie: WatchioMovieItem): String =
    if ((movie.resumePositionMs ?: 0L) > 60_000L) "Resume" else "Play"
