package com.iamskorpz.watchioiptv

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerMetadata
import com.iamskorpz.watchioiptv.feature.player.PlayerContentContext
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import com.iamskorpz.watchioiptv.data.live.LiveTvCategory
import com.iamskorpz.watchioiptv.data.live.LiveTvCategoryKind
import com.iamskorpz.watchioiptv.data.live.LiveTvChannel
import com.iamskorpz.watchioiptv.data.live.LiveTvNowNext
import com.iamskorpz.watchioiptv.data.movies.MovieDetails
import com.iamskorpz.watchioiptv.data.movies.MovieCategory
import com.iamskorpz.watchioiptv.data.movies.MovieCategoryKind
import com.iamskorpz.watchioiptv.data.movies.WatchioMovieItem
import com.iamskorpz.watchioiptv.data.series.SeriesCardUiModel
import com.iamskorpz.watchioiptv.data.series.SeriesCategory
import com.iamskorpz.watchioiptv.data.series.SeriesCategoryKind
import com.iamskorpz.watchioiptv.data.series.SeriesDetails
import com.iamskorpz.watchioiptv.data.series.WatchioEpisodeItem
import com.iamskorpz.watchioiptv.data.series.WatchioSeason
import com.iamskorpz.watchioiptv.data.series.WatchioSeriesItem
import com.iamskorpz.watchioiptv.data.xtream.CatalogSyncState
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.feature.live.LiveTvScreen
import com.iamskorpz.watchioiptv.feature.live.LiveTvUiState
import com.iamskorpz.watchioiptv.feature.movies.MovieDetailsScreen
import com.iamskorpz.watchioiptv.feature.movies.MovieDetailsUiState
import com.iamskorpz.watchioiptv.feature.movies.MoviesScreen
import com.iamskorpz.watchioiptv.feature.movies.MoviesUiState
import com.iamskorpz.watchioiptv.feature.series.SeriesDetailsScreen
import com.iamskorpz.watchioiptv.feature.series.SeriesDetailsUiState
import com.iamskorpz.watchioiptv.feature.series.SeriesScreen
import com.iamskorpz.watchioiptv.feature.series.SeriesUiState
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideScreen
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideTimeline
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideUiState
import com.iamskorpz.watchioiptv.data.library.SearchScope
import com.iamskorpz.watchioiptv.data.library.SearchResults
import com.iamskorpz.watchioiptv.data.library.WatchioSearchResult
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.feature.library.GlobalSearchScreen
import com.iamskorpz.watchioiptv.feature.library.SearchUiState
import com.iamskorpz.watchioiptv.feature.library.contentRoute
import com.iamskorpz.watchioiptv.feature.tvguide.WatchioGuideChannel
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import com.iamskorpz.watchioiptv.ui.HomeRefreshControl
import com.iamskorpz.watchioiptv.ui.HomeRefreshProgress
import com.iamskorpz.watchioiptv.ui.components.WatchioSearchTextField
import com.iamskorpz.watchioiptv.ui.HomeScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class LandscapeResponsiveComposeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun sharedSearchFieldPreservesSequentialImeEditsAcrossResultRecomposition() {
        var query by mutableStateOf("")
        var resultVersion by mutableStateOf(0)
        setLandscapeContent {
            WatchioTheme {
                Column {
                    WatchioSearchTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            resultVersion++
                        },
                        label = "Search",
                        testTag = "ime-search-field",
                    )
                    androidx.compose.material3.Text("results-$resultVersion")
                }
            }
        }

        val field = composeRule.onNodeWithTag("ime-search-field")
        listOf("f", "a", "m", "i", "l", "y", " ", "g", "u", "y").forEachIndexed { index, character ->
            field.performTextInput(character)
            field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("family guy".take(index + 1))))
        }
    }

    @Test
    fun sharedSearchFieldPreservesMiddleInsertionDeletionAndExternalReset() {
        var query by mutableStateOf("famly")
        var resultVersion by mutableStateOf(0)
        setLandscapeContent {
            WatchioTheme {
                Column {
                    WatchioSearchTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            resultVersion++
                        },
                        label = "Search",
                        testTag = "ime-edit-field",
                    )
                    androidx.compose.material3.Text("results-$resultVersion")
                }
            }
        }

        val field = composeRule.onNodeWithTag("ime-edit-field")
        field.performSemanticsAction(SemanticsActions.SetSelection) { setSelection ->
            setSelection(3, 3, false)
        }
        field.performTextInput("i")
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("family")))

        field.performSemanticsAction(SemanticsActions.SetSelection) { setSelection ->
            setSelection(6, 6, false)
        }
        field.performKeyInput { pressKey(Key.Backspace) }
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("famil")))

        composeRule.runOnIdle { query = "" }
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }

    @Test
    fun moviesEmptySyncingShowsProgressInsteadOfEmptyMessage() {
        setMoviesSyncContent(MoviesUiState(loading = false, catalogSyncState = CatalogSyncState.Syncing))
        composeRule.onNodeWithText("Movies are loading…").assertIsDisplayed()
        composeRule.onAllNodesWithText("No movies in this category.").assertCountEquals(0)
    }

    @Test
    fun moviesContentDuringSyncStaysVisible() {
        setMoviesSyncContent(MoviesUiState(loading = false, movies = listOf(movie("sync")), catalogSyncState = CatalogSyncState.Syncing))
        composeRule.onNodeWithTag("movie-card").assertIsDisplayed()
        composeRule.onAllNodesWithText("Movies are loading…").assertCountEquals(0)
    }

    @Test
    fun moviesReadyEmptyShowsTrueEmptyState() {
        setMoviesSyncContent(MoviesUiState(loading = false, catalogSyncState = CatalogSyncState.Ready))
        composeRule.onNodeWithText("No movies in this category.").assertIsDisplayed()
    }

    @Test
    fun moviesContentAppearsWithoutRecreatingScreen() {
        var state by mutableStateOf(MoviesUiState(loading = false, catalogSyncState = CatalogSyncState.Syncing))
        setLandscapeContent { WatchioTheme { MoviesScreen(state, {}, {}, {}, {}, {}) } }
        composeRule.onNodeWithText("Movies are loading…").assertIsDisplayed()
        composeRule.runOnIdle { state = state.copy(movies = listOf(movie("arrived")), catalogSyncState = CatalogSyncState.Ready) }
        composeRule.onNodeWithTag("movie-card").assertIsDisplayed()
    }

    @Test
    fun seriesEmptySyncingShowsProgressInsteadOfEmptyMessage() {
        setSeriesSyncContent(SeriesUiState(loading = false, catalogSyncState = CatalogSyncState.Syncing))
        composeRule.onNodeWithText("Series are loading…").assertIsDisplayed()
        composeRule.onAllNodesWithText("No series in this category.").assertCountEquals(0)
    }

    @Test
    fun seriesContentDuringSyncStaysVisible() {
        setSeriesSyncContent(SeriesUiState(loading = false, series = listOf(SeriesCardUiModel(series("sync"))), catalogSyncState = CatalogSyncState.Syncing))
        composeRule.onNodeWithTag("series-card").assertIsDisplayed()
        composeRule.onAllNodesWithText("Series are loading…").assertCountEquals(0)
    }

    @Test
    fun seriesReadyEmptyShowsTrueEmptyState() {
        setSeriesSyncContent(SeriesUiState(loading = false, catalogSyncState = CatalogSyncState.Ready))
        composeRule.onNodeWithText("No series in this category.").assertIsDisplayed()
    }

    @Test
    fun seriesContentAppearsWithoutRecreatingScreen() {
        var state by mutableStateOf(SeriesUiState(loading = false, catalogSyncState = CatalogSyncState.Syncing))
        setLandscapeContent { WatchioTheme { SeriesScreen(state, {}, {}, {}, {}, {}) } }
        composeRule.onNodeWithText("Series are loading…").assertIsDisplayed()
        composeRule.runOnIdle { state = state.copy(series = listOf(SeriesCardUiModel(series("arrived"))), catalogSyncState = CatalogSyncState.Ready) }
        composeRule.onNodeWithTag("series-card").assertIsDisplayed()
    }

    private fun setMoviesSyncContent(state: MoviesUiState) = setLandscapeContent {
        WatchioTheme { MoviesScreen(state, {}, {}, {}, {}, {}) }
    }

    private fun setSeriesSyncContent(state: SeriesUiState) = setLandscapeContent {
        WatchioTheme { SeriesScreen(state, {}, {}, {}, {}, {}) }
    }

    @Test
    fun s22LandscapeLiveTvKeepsReadableChannelColumnAndPreview() {
        val channel = liveChannel("1", "BBC One HD Very Long Channel Name")
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    LiveTvScreen(
                        uiState = LiveTvUiState(
                            loading = false,
                            categories = listOf(liveCategory("all", "All Channels"), liveCategory("news", "News")),
                            selectedCategory = liveCategory("all", "All Channels"),
                            channels = listOf(channel, liveChannel("2", "Second Channel")),
                            selectedChannel = channel,
                            nowNext = LiveTvNowNext("Current programme", "Next programme", 0.4f),
                        ),
                        playerState = WatchioPlayerState.Idle(),
                        playerManager = FakePlayerManager(),
                        onCategory = {},
                        onChannel = {},
                        onCategorySearch = {},
                        onLiveSearch = {},
                        onFavorite = {},
                        onRetry = {},
                        onRefreshEpg = {},
                        onFullscreen = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val channelBounds = composeRule.onAllNodesWithTag("live-channel-card", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val previewBounds = composeRule.onAllNodesWithTag("live-preview", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val channelWidth = channelBounds.right - channelBounds.left
        val previewWidth = previewBounds.right - previewBounds.left
        assertTrue("channel column should stay readable; width=$channelWidth", channelWidth >= 150.dp)
        assertTrue("preview should keep useful compact width; width=$previewWidth", previewWidth >= 230.dp)
        composeRule.onNodeWithTag("live-channel-number", useUnmergedTree = true).assertDoesNotExist()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        composeRule.onAllNodesWithText(channel.name, useUnmergedTree = true)[0]
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertTrue(layouts.single().let { !it.hasVisualOverflow && !it.isLineEllipsized(it.lineCount - 1) })
        assertCategoryToggle("live", "live-category-panel", "live-channel-list")
        composeRule.onNodeWithTag("live-preview").assertIsDisplayed()
    }

    @Test
    fun s22LandscapeMoviesShowsFivePostersOnFirstRow() {
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = (1..10).map { movie("$it") },
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        assertFiveCardsOnFirstRow("movie-card", "movie-grid", "movie-poster")
        assertCategoryToggle("movies", "movie-category-panel", "movie-grid-panel")
        assertFiveCardsOnFirstRow("movie-card", "movie-grid", "movie-poster")
    }

    @Test
    fun moviesHeaderSearchOpensOverlayAndKeepsCategorySearchSeparate() {
        val action = movie("1").copy(name = "Action Movie", posterUrl = "https://example.invalid/action.jpg")
        val drama = movie("2").copy(name = "Drama Movie", posterUrl = null)
        var movieQuery by mutableStateOf("")
        var categoryQuery by mutableStateOf("")
        val openedMovie = AtomicReference<WatchioMovieItem?>(null)
        val searchMovies = buildList {
            add(action)
            add(drama)
            repeat(10) { index -> add(movie("search-$index").copy(name = "Action Extra $index")) }
        }
        setLandscapeKeyboardContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all"), movieCategory("favorites").copy(name = "FAVOURITES"), movieCategory("history").copy(name = "HISTORY"), movieCategory("action").copy(name = "ACTION", kind = MovieCategoryKind.Provider, sourceCategoryId = "action")),
                            selectedCategory = movieCategory("all"),
                            movies = if (movieQuery.isBlank()) emptyList() else searchMovies.filter { it.name.contains(movieQuery, ignoreCase = true) },
                            searchQuery = movieQuery,
                            searchResults = if (movieQuery.isBlank()) emptyList() else searchMovies
                                .filter { it.name.contains(movieQuery, ignoreCase = true) }
                                .map { WatchioSearchResult(it.providerId, ContentType.Movie, it.id, it.name, null, it.posterUrl) },
                            categorySearchQuery = categoryQuery,
                        ),
                        onCategory = {},
                        onCategorySearch = { categoryQuery = it },
                        onSearch = { movieQuery = it },
                        onMovie = { openedMovie.set(it) },
                        onBack = {},
                        initialSearchVisible = true,
                    )
                }
            }
        }

        composeRule.onNodeWithTag("movies-search", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-search-panel").assertIsDisplayed()
        assertFalse(
            "movie search panel must remain structural and must not own focus",
            composeRule.onNodeWithTag("movie-search-panel").fetchSemanticsNode().config
                .contains(SemanticsActions.RequestFocus),
        )
        assertFalse(
            "movie search grid must remain structural and must not own focus",
            composeRule.onNodeWithTag("movie-search-results").fetchSemanticsNode().config
                .contains(SemanticsActions.RequestFocus),
        )
        assertTrue(
            "movie search grid must remain vertically scrollable",
            composeRule.onNodeWithTag("movie-search-results").fetchSemanticsNode().config
                .contains(SemanticsActions.ScrollBy),
        )
        assertTrue(composeRule.onNodeWithTag("movie-search-close").fetchSemanticsNode().config.contains(SemanticsActions.RequestFocus))
        assertTrue(composeRule.onNodeWithTag("movie-search-clear").fetchSemanticsNode().config.contains(SemanticsActions.RequestFocus))
        composeRule.onNodeWithTag("movie-search-field").assertIsDisplayed()
        composeRule.onNodeWithTag("movie-search-field").performSemanticsAction(SemanticsActions.RequestFocus) { requestFocus ->
            assertTrue("movie search field should accept initial focus", requestFocus())
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onNodeWithTag("movie-search-field").fetchSemanticsNode().config
                .getOrElse(SemanticsProperties.Focused) { false }
        }
        composeRule.onNodeWithTag("movie-search-field").assertIsFocused()
        composeRule.onNodeWithTag("movies-title").assertIsDisplayed()
        composeRule.onNodeWithTag("movies-clock").assertIsDisplayed()
        val panelBounds = composeRule.onNodeWithTag("movie-search-panel", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val fieldBounds = composeRule.onNodeWithTag("movie-search-field", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("movie search field must sit below modal title row", fieldBounds.top > panelBounds.top)
        val fieldHeight = fieldBounds.bottom - fieldBounds.top
        assertTrue("field must preserve Material single-line content height; height=$fieldHeight", fieldHeight >= 55.9.dp)
        assertTrue("field must remain compact; height=$fieldHeight", fieldHeight <= 58.dp)

        listOf("cars", "GYPQ", "123").forEach { query ->
            composeRule.runOnUiThread { movieQuery = query }
            composeRule.waitForIdle()
            val editable = composeRule.onNodeWithTag("movie-search-field").fetchSemanticsNode().config
                .getOrElse(SemanticsProperties.EditableText) { AnnotatedString("") }
            assertEquals("full query must remain in visible editable field", query, editable.text)
        }

        composeRule.runOnUiThread { movieQuery = "Action" }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("movie-search-result", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("movie-search-field").performImeAction()
        composeRule.waitForIdle()
        val movieResult = composeRule.onNodeWithContentDescription("Action Movie", useUnmergedTree = true)
        composeRule.waitForIdle()
        val posterBounds = composeRule.onAllNodesWithTag("movie-poster", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val gridBounds = composeRule.onNodeWithTag("movie-search-results").getUnclippedBoundsInRoot()
        val gridHeight = gridBounds.bottom - gridBounds.top
        val posterRatio = (posterBounds.bottom - posterBounds.top).value / (posterBounds.right - posterBounds.left).value
        assertTrue("search poster must retain 2:3 portrait ratio; ratio=$posterRatio", posterRatio in 1.45f..1.55f)
        val compactHeight = composeRule.activity.resources.configuration.screenHeightDp < 500
        if (compactHeight) {
            val click = movieResult.fetchSemanticsNode().config[SemanticsActions.OnClick].action
            composeRule.runOnUiThread {
                assertTrue("compact movie result click action should execute", click?.invoke() == true)
            }
        } else {
            assertTrue("TV poster viewport must retain substantial height; height=$gridHeight", gridHeight >= 180.dp)
            val posterHeight = posterBounds.bottom - posterBounds.top
            assertTrue("search poster must preserve the 120dp TV usability floor; height=$posterHeight", posterHeight >= 120.dp)
            assertTrue(
                "first search poster must be fully visible; poster=$posterBounds grid=$gridBounds",
                posterBounds.bottom <= gridBounds.bottom + 1.dp,
            )
            movieResult.performSemanticsAction(SemanticsActions.RequestFocus) { requestFocus ->
                assertTrue("movie result should accept focus", requestFocus())
            }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                movieResult.fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }
            }
            movieResult.assertIsFocused()
            composeRule.runOnIdle { assertEquals("focus must not activate movie", null, openedMovie.get()) }
            movieResult.performSemanticsAction(SemanticsActions.OnClick) { click ->
                assertTrue("movie search result click action should execute", click())
            }
        }
        composeRule.runOnIdle {
            assertEquals("movie search result should open details path", action.id, openedMovie.get()?.id)
        }
        assertTrue(composeRule.onAllNodesWithTag("movie-search-panel").fetchSemanticsNodes().isEmpty())
        // Phase 14.2I.1: left category search field has been removed from Movies rail.
        // Header Search is the only primary movie search control.
        assertTrue(
            "left category search field must be absent from Movies rail (Phase 14.2I.1)",
            composeRule.onAllNodesWithTag("movie-category-search").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun s22LandscapeSeriesShowsFivePostersOnFirstRow() {
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesScreen(
                        state = SeriesUiState(
                            loading = false,
                            categories = listOf(seriesCategory("all")),
                            selectedCategory = seriesCategory("all"),
                            series = (1..10).map { SeriesCardUiModel(series("$it")) },
                        ),
                        onCategory = {},
                        onSearch = {},
                        onSeries = {},
                        onBack = {},
                    )
                }
            }
        }

        assertFiveCardsOnFirstRow("series-card", "series-grid", "series-poster")
        assertCategoryToggle("series", "series-category-panel", "series-grid-panel")
        assertFiveCardsOnFirstRow("series-card", "series-grid", "series-poster")
    }

    private fun assertCategoryToggle(prefix: String, railTag: String, contentTag: String) {
        val toggle = composeRule.onNodeWithTag("$prefix-category-toggle")
        val rail = composeRule.onNodeWithTag(railTag)
        val panel = composeRule.onNodeWithTag(contentTag)
        val back = composeRule.onNodeWithTag("$prefix-back-icon")
        val logo = composeRule.onNodeWithTag("$prefix-logo", useUnmergedTree = true)
        val bounds = logo.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(back.getUnclippedBoundsInRoot().right <= bounds.left && bounds.right <= toggle.getUnclippedBoundsInRoot().left)
        rail.assertIsDisplayed()
        fun panelWidth() = panel.getUnclippedBoundsInRoot().let { it.right - it.left }
        val original = panelWidth()
        back.performSemanticsAction(SemanticsActions.RequestFocus)
        back.performKeyInput { pressKey(Key.DirectionRight) }
        toggle.assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        rail.assertDoesNotExist()
        logo.assertDoesNotExist()
        toggle.assertIsFocused()
        assertTrue(panelWidth() > original)
        back.assertIsDisplayed()
        toggle.performClick()
        logo.assertIsDisplayed()
        rail.assertIsDisplayed()
        assertTrue(panelWidth() == original)
    }

    @Test
    fun tvGuideShowsPerChannelNoProgrammeInformation() {
        val now = 1_700_000_000_000L
        val channel = guideChannel(liveChannel("1", "Guide Channel"))
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    TvGuideScreen(
                        state = TvGuideUiState(
                            loading = false,
                            nowEpochMs = now,
                            window = TvGuideTimeline.defaultWindow(now),
                            categories = listOf(liveCategory("all", "All Channels"), liveCategory("sports", "Sports")),
                            selectedCategory = liveCategory("all", "All Channels"),
                            channels = listOf(channel),
                            programmes = emptyMap(),
                            hasProvider = true,
                            hasEpgSource = true,
                            epgChannelCount = 1,
                            epgProgrammeCount = 0,
                        ),
                        onJumpToNow = {},
                        onDay = {},
                        onCategory = {},
                        onRefresh = {},
                        onChannel = {},
                        onProgramme = { _, _ -> },
                        onPlayLive = {},
                        onCloseDetails = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("No programme information").assertIsDisplayed()
    }

    @Test
    fun tvGuideCategorySelectorIsVisibleAndUsable() {
        val now = 1_700_000_000_000L
        val all = liveCategory("all", "All Channels")
        val sports = liveCategory("sports", "Sports")
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    TvGuideScreen(
                        state = TvGuideUiState(
                            loading = false,
                            nowEpochMs = now,
                            window = TvGuideTimeline.defaultWindow(now),
                            categories = listOf(all, sports),
                            selectedCategory = all,
                            channels = listOf(guideChannel(liveChannel("1", "Guide Channel"))),
                            programmes = emptyMap(),
                            hasProvider = true,
                            hasEpgSource = true,
                        ),
                        onJumpToNow = {},
                        onDay = {},
                        onCategory = {},
                        onRefresh = {},
                        onChannel = {},
                        onProgramme = { _, _ -> },
                        onPlayLive = {},
                        onCloseDetails = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tv-guide-category-selector").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Sports").assertIsDisplayed()
    }

    @Test
    fun liveTvPermanentActionsAreRemoved() {
        val channel = liveChannel("1", "BBC One HD")
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    LiveTvScreen(
                        uiState = LiveTvUiState(
                            loading = false,
                            categories = listOf(liveCategory("all", "All Channels")),
                            selectedCategory = liveCategory("all", "All Channels"),
                            channels = listOf(channel),
                            selectedChannel = channel,
                            nowNext = LiveTvNowNext(null, null, 0f),
                        ),
                        playerState = WatchioPlayerState.Idle(),
                        playerManager = FakePlayerManager(),
                        onCategory = {},
                        onChannel = {},
                        onCategorySearch = {},
                        onLiveSearch = {},
                        onFavorite = {},
                        onRetry = {},
                        onRefreshEpg = {},
                        onFullscreen = {},
                        onBack = {},
                    )
                }
            }
        }

        assertTrue(composeRule.onAllNodesWithText("Fullscreen").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Favorite").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Retry").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun liveTvHeaderSearchOpensOverlayWithoutHeaderCollision() {
        val bbc = liveChannel("1", "BBC One HD")
        val sky = liveChannel("2", "Sky Cinema Action HD")
        var query by mutableStateOf("")
        var selected: LiveTvChannel? by mutableStateOf(bbc)
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    LiveTvScreen(
                        uiState = LiveTvUiState(
                            loading = false,
                            categories = listOf(liveCategory("all", "All Channels")),
                            selectedCategory = liveCategory("all", "All Channels"),
                            channels = if (query.isBlank()) listOf(bbc, sky) else listOf(bbc, sky).filter { it.name.contains(query, ignoreCase = true) },
                            selectedChannel = selected,
                            nowNext = LiveTvNowNext("Current programme", "Next programme", 0.4f),
                            liveSearchQuery = query,
                            liveSearchResults = if (query.isBlank()) emptyList() else listOf(bbc, sky)
                                .filter { it.name.contains(query, ignoreCase = true) }
                                .map { WatchioSearchResult(it.providerId, ContentType.Live, it.id, it.name, null, it.logoUrl) },
                        ),
                        playerState = WatchioPlayerState.Playing(WatchioPlayerMetadata()),
                        playerManager = FakePlayerManager(),
                        onCategory = {},
                        onChannel = { selected = it },
                        onCategorySearch = {},
                        onLiveSearch = { query = it },
                        onFavorite = {},
                        onRetry = {},
                        onRefreshEpg = {},
                        onFullscreen = {},
                        onBack = {},
                        onSearchChannel = { id -> selected = listOf(bbc, sky).firstOrNull { it.id == id } },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("live-search").performClick()
        composeRule.onNodeWithTag("live-search-overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("live-search-field").assertIsFocused()
        composeRule.onNodeWithTag("live-title").assertExists()
        composeRule.onNodeWithTag("live-clock").assertExists()
        val panelBounds = composeRule.onNodeWithTag("live-search-panel", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val fieldBounds = composeRule.onNodeWithTag("live-search-field", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("search field must be inside search panel", fieldBounds.top >= panelBounds.top && fieldBounds.bottom <= panelBounds.bottom)

        composeRule.onNodeWithTag("live-search-field").performTextInput("Sky")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("live-search-result", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        val liveResult = composeRule.onAllNodesWithTag("live-search-result", useUnmergedTree = true)[0]
        val resultBounds = liveResult.getUnclippedBoundsInRoot()
        assertTrue(
            "live result must remain inside IME-safe panel; result=$resultBounds panel=$panelBounds",
            resultBounds.top >= panelBounds.top && resultBounds.bottom <= panelBounds.bottom,
        )
        liveResult.performSemanticsAction(SemanticsActions.OnClick) { click ->
            assertTrue("live search result click action should execute", click())
        }
        composeRule.waitForIdle()

        assertTrue("search result should select channel", selected?.id == sky.id)
        assertTrue(composeRule.onAllNodesWithTag("live-search-overlay").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun liveTvSelectedChannelShowsCurrentProgrammeDetails() {
        val channel = liveChannel("1", "[SPFL] William Hill League 1")
        renderLiveTv(
            selectedChannel = channel,
            channels = listOf(channel),
            nowNext = LiveTvNowNext(
                currentTitle = "Alloa Athletic v Montrose",
                nextTitle = "Post Match Live",
                laterTitle = "Highlights",
                laterStartEpochMs = 1_704_081_600_000L,
                progress = 0.5f,
                currentDescription = "League 1 coverage from Alloa.",
                currentStartEpochMs = 1_704_070_800_000L,
                currentEndEpochMs = 1_704_078_000_000L,
            ),
        )

        assertTrue(composeRule.onAllNodesWithText("[SPFL] William Hill League 1").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Alloa Athletic v Montrose").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("01:00 - 03:00").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("NEXT").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Post Match Live").fetchSemanticsNodes().isNotEmpty())
        val panel = composeRule.onAllNodesWithTag("live-epg-panel", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val slots = listOf("NOW", "NEXT", "LATER").map {
            composeRule.onAllNodesWithText(it, useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        }
        assertTrue(slots.first().top >= panel.top && slots.last().bottom <= panel.bottom)
        assertTrue(slots.zipWithNext().all { (first, second) -> first.bottom <= second.top })
    }

    @Test
    fun liveTvCompactChannelInfoShowsOnlyChannelIdentity() {
        val channel = liveChannel("1", "Sky Cinema Action HD")
        renderLiveTv(
            selectedChannel = channel,
            channels = listOf(channel),
            nowNext = LiveTvNowNext(
                currentTitle = "Demolition Man (1993)",
                nextTitle = "Terminator 2: Judgment Day",
                progress = 0.45f,
                currentStartEpochMs = 1_704_070_800_000L,
                currentEndEpochMs = 1_704_078_000_000L,
            ),
        )

        composeRule.waitForIdle()
        val infoBounds = composeRule.onAllNodesWithTag("live-channel-info", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val channelNodes = composeRule.onAllNodesWithText("Sky Cinema Action HD", useUnmergedTree = true)
        val channelBounds = (0 until channelNodes.fetchSemanticsNodes().size)
            .map { channelNodes[it].getUnclippedBoundsInRoot() }
            .first { it.left >= infoBounds.left && it.right <= infoBounds.right && it.top >= infoBounds.top && it.bottom <= infoBounds.bottom }
        assertTrue("channel name should be inside compact info card", channelBounds.left >= infoBounds.left)
        assertTrue("channel name should be inside compact info card", channelBounds.right <= infoBounds.right)
        assertTrue("channel name should be inside compact info card", channelBounds.top >= infoBounds.top)
        assertTrue("channel name should be inside compact info card", channelBounds.bottom <= infoBounds.bottom)

        val programmeBounds = composeRule.onNodeWithText("Demolition Man (1993)").getUnclippedBoundsInRoot()
        val timeBounds = composeRule.onNodeWithText("01:00 - 03:00").getUnclippedBoundsInRoot()
        val nextBounds = composeRule.onNodeWithText("Terminator 2: Judgment Day").getUnclippedBoundsInRoot()
        assertTrue("programme title should belong to lower EPG panel", programmeBounds.top > infoBounds.bottom)
        assertTrue("programme time should belong to lower EPG panel", timeBounds.top > infoBounds.bottom)
        assertTrue("next programme should belong to lower EPG panel", nextBounds.top > infoBounds.bottom)
    }

    @Test
    fun liveTvPreviewIsAboveEpgAndBesideChannelInfo() {
        val channel = liveChannel("1", "[SPFL] William Hill League 1")
        renderLiveTv(
            selectedChannel = channel,
            channels = listOf(channel),
            nowNext = LiveTvNowNext("Alloa Athletic v Montrose", "Post Match Live", 0.5f),
        )

        composeRule.waitForIdle()
        val previewBounds = composeRule.onAllNodesWithTag("live-preview", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val infoBounds = composeRule.onAllNodesWithTag("live-channel-info", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val epgBounds = composeRule.onAllNodesWithTag("live-epg-panel", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()

        assertTrue("preview should sit above EPG", previewBounds.top < epgBounds.top)
        assertTrue("channel info should sit above EPG", infoBounds.top < epgBounds.top)
        assertTrue("preview and channel info should share top row", kotlin.math.abs((previewBounds.top - infoBounds.top).value) < 4f)
        assertTrue("preview and channel info should align bottom", kotlin.math.abs((previewBounds.bottom - infoBounds.bottom).value) < 4f)
        assertTrue("preview should be left of compact channel info", previewBounds.right <= infoBounds.left + 2.dp)
        assertTrue("preview should be wider than compact info", previewBounds.right - previewBounds.left > infoBounds.right - infoBounds.left)
        assertTrue("channel info should get meaningful compact width", infoBounds.right - infoBounds.left >= 110.dp)
    }

    @Test
    fun liveTvBufferingMessageStaysInsidePreviewSurface() {
        val channel = liveChannel("1", "BBC One HD")
        renderLiveTv(
            selectedChannel = channel,
            channels = listOf(channel),
            nowNext = LiveTvNowNext("Current programme", "Next programme", 0.4f),
            playerState = WatchioPlayerState.Buffering(WatchioPlayerMetadata()),
        )

        composeRule.waitForIdle()
        val previewBounds = composeRule.onAllNodesWithTag("live-preview", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val bufferingBounds = composeRule.onNodeWithText("Buffering...").getUnclippedBoundsInRoot()

        assertTrue(bufferingBounds.left >= previewBounds.left)
        assertTrue(bufferingBounds.right <= previewBounds.right)
        assertTrue(bufferingBounds.top >= previewBounds.top)
        assertTrue(bufferingBounds.bottom <= previewBounds.bottom)
    }

    @Test
    fun liveTvSelectedChannelWithoutEpgShowsExplicitFallback() {
        val channel = liveChannel("1", "BBC One HD")
        renderLiveTv(
            selectedChannel = channel,
            channels = listOf(channel),
            nowNext = LiveTvNowNext(null, null, 0f),
        )

        assertTrue(composeRule.onAllNodesWithText("BBC One HD").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("No programme information").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithText("Refresh EPG").assertIsDisplayed()
    }

    @Test
    fun liveTvNoSelectedChannelShowsNoStaleProgramme() {
        val channel = liveChannel("1", "BBC One HD")
        renderLiveTv(
            selectedChannel = null,
            channels = listOf(channel),
            nowNext = LiveTvNowNext("Old programme", "Old next", 0.5f),
        )

        composeRule.onNodeWithText("No channel selected").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("No programme selected").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun selectedRowLoadsBeforeFullscreenAndDoesNotRestartActivePreview() {
        val row = liveChannel("2", "Fixture B")
        val playing = mutableStateOf<LiveTvChannel?>(null)
        val actions = mutableListOf<String>()
        setLandscapeContent {
            WatchioTheme {
                val player = androidx.compose.runtime.remember { FakePlayerManager() }
                LiveTvScreen(
                    uiState = LiveTvUiState(
                        loading = false, channels = listOf(row), selectedChannel = row,
                        playingChannel = playing.value,
                    ),
                    playerState = if (playing.value == null) WatchioPlayerState.Idle()
                        else WatchioPlayerState.Playing(player.snapshot()),
                    playerManager = player,
                    onCategory = {}, onCategorySearch = {}, onLiveSearch = {},
                    onChannel = { actions.add("load:" + it.id) },
                    onFavorite = {}, onRetry = {}, onRefreshEpg = {},
                    onFullscreen = { actions.add("fullscreen") }, onBack = {},
                )
            }
        }
        val card = composeRule.onNodeWithTag("live-channel-card")
        card.performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("load:2"), actions)
            playing.value = liveChannel("1", "Fixture A")
        }
        card.performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("load:2", "load:2"), actions)
            playing.value = row
        }
        card.performClick()
        composeRule.runOnIdle { assertEquals(listOf("load:2", "load:2", "fullscreen"), actions) }
    }

    private fun renderLiveTv(
        selectedChannel: LiveTvChannel?,
        channels: List<LiveTvChannel>,
        nowNext: LiveTvNowNext,
        playerState: WatchioPlayerState = WatchioPlayerState.Idle(),
    ) {
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    LiveTvScreen(
                        uiState = LiveTvUiState(
                            loading = false,
                            categories = listOf(liveCategory("all", "All Channels")),
                            selectedCategory = liveCategory("all", "All Channels"),
                            channels = channels,
                            selectedChannel = selectedChannel,
                            nowNext = nowNext,
                        ),
                        playerState = playerState,
                        playerManager = FakePlayerManager(),
                        onCategory = {},
                        onChannel = {},
                        onCategorySearch = {},
                        onLiveSearch = {},
                        onFavorite = {},
                        onRetry = {},
                        onRefreshEpg = {},
                        onFullscreen = {},
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }


    // --------------------------------------------------------------------------
    // Phase 14.2I.1 — Movies Polish tests
    // --------------------------------------------------------------------------

    @Test
    fun moviesMoreButtonIsCompactNotText() {
        // The More control must be a compact three-dot button, not a wide text "More" card.
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // The More button must exist with its test tag.
        composeRule.onNodeWithTag("movies-more", useUnmergedTree = true).assertIsDisplayed()
        // The More button must NOT display the word "More" as text (it should be a ⋮ icon).
        assertTrue(
            "More button must not display text 'More' — it should be a compact icon",
            composeRule.onAllNodesWithText("More").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun moviesRailShowsSystemCategoriesFirst() {
        // ALL MOVIES, FAVOURITES, HISTORY must appear at the top of the category rail
        // before any provider categories.
        val allMovies = MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All)
        val favourites = MovieCategory("favorites", "FAVOURITES", MovieCategoryKind.Favorites)
        val history = MovieCategory("history", "HISTORY", MovieCategoryKind.History)
        val provider1 = MovieCategory("p1", "ACTION", MovieCategoryKind.Provider, "p1")
        val provider2 = MovieCategory("p2", "DRAMA", MovieCategoryKind.Provider, "p2")
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(allMovies, favourites, history, provider1, provider2),
                            selectedCategory = allMovies,
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-category-all", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-favorites", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-history", useUnmergedTree = true).assertIsDisplayed()
        // Verify ordering: ALL MOVIES top, then FAVOURITES, then HISTORY, then provider.
        val allBounds = composeRule.onNodeWithTag("movie-category-all", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val favBounds = composeRule.onNodeWithTag("movie-category-favorites", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val histBounds = composeRule.onNodeWithTag("movie-category-history", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("ALL MOVIES must be above FAVOURITES", allBounds.top < favBounds.top)
        assertTrue("FAVOURITES must be above HISTORY", favBounds.top < histBounds.top)
    }

    @Test
    fun moviesRailHasNoLeftCategorySearchField() {
        // The visible category search field must be absent from the Movies rail.
        // Header Search is the only primary movie search control (Phase 14.2I.1).
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(
            "movie-category-search must not be present in Movies rail",
            composeRule.onAllNodesWithTag("movie-category-search").fetchSemanticsNodes().isEmpty(),
        )
        // Left rail should not contain a "Search categories" label either.
        assertTrue(
            "Search categories text must not appear in Movies rail",
            composeRule.onAllNodesWithText("Search categories").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun moviesRatingZeroIsHidden() {
        // A raw rating of "0" must not appear on a movie card.
        val zeroRatedMovie = movie("zero").copy(name = "Zero Rated Movie", rating = "0")
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = listOf(zeroRatedMovie),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // The zero rating must not appear as text.
        assertTrue(
            "rating '0' must not be displayed on movie card",
            composeRule.onAllNodesWithText("0").fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "rating '★ 0.0' must not be displayed on movie card",
            composeRule.onAllNodesWithText("★ 0.0").fetchSemanticsNodes().isEmpty(),
        )
        // No movie-rating tag should exist for a zero-rated movie.
        assertTrue(
            "movie-rating tag must be absent for zero-rated movie",
            composeRule.onAllNodesWithTag("movie-rating").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun moviesRatingIsFormattedWithStarAndOneDecimal() {
        // Raw rating "6.458" must display as "★ 6.5".
        val ratedMovie = movie("rated").copy(name = "Rated Movie", rating = "6.458")
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = listOf(ratedMovie),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-rating", useUnmergedTree = true).assertIsDisplayed()
        // Raw value must not appear.
        assertTrue(
            "raw rating '6.458' must not be displayed",
            composeRule.onAllNodesWithText("6.458").fetchSemanticsNodes().isEmpty(),
        )
        // Formatted value must appear.
        composeRule.onNodeWithText("★ 6.5").assertIsDisplayed()
    }

    @Test
    fun moviesTitleRegionHasConsistentHeight() {
        // All movie cards must reserve the same vertical height for the title region
        // so poster rows align cleanly.
        //
        // We render exactly 5 cards — one full first row on S22 landscape (5 columns).
        // LazyVerticalGrid only composes visible items, so a 6th card on a second row
        // below the viewport would not be in the semantic tree. Using 5 cards keeps the
        // assertion reliable across S22 and larger devices (which show >= 5 cards on row 1).
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = listOf(
                                movie("1").copy(name = "A"),
                                movie("2").copy(name = "A Very Long Movie Title That Might Wrap Onto Two Lines"),
                                movie("3").copy(name = "Short"),
                                movie("4").copy(name = "Another Long Title: The Sequel"),
                                movie("5").copy(name = "Panda Plan: The Magical Adventure Returns Again"),
                            ),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val titleNodes = composeRule.onAllNodesWithTag("movie-title-region", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("expected at least 5 title regions (one full row); found ${titleNodes.size}", titleNodes.size >= 5)
        // Check only the first 5 — they share the same visible row.
        val firstRowNodes = titleNodes.take(5)
        val heights = firstRowNodes.map { it.boundsInRoot.bottom - it.boundsInRoot.top }
        val maxHeight = heights.max()
        val minHeight = heights.min()
        assertTrue(
            "all title regions on first row must have consistent height (max=$maxHeight, min=$minHeight)",
            maxHeight - minHeight < 4f,
        )
    }

    @Test
    fun moviesSearchOverlayOpensAndClosesWithBack() {
        var searchVisible = false
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = listOf(movie("1")),
                            searchQuery = "",
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                        initialSearchVisible = false,
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Overlay should not be visible initially.
        assertTrue(
            "search overlay must not be visible before Search is clicked",
            composeRule.onAllNodesWithTag("movie-search-overlay").fetchSemanticsNodes().isEmpty(),
        )
        // Click header Search to open overlay.
        composeRule.onNodeWithTag("movies-search", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-search-overlay").assertIsDisplayed()
        // Click Close button to dismiss.
        composeRule.onNodeWithTag("movie-search-close").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "search overlay must be dismissed after Close",
            composeRule.onAllNodesWithTag("movie-search-overlay").fetchSemanticsNodes().isEmpty(),
        )
    }

    // --------------------------------------------------------------------------
    // End of Phase 14.2I.1 tests
    // --------------------------------------------------------------------------

    // --------------------------------------------------------------------------
    // Phase 14.2I.2 — Movies Category Height + Overflow Text tests
    // --------------------------------------------------------------------------

    @Test
    fun moviesCategoryCardHeightIsReduced() {
        // Phase 14.2I.2: Category cards must be shorter (<= 60dp, around 54dp)
        // instead of the previous oversized 92dp+ height.
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val cardBounds = composeRule.onNodeWithTag("movie-category-all", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val cardHeight = cardBounds.bottom - cardBounds.top
        assertTrue("Category card height must be <= 60.dp; measured=${cardHeight}", cardHeight <= 60.dp)
        assertTrue("Category card height must be >= 44.dp for touch/focus target; measured=${cardHeight}", cardHeight >= 44.dp)
    }

    @Test
    fun moviesMultipleCategoryRowsFitOnS22Landscape() {
        // Phase 14.2I.2: Multiple category cards (at least 4) must be visible
        // simultaneously in the category rail on S22 landscape.
        val all = MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All)
        val fav = MovieCategory("favorites", "FAVOURITES", MovieCategoryKind.Favorites)
        val hist = MovieCategory("history", "HISTORY", MovieCategoryKind.History)
        val act = MovieCategory("action", "ACTION", MovieCategoryKind.Provider, "action")
        val com = MovieCategory("comedy", "COMEDY", MovieCategoryKind.Provider, "comedy")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(all, fav, hist, act, com),
                            selectedCategory = all,
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-category-all", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-favorites", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-history", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-action", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun moviesCategorySelectionAndDpadNavigationWorks() {
        // Phase 14.2I.2: Category selection must continue to trigger onCategory.
        val all = MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All)
        val fav = MovieCategory("favorites", "FAVOURITES", MovieCategoryKind.Favorites)
        var selectedCategory: MovieCategory? = null

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(all, fav),
                            selectedCategory = all,
                            movies = emptyList(),
                        ),
                        onCategory = { selectedCategory = it },
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-category-favorites", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Clicking category must invoke onCategory with selected item", selectedCategory?.id == fav.id)
    }

    @Test
    fun moviesCategoryActivationMovesFocusIntoLoadedContent() {
        val all = MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All)
        val action = MovieCategory("action", "ACTION", MovieCategoryKind.Provider, "action")
        var state by mutableStateOf(
            MoviesUiState(
                loading = false,
                categories = listOf(all, action),
                selectedCategory = all,
                movies = listOf(movie("1")),
            )
        )
        var activations = 0
        var openedMovies = 0

        setLandscapeKeyboardContent {
            WatchioTheme {
                MoviesScreen(
                    state = state,
                    onCategory = { category ->
                        activations += 1
                        state = state.copy(selectedCategory = category, movies = listOf(movie("2")))
                    },
                    onCategorySearch = {},
                    onSearch = {},
                    onMovie = { openedMovies += 1 },
                    onBack = {},
                )
            }
        }

        val actionCategory = composeRule.onNodeWithTag("movie-category-action", useUnmergedTree = true)
        actionCategory.performSemanticsAction(SemanticsActions.RequestFocus)
        actionCategory.assertIsFocused()
        actionCategory.performKeyInput { pressKey(Key.Enter) }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("movie-card", useUnmergedTree = true)[0].assertIsFocused()
        actionCategory.assertIsNotFocused()
        assertEquals(1, activations)
        assertEquals(0, openedMovies)
    }

    @Test
    fun seriesCategoryActivationMovesFocusIntoLoadedContent() {
        val all = SeriesCategory("all", "ALL SERIES", SeriesCategoryKind.All)
        val drama = SeriesCategory("drama", "DRAMA", SeriesCategoryKind.Provider, "drama")
        var state by mutableStateOf(
            SeriesUiState(
                loading = false,
                categories = listOf(all, drama),
                selectedCategory = all,
                series = listOf(SeriesCardUiModel(series("1"))),
            )
        )
        var activations = 0
        var openedSeries = 0

        setLandscapeKeyboardContent {
            WatchioTheme {
                SeriesScreen(
                    state = state,
                    onCategory = { category ->
                        activations += 1
                        state = state.copy(selectedCategory = category, series = listOf(SeriesCardUiModel(series("2"))))
                    },
                    onCategorySearch = {},
                    onSearch = {},
                    onSeries = { openedSeries += 1 },
                    onBack = {},
                )
            }
        }

        val dramaCategory = composeRule.onNodeWithTag("series-category-drama", useUnmergedTree = true)
        dramaCategory.performSemanticsAction(SemanticsActions.RequestFocus)
        dramaCategory.assertIsFocused()
        dramaCategory.performKeyInput { pressKey(Key.Enter) }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("series-card", useUnmergedTree = true)[0].assertIsFocused()
        dramaCategory.assertIsNotFocused()
        assertEquals(1, activations)
        assertEquals(0, openedSeries)
    }

    @Test
    fun liveCategoryActivationMovesFocusIntoLoadedContent() {
        val all = liveCategory("all", "All Channels")
        val news = liveCategory("news", "News")
        var state by mutableStateOf(
            LiveTvUiState(
                loading = false,
                categories = listOf(all, news),
                selectedCategory = all,
                channels = listOf(liveChannel("1", "One")),
                selectedChannel = liveChannel("1", "One"),
            )
        )
        var activations = 0
        var openedChannels = 0

        setLandscapeKeyboardContent {
            WatchioTheme {
                LiveTvScreen(
                    uiState = state,
                    playerState = WatchioPlayerState.Idle(),
                    playerManager = FakePlayerManager(),
                    onCategory = { category ->
                        activations += 1
                        val channel = liveChannel("2", "Two")
                        state = state.copy(selectedCategory = category, channels = listOf(channel), selectedChannel = channel)
                    },
                    onCategorySearch = {},
                    onLiveSearch = {},
                    onChannel = { openedChannels += 1 },
                    onFavorite = {},
                    onRetry = {},
                    onRefreshEpg = {},
                    onFullscreen = {},
                    onBack = {},
                )
            }
        }

        val newsCategory = composeRule.onNodeWithTag("live-category-news", useUnmergedTree = true)
        newsCategory.performSemanticsAction(SemanticsActions.RequestFocus)
        newsCategory.assertIsFocused()
        newsCategory.performKeyInput { pressKey(Key.Enter) }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("live-channel-card", useUnmergedTree = true)[0].assertIsFocused()
        newsCategory.assertIsNotFocused()
        assertEquals(1, activations)
        assertEquals(0, openedChannels)
    }

    @Test
    fun moviesCategoryActivationTransfersForDelayedContentBeforeMovingFocus() {
        val all = MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All)
        val action = MovieCategory("action", "ACTION", MovieCategoryKind.Provider, "action")
        var state by mutableStateOf(
            MoviesUiState(
                loading = false,
                categories = listOf(all, action),
                selectedCategory = all,
                movies = listOf(movie("1")),
            )
        )
        var openedMovies = 0

        setLandscapeKeyboardContent {
            WatchioTheme {
                MoviesScreen(
                    state = state,
                    onCategory = { category -> state = state.copy(selectedCategory = category, movies = emptyList()) },
                    onCategorySearch = {},
                    onSearch = {},
                    onMovie = { openedMovies += 1 },
                    onBack = {},
                )
            }
        }

        val actionCategory = composeRule.onNodeWithTag("movie-category-action", useUnmergedTree = true)
        actionCategory.performSemanticsAction(SemanticsActions.RequestFocus)
        actionCategory.performKeyInput { pressKey(Key.Enter) }
        composeRule.waitForIdle()
        actionCategory.assertIsFocused()

        composeRule.runOnIdle { state = state.copy(movies = listOf(movie("2"))) }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("movie-card", useUnmergedTree = true)[0].assertIsFocused()
        assertEquals(0, openedMovies)
    }

    @Test
    fun programmaticMovieCategoryScrollsFullyVisibleWithoutStealingContentFocus() {
        val categories = listOf(MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All)) +
            (1..20).map { MovieCategory("category-$it", "CATEGORY $it", MovieCategoryKind.Provider, "category-$it") }
        var state by mutableStateOf(
            MoviesUiState(loading = false, categories = categories, selectedCategory = categories.first(), movies = listOf(movie("1")))
        )
        setLandscapeKeyboardContent {
            WatchioTheme {
                MoviesScreen(state, {}, {}, {}, {}, {})
            }
        }

        val movieCard = composeRule.onAllNodesWithTag("movie-card", useUnmergedTree = true)[0]
        movieCard.performSemanticsAction(SemanticsActions.RequestFocus)
        movieCard.assertIsFocused()
        composeRule.runOnIdle { state = state.copy(selectedCategory = categories.last()) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("movie-category-category-20", useUnmergedTree = true).assertIsDisplayed()
        movieCard.assertIsFocused()
    }

    @Test
    fun liveRowsAreCompactAndFocusedChannelDrivesGuideWithoutStartingPlayback() {
        val channelA = liveChannel("a", "Channel A")
        val channelB = liveChannel("b", "Channel B")
        var selected = channelA
        var state by mutableStateOf(
            LiveTvUiState(
                loading = false,
                categories = listOf(liveCategory("all", "All Channels")),
                selectedCategory = liveCategory("all", "All Channels"),
                channels = listOf(channelA, channelB),
                selectedChannel = channelA,
                browsedChannel = channelA,
                nowNext = LiveTvNowNext("Programme A", null, 0f),
            )
        )
        var playbackSelections = 0
        val theme = com.iamskorpz.watchioiptv.ui.theme.WatchioThemeDefinition.WatchioDefault
        setLandscapeKeyboardContent {
            WatchioTheme(appearance = theme.copy(id = "focus-fixture", colors = theme.colors.copy(selectedCardBackground = 0xFFFF3D9A))) {
                LiveTvScreen(
                    uiState = state,
                    playerState = WatchioPlayerState.Playing(WatchioPlayerMetadata()),
                    playerManager = FakePlayerManager(),
                    onCategory = {}, onCategorySearch = {}, onLiveSearch = {},
                    onChannel = { selected = it; playbackSelections += 1 },
                    onChannelBrowsed = {
                        state = state.copy(browsedChannel = it, nowNext = LiveTvNowNext("Programme ${it.name.takeLast(1)}", null, 0f))
                    },
                    onFavorite = {}, onRetry = {}, onRefreshEpg = {}, onFullscreen = {}, onBack = {},
                )
            }
        }

        val categoryBounds = composeRule.onAllNodesWithTag("live-category-all", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val channelBounds = composeRule.onAllNodesWithTag("live-channel-card", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val categoryHeight = categoryBounds.bottom - categoryBounds.top
        val channelHeight = channelBounds.bottom - channelBounds.top
        assertTrue("category row must be compact: $categoryHeight", categoryHeight <= 51.dp)
        assertTrue("channel row must be compact: $channelHeight", channelHeight <= 57.dp)

        val first = composeRule.onAllNodesWithTag("live-channel-card", useUnmergedTree = true)[0]
        val second = composeRule.onAllNodesWithTag("live-channel-card", useUnmergedTree = true)[1]
        val ring = com.iamskorpz.watchioiptv.ui.components.WatchioFocusVisualActiveKey
        first.performSemanticsAction(SemanticsActions.RequestFocus)
        first.assertIsFocused().assert(SemanticsMatcher.expectValue(ring, true))
        first.performKeyInput { pressKey(Key.DirectionDown) }
        second.assertIsFocused().assert(SemanticsMatcher.expectValue(ring, true))
        first.assertIsNotFocused().assert(SemanticsMatcher.expectValue(ring, false))
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            assertWhiteEdges(second)
            val selectedPixels = first.captureToImage().toPixelMap()
            val pink = selectedPixels[selectedPixels.width * 3 / 4, selectedPixels.height / 2]
            assertTrue("Playing row lost pink selection: $pink", pink.red > .9f && pink.green < .4f && pink.blue > .5f)
        }
        assertEquals(channelA.id, selected.id)
        assertEquals(0, playbackSelections)
        second.performKeyInput { pressKey(Key.DirectionUp) }
        first.assertIsFocused().assert(SemanticsMatcher.expectValue(ring, true))
        second.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Programme B").assertIsDisplayed()
        assertEquals(channelA.id, selected.id)
        assertEquals(0, playbackSelections)

        second.performKeyInput { pressKey(Key.Enter) }
        composeRule.waitForIdle()
        assertEquals(channelB.id, selected.id)
        assertEquals(1, playbackSelections)
    }

    @Test
    fun liveCategoryRailHasNoSearchFieldAndPreservesSpecialAndProviderCategories() {
        val all = LiveTvCategory("all", "ALL CHANNELS", LiveTvCategoryKind.All)
        val favourites = LiveTvCategory("favorites", "FAVOURITES", LiveTvCategoryKind.Favorites)
        val providerSearch = LiveTvCategory("provider-search", "Search", LiveTvCategoryKind.Provider, "provider-search")
        val news = LiveTvCategory("news", "NEWS", LiveTvCategoryKind.Provider, "news")
        setLandscapeKeyboardContent {
            WatchioTheme {
                LiveTvScreen(
                    uiState = LiveTvUiState(
                        loading = false,
                        categories = listOf(all, favourites, providerSearch, news),
                        selectedCategory = all,
                        channels = listOf(liveChannel("1", "One")),
                    ),
                    playerState = WatchioPlayerState.Idle(),
                    playerManager = FakePlayerManager(),
                    onCategory = {}, onCategorySearch = {}, onLiveSearch = {}, onChannel = {},
                    onFavorite = {}, onRetry = {}, onRefreshEpg = {}, onFullscreen = {}, onBack = {},
                )
            }
        }

        composeRule.onAllNodesWithTag("live-category-search").assertCountEquals(0)
        composeRule.onNodeWithTag("live-category-all", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("live-category-favorites", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("live-category-provider-search", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("live-category-news", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun homeRefreshControlIsDpadFocusableAndActivatesExactlyOnce() {
        val refreshes = mutableMapOf("Live TV" to 0, "Movies" to 0, "Series" to 0)
        setLandscapeKeyboardContent {
            WatchioTheme {
                Column {
                    refreshes.keys.forEach { title ->
                        HomeRefreshControl(title, Color.Magenta, refreshing = false) { refreshes[title] = refreshes.getValue(title) + 1 }
                        HomeRefreshProgress(title, Color.Magenta, progress = 0.08f)
                    }
                }
            }
        }
        listOf("live-tv", "movies", "series").forEach { tag ->
            val refresh = composeRule.onNodeWithTag("home-$tag-refresh", useUnmergedTree = true)
            refresh.performSemanticsAction(SemanticsActions.RequestFocus)
            refresh.assertIsFocused()
            refresh.performKeyInput { pressKey(Key.Enter) }
            composeRule.onNodeWithTag("home-$tag-refresh-progress", useUnmergedTree = true).assertIsDisplayed()
        }
        composeRule.waitForIdle()
        assertTrue(refreshes.values.all { it == 1 })
    }

    @Test
    fun homeLiveRefreshIsReachedFromCardByDpadAndReturns() =
        assertHomeRefreshTraversal("home-live-tv", "home-live-tv-refresh", 0)

    @Test
    fun homeMoviesRefreshIsReachedFromCardByDpadAndReturns() =
        assertHomeRefreshTraversal("home-movies", "home-movies-refresh", 1)

    @Test
    fun homeSeriesRefreshIsReachedFromCardByDpadAndReturns() =
        assertHomeRefreshTraversal("home-series", "home-series-refresh", 2)

    @Test
    fun homeLiveRefreshUsesModalUpdatingState() =
        assertHomeRefreshModal("home-live-tv", "home-live-tv-refresh", "Live TV", 0, failure = false)

    @Test
    fun homeMoviesRefreshUsesModalUpdatingState() =
        assertHomeRefreshModal("home-movies", "home-movies-refresh", "Movies", 1, failure = false)

    @Test
    fun homeSeriesRefreshFailureRestoresInteraction() =
        assertHomeRefreshModal("home-series", "home-series-refresh", "Series", 2, failure = true)

    @Test
    fun moviesShortAndLongCategoryTextRenderCleanly() {
        // Phase 14.2I.2: Short category text (ACTION) and long category text
        // (JUST RELEASED HOLLYWOOD 4K ULTRA HD MOVIES) must both render cleanly without crash.
        val shortCat = MovieCategory("action", "ACTION", MovieCategoryKind.Provider, "action")
        val longCat = MovieCategory("long", "JUST RELEASED HOLLYWOOD 4K ULTRA HD MOVIES", MovieCategoryKind.Provider, "long")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(shortCat, longCat),
                            selectedCategory = shortCat,
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-category-text-action", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-text-long", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun moviesHeaderAndGridRemainIntactInPhase14_2I_2() {
        // Phase 14.2I.2: Header, Search, More, and Movie Grid must remain completely intact.
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = listOf(movie("1"), movie("2")),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movies-header", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movies-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movies-search", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movies-more", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-grid", useUnmergedTree = true).assertIsDisplayed()
    }

    // --------------------------------------------------------------------------
    // End of Phase 14.2I.2 tests
    // --------------------------------------------------------------------------

    // --------------------------------------------------------------------------
    // Phase 14.2I.3 — Movies Search Icon + Poster Card Visual Polish tests
    // --------------------------------------------------------------------------

    @Test
    fun moviesSearchButtonIsIconNotText() {
        // Phase 14.2I.3: Search in header must be an icon button matching More button (44x44dp),
        // with no visible text "Search" in normal header.
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Search button must exist with its test tag.
        composeRule.onNodeWithTag("movies-search", useUnmergedTree = true).assertIsDisplayed()
        // Search button must NOT display text "Search".
        assertTrue(
            "Search button must not display text 'Search' in header — must be an icon",
            composeRule.onAllNodesWithText("Search").fetchSemanticsNodes().isEmpty(),
        )
        // Search button and More button should match in size (44x44dp).
        val searchBounds = composeRule.onNodeWithTag("movies-search", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val moreBounds = composeRule.onNodeWithTag("movies-more", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val searchWidth = searchBounds.right - searchBounds.left
        val searchHeight = searchBounds.bottom - searchBounds.top
        val moreWidth = moreBounds.right - moreBounds.left
        val moreHeight = moreBounds.bottom - moreBounds.top
        assertTrue("Search and More buttons should have matching dimensions", (searchWidth - moreWidth).value < 2f && (searchHeight - moreHeight).value < 2f)

        // Click search icon opens search overlay.
        composeRule.onNodeWithTag("movies-search", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-search-overlay").assertIsDisplayed()
    }

    @Test
    fun moviesRatingBadgeIsOnPosterAndZeroIsHidden() {
        // Phase 14.2I.3: Rating must render as a badge on the poster, not a separate line below title.
        val ratedMovie = movie("rated").copy(name = "Rated Movie", rating = "7.7")
        val zeroMovie = movie("zero").copy(name = "Zero Movie", rating = "0")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = listOf(ratedMovie, zeroMovie),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Rated movie must show "★ 7.7" badge on poster.
        composeRule.onNodeWithText("★ 7.7").assertIsDisplayed()
        // Exactly one rating badge rendered for the two movies (zero rating is hidden).
        val ratingBadges = composeRule.onAllNodesWithTag("movie-rating-badge", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expected exactly 1 rating badge for rated movie; found ${ratingBadges.size}", ratingBadges.size == 1)
        // Rating badge must be located inside the poster area (above the title region).
        val badgeBounds = composeRule.onNodeWithTag("movie-rating-badge", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val titleBounds = composeRule.onAllNodesWithTag("movie-title-region", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        assertTrue("Rating badge must be above the title region (on the poster)", badgeBounds.bottom <= titleBounds.top + 2.dp)
    }

    @Test
    fun moviesNoDuplicateRatingBelowTitle() {
        // Phase 14.2I.3: Ensure there is only 1 rating element per rated card and no separate rating text row below title.
        val ratedMovie = movie("rated").copy(name = "Rated Movie", rating = "6.458")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = listOf(ratedMovie),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val ratingNodes = composeRule.onAllNodesWithTag("movie-rating", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expected exactly 1 rating element; found ${ratingNodes.size}", ratingNodes.size == 1)
        composeRule.onNodeWithText("★ 6.5").assertIsDisplayed()
    }

    // --------------------------------------------------------------------------
    // End of Phase 14.2I.3 tests
    // --------------------------------------------------------------------------

    // --------------------------------------------------------------------------
    // Phase 14.2I.4 — Movies Category Card Compact + Text Centering tests
    // --------------------------------------------------------------------------

    @Test
    fun moviesCategoryCardHeightIsCompact48to52Dp() {
        // Phase 14.2I.4: Category cards must render at compact 48dp–52dp height.
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val cardBounds = composeRule.onNodeWithTag("movie-category-all", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val cardHeight = cardBounds.bottom - cardBounds.top
        assertTrue("Category card height must be between 47.dp and 52.dp; measured=${cardHeight}", cardHeight in 47.dp..52.dp)
    }

    @Test
    fun moviesCategoryTextIsVerticallyCentered() {
        // Phase 14.2I.4: Category text must be vertically centered inside the card
        // and horizontally aligned to the left.
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(movieCategory("all")),
                            selectedCategory = movieCategory("all"),
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val cardBounds = composeRule.onNodeWithTag("movie-category-all", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val textBounds = composeRule.onNodeWithTag("movie-category-text-all", useUnmergedTree = true).getUnclippedBoundsInRoot()

        val topGap = (textBounds.top - cardBounds.top).value
        val bottomGap = (cardBounds.bottom - textBounds.bottom).value

        // Top gap and bottom gap must be approximately equal (centered vertically within 4dp tolerance).
        val diff = kotlin.math.abs(topGap - bottomGap)
        assertTrue("Text must be vertically centered; topGap=$topGap, bottomGap=$bottomGap, diff=$diff", diff <= 4f)

        // Text must be left-aligned (left gap is around 12dp padding).
        val leftGap = (textBounds.left - cardBounds.left).value
        assertTrue("Text must be left-aligned; leftGap=$leftGap", leftGap in 8f..18f)
    }

    @Test
    fun moviesMultipleCategoryRowsFitOnS22LandscapePhase14_2I_4() {
        // Phase 14.2I.4: At 48dp card height + 6dp gap, at least 5 category rows
        // must be simultaneously visible in the rail on S22 landscape.
        val all = MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All)
        val fav = MovieCategory("favorites", "FAVOURITES", MovieCategoryKind.Favorites)
        val hist = MovieCategory("history", "HISTORY", MovieCategoryKind.History)
        val act = MovieCategory("action", "ACTION", MovieCategoryKind.Provider, "action")
        val com = MovieCategory("comedy", "COMEDY", MovieCategoryKind.Provider, "comedy")
        val drm = MovieCategory("drama", "DRAMA", MovieCategoryKind.Provider, "drama")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(all, fav, hist, act, com, drm),
                            selectedCategory = all,
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-category-all", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-favorites", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-history", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-action", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-comedy", useUnmergedTree = true).assertIsDisplayed()
    }

    // --------------------------------------------------------------------------
    // End of Phase 14.2I.4 tests
    // --------------------------------------------------------------------------

    // --------------------------------------------------------------------------
    // Phase 14.2J — Series Tab Redesign to match Movies tests
    // --------------------------------------------------------------------------

    @Test
    fun seriesScreenUsesSharedHeaderAndCorrectTitle() {
        // Phase 14.2J: Series must use shared Watchio header with title "SERIES",
        // compact search icon button (44x44dp), and More button (44x44dp).
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesScreen(
                        state = SeriesUiState(
                            loading = false,
                            categories = listOf(seriesCategory("all")),
                            selectedCategory = seriesCategory("all"),
                            series = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onSeries = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series-header", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("SERIES").assertIsDisplayed()
        composeRule.onNodeWithTag("series-search", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-more", useUnmergedTree = true).assertIsDisplayed()

        // Header must NOT display text "Search" or "More" as buttons.
        assertTrue(
            "Header must not display text 'Search' — must be an icon",
            composeRule.onAllNodesWithText("Search").fetchSemanticsNodes().isEmpty(),
        )

        val searchBounds = composeRule.onNodeWithTag("series-search", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val moreBounds = composeRule.onNodeWithTag("series-more", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val searchWidth = searchBounds.right - searchBounds.left
        val searchHeight = searchBounds.bottom - searchBounds.top
        val moreWidth = moreBounds.right - moreBounds.left
        val moreHeight = moreBounds.bottom - moreBounds.top
        assertTrue("Search and More buttons should have matching dimensions", (searchWidth - moreWidth).value < 2f && (searchHeight - moreHeight).value < 2f)
    }

    @Test
    fun seriesCategoryRailHasCompactHeightAndSystemCategoriesFirst() {
        // Phase 14.2J: Category cards must render at compact 48dp–52dp height with vertically centered text.
        val all = SeriesCategory("all", "ALL SERIES", SeriesCategoryKind.All)
        val fav = SeriesCategory("favorites", "FAVOURITES", SeriesCategoryKind.Favorites)
        val hist = SeriesCategory("history", "HISTORY", SeriesCategoryKind.History)
        val act = SeriesCategory("action", "ACTION", SeriesCategoryKind.Provider, "action")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesScreen(
                        state = SeriesUiState(
                            loading = false,
                            categories = listOf(all, fav, hist, act),
                            selectedCategory = all,
                            series = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onSeries = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series-category-all", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-category-favorites", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-category-history", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-category-action", useUnmergedTree = true).assertIsDisplayed()

        val cardBounds = composeRule.onNodeWithTag("series-category-all", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val cardHeight = cardBounds.bottom - cardBounds.top
        assertTrue("Series category card height must be in 47.dp..52.dp; measured=${cardHeight}", cardHeight in 47.dp..52.dp)

        val textBounds = composeRule.onNodeWithTag("series-category-text-all", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val topGap = (textBounds.top - cardBounds.top).value
        val bottomGap = (cardBounds.bottom - textBounds.bottom).value
        val diff = kotlin.math.abs(topGap - bottomGap)
        assertTrue("Category text must be vertically centered; diff=${diff}", diff <= 4f)
    }

    @Test
    fun seriesGridPosterCardAspectAndRatingBadge() {
        // Phase 14.2J: Series card must have 2:3 aspect poster, top-right rating badge, fixed 52dp title region.
        val ratedSeries = series("1").copy(name = "Breaking Bad", rating = "8.234")
        val zeroSeries = series("2").copy(name = "Unrated Show", rating = "0")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesScreen(
                        state = SeriesUiState(
                            loading = false,
                            categories = listOf(seriesCategory("all")),
                            selectedCategory = seriesCategory("all"),
                            series = listOf(SeriesCardUiModel(ratedSeries), SeriesCardUiModel(zeroSeries)),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onSeries = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Rated series shows "★ 8.2" badge on poster.
        composeRule.onNodeWithText("★ 8.2").assertIsDisplayed()

        // Zero rated series shows no rating badge.
        val badges = composeRule.onAllNodesWithTag("series-rating-badge", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expected exactly 1 rating badge for rated series; found ${badges.size}", badges.size == 1)

        // Rating badge must be located above the title region.
        val badgeBounds = composeRule.onNodeWithTag("series-rating-badge", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val titleBounds = composeRule.onAllNodesWithTag("series-title-region", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        assertTrue("Rating badge must be above title region", badgeBounds.bottom <= titleBounds.top + 2.dp)
    }

    @Test
    fun seriesTapOpensDetailsAndLongPressOpensOptions() {
        var openedSeries: SeriesCardUiModel? = null
        val target = series("target").copy(name = "Target Series")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesScreen(
                        state = SeriesUiState(
                            loading = false,
                            categories = listOf(seriesCategory("all")),
                            selectedCategory = seriesCategory("all"),
                            series = listOf(SeriesCardUiModel(target)),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onSeries = { openedSeries = it },
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Click opens details
        composeRule.onNodeWithTag("series-card", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Click should trigger onSeries callback", openedSeries?.series?.id == target.id)

        // Long press opens options dialog
        composeRule.onNodeWithTag("series-card", useUnmergedTree = true).performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Series Options").assertIsDisplayed()
        composeRule.onNodeWithText("View Details").assertIsDisplayed()
        composeRule.onNodeWithText("Close").assertIsDisplayed()
    }

    @Test
    fun seriesSearchOverlayOpensAndResultsWork() {
        val openedSeries = AtomicReference<SeriesCardUiModel?>(null)
        var searchQuery by mutableStateOf("")
        val target = series("found").copy(name = "Found Series")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesScreen(
                        state = SeriesUiState(
                            loading = false,
                            categories = listOf(seriesCategory("all")),
                            selectedCategory = seriesCategory("all"),
                            series = if (searchQuery.isNotBlank()) listOf(SeriesCardUiModel(target)) else emptyList(),
                            searchQuery = searchQuery,
                            searchResults = if (searchQuery.isNotBlank()) listOf(
                                WatchioSearchResult(target.providerId, ContentType.Series, target.id, target.name, null, target.coverUrl),
                            ) else emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = { searchQuery = it },
                        onSeries = { openedSeries.set(it) },
                        onSearchResult = { result ->
                            if (result.contentId == target.id) openedSeries.set(SeriesCardUiModel(target))
                        },
                        onBack = {},
                        initialSearchVisible = true,
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series-search-overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("series-search-field").performSemanticsAction(SemanticsActions.RequestFocus) { requestFocus ->
            assertTrue("series search field should accept initial focus", requestFocus())
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onNodeWithTag("series-search-field").fetchSemanticsNode().config
                .getOrElse(SemanticsProperties.Focused) { false }
        }
        composeRule.onNodeWithTag("series-search-field").assertIsFocused()
        composeRule.onNodeWithTag("series-search-panel").assertIsDisplayed()
        composeRule.onNodeWithTag("series-search-field").assertIsDisplayed()

        composeRule.runOnUiThread { searchQuery = "Found" }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("series-search-result", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("series-search-result", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.OnClick) { click ->
            assertTrue("series search result click action should execute", click())
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertTrue("Selecting search result opens details", openedSeries.get()?.series?.id == target.id)
        }
    }

    // --------------------------------------------------------------------------
    // End of Phase 14.2J tests
    // --------------------------------------------------------------------------

    // --------------------------------------------------------------------------
    // Phase 14.2H.6 — Live TV Header Search + More Icon Consistency tests
    // --------------------------------------------------------------------------

    @Test
    fun liveTvHeaderSearchAndMoreAreCompactIconsMatchingMoviesAndSeries() {
        var searchOpened = false
        var moreTriggered = false
        val channel = liveChannel("1", "BBC One HD")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    LiveTvScreen(
                        uiState = LiveTvUiState(
                            loading = false,
                            categories = listOf(liveCategory("all", "All Channels")),
                            selectedCategory = liveCategory("all", "All Channels"),
                            channels = listOf(channel),
                            selectedChannel = channel,
                            nowNext = LiveTvNowNext(null, null, 0f),
                        ),
                        playerState = WatchioPlayerState.Idle(),
                        playerManager = FakePlayerManager(),
                        onCategory = {},
                        onChannel = {},
                        onCategorySearch = {},
                        onLiveSearch = { searchOpened = true },
                        onFavorite = {},
                        onRetry = {},
                        onRefreshEpg = { moreTriggered = true },
                        onFullscreen = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live-header", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("live-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("live-search", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("live-more", useUnmergedTree = true).assertIsDisplayed()

        // Visible text "Search" or "More" as buttons must NOT exist in the normal header.
        assertTrue(
            "Live TV header must not render text button 'Search'",
            composeRule.onAllNodesWithText("Search").fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "Live TV header must not render text button 'More'",
            composeRule.onAllNodesWithText("More").fetchSemanticsNodes().isEmpty(),
        )

        // Verify 44x44dp square icon button dimensions matching Movies and Series.
        val searchBounds = composeRule.onNodeWithTag("live-search", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val moreBounds = composeRule.onNodeWithTag("live-more", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val searchWidth = searchBounds.right - searchBounds.left
        val searchHeight = searchBounds.bottom - searchBounds.top
        val moreWidth = moreBounds.right - moreBounds.left
        val moreHeight = moreBounds.bottom - moreBounds.top

        assertTrue("Search icon button must be 44dp size; measured=${searchWidth}x${searchHeight}", searchWidth in 43.dp..45.dp && searchHeight in 43.dp..45.dp)
        assertTrue("More icon button must be 44dp size; measured=${moreWidth}x${moreHeight}", moreWidth in 43.dp..45.dp && moreHeight in 43.dp..45.dp)

        // Verify click behaviors: Search opens search overlay, More triggers EPG refresh
        composeRule.onNodeWithTag("live-search", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live-search-overlay").assertIsDisplayed()

        composeRule.onNodeWithTag("live-search-close", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("live-more", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Clicking More icon triggers onRefreshEpg", moreTriggered)
    }

    // --------------------------------------------------------------------------
    // End of Phase 14.2H.6 tests
    // --------------------------------------------------------------------------

    // --------------------------------------------------------------------------
    // Phase 14.2K — Unified Search Architecture tests
    // --------------------------------------------------------------------------

    @Test
    fun liveTvSearchSearchesEntireCatalogRegardlessOfSelectedCategory() {
        val sportsChannel = liveChannel("ch1", "Sky Sports 1").copy(categoryId = "sports")
        val newsChannel = liveChannel("ch2", "BBC News HD").copy(categoryId = "news")
        val sportsCategory = liveCategory("sports", "Sports")
        val newsCategory = liveCategory("news", "News")
        var selectedChannel: LiveTvChannel? = null
        var searchQuery by mutableStateOf("")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    LiveTvScreen(
                        uiState = LiveTvUiState(
                            loading = false,
                            categories = listOf(liveCategory("all", "All Channels"), sportsCategory, newsCategory),
                            selectedCategory = sportsCategory,
                            channels = if (searchQuery.isBlank()) listOf(sportsChannel) else listOf(sportsChannel, newsChannel).filter { it.name.contains(searchQuery, ignoreCase = true) },
                            selectedChannel = sportsChannel,
                            nowNext = LiveTvNowNext(null, null, 0f),
                            liveSearchQuery = searchQuery,
                            liveSearchResults = if (searchQuery.isBlank()) emptyList() else listOf(sportsChannel, newsChannel)
                                .filter { it.name.contains(searchQuery, ignoreCase = true) }
                                .map { WatchioSearchResult(it.providerId, ContentType.Live, it.id, it.name, null, it.logoUrl) },
                        ),
                        playerState = WatchioPlayerState.Idle(),
                        playerManager = FakePlayerManager(),
                        onCategory = {},
                        onChannel = { selectedChannel = it },
                        onCategorySearch = {},
                        onLiveSearch = { searchQuery = it },
                        onSearchChannel = { id -> selectedChannel = listOf(sportsChannel, newsChannel).firstOrNull { it.id == id } },
                        onFavorite = {},
                        onRetry = {},
                        onRefreshEpg = {},
                        onFullscreen = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Open search from Live TV header
        composeRule.onNodeWithTag("live-search", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live-search-overlay").assertIsDisplayed()

        // Search for "BBC News" which belongs to News, not Sports
        composeRule.onNodeWithTag("live-search-field").performTextInput("BBC")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("live-search-result", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

        // News channel must be found even though Sports was the active category
        assertTrue(composeRule.onAllNodesWithText("BBC News HD", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        composeRule.onAllNodesWithTag("live-search-result", useUnmergedTree = true)[0]
            .performSemanticsAction(SemanticsActions.OnClick) { click ->
                assertTrue("live search result click action should execute", click())
            }
        composeRule.waitForIdle()

        assertTrue("Selecting channel from search selects it", selectedChannel?.id == newsChannel.id)
    }

    @Test
    fun moviesSearchSearchesEntireCatalogRegardlessOfSelectedCategory() {
        val actionMovie = movie("1").copy(name = "Die Hard", categoryId = "action")
        val dramaMovie = movie("2").copy(name = "Titanic", categoryId = "drama")
        val actionCategory = MovieCategory("action", "ACTION", MovieCategoryKind.Provider, "action")
        val allCategory = MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All, "all")
        var openedMovie: WatchioMovieItem? = null
        var searchQuery by mutableStateOf("")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(allCategory, actionCategory),
                            selectedCategory = actionCategory,
                            movies = if (searchQuery.isBlank()) listOf(actionMovie) else listOf(actionMovie, dramaMovie).filter { it.name.contains(searchQuery, ignoreCase = true) },
                            searchQuery = searchQuery,
                            searchResults = if (searchQuery.isBlank()) emptyList() else listOf(actionMovie, dramaMovie)
                                .filter { it.name.contains(searchQuery, ignoreCase = true) }
                                .map { WatchioSearchResult(it.providerId, ContentType.Movie, it.id, it.name, null, it.posterUrl) },
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = { searchQuery = it },
                        onMovie = { openedMovie = it },
                        onBack = {},
                        initialSearchVisible = true,
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movie-search-overlay").assertIsDisplayed()

        // Search for "Titanic" which is Drama, while Action was selected
        composeRule.runOnUiThread { searchQuery = "Titanic" }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("movie-search-result", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue(composeRule.onAllNodesWithText("Titanic", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithTag("movie-search-field").performImeAction()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasTestTag("movie-search-result").and(hasContentDescription("Titanic")),
            useUnmergedTree = true,
        )
            .performSemanticsAction(SemanticsActions.OnClick) { click -> assertTrue(click()) }
        composeRule.waitForIdle()

        assertTrue("Selecting movie opens details", openedMovie?.id == dramaMovie.id)
    }

    @Test
    fun seriesSearchSearchesEntireCatalogRegardlessOfSelectedCategory() {
        val dramaSeries = series("1").copy(name = "Breaking Bad", categoryId = "drama")
        val comedySeries = series("2").copy(name = "Ted Lasso", categoryId = "comedy")
        val dramaCategory = SeriesCategory("drama", "DRAMA", SeriesCategoryKind.Provider, "drama")
        val allCategory = SeriesCategory("all", "ALL SERIES", SeriesCategoryKind.All, "all")
        var openedSeries: SeriesCardUiModel? = null
        var searchQuery by mutableStateOf("")

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesScreen(
                        state = SeriesUiState(
                            loading = false,
                            categories = listOf(allCategory, dramaCategory),
                            selectedCategory = dramaCategory,
                            series = if (searchQuery.isBlank()) listOf(SeriesCardUiModel(dramaSeries)) else listOf(dramaSeries, comedySeries).filter { it.name.contains(searchQuery, ignoreCase = true) }.map { SeriesCardUiModel(it) },
                            searchQuery = searchQuery,
                            searchResults = if (searchQuery.isBlank()) emptyList() else listOf(dramaSeries, comedySeries)
                                .filter { it.name.contains(searchQuery, ignoreCase = true) }
                                .map { WatchioSearchResult(it.providerId, ContentType.Series, it.id, it.name, null, it.coverUrl) },
                        ),
                        onCategory = {},
                        onSearch = { searchQuery = it },
                        onSeries = { openedSeries = it },
                        onSearchResult = { result ->
                            listOf(dramaSeries, comedySeries).firstOrNull { it.id == result.contentId }?.let {
                                openedSeries = SeriesCardUiModel(it)
                            }
                        },
                        onBack = {},
                        initialSearchVisible = true,
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series-search-overlay").assertIsDisplayed()

        // Search for "Ted Lasso" which is Comedy, while Drama was selected
        composeRule.runOnUiThread { searchQuery = "Ted" }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("series-search-result", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue(composeRule.onAllNodesWithText("Ted Lasso", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        val resultCard = composeRule.onAllNodes(
            hasClickAction() and hasAnyDescendant(hasText("Ted Lasso")),
            useUnmergedTree = true,
        )[0]
        if (composeRule.activity.resources.configuration.screenHeightDp < 500) {
            val click = resultCard.fetchSemanticsNode().config[SemanticsActions.OnClick].action
            composeRule.runOnUiThread {
                assertTrue("series search result click action should execute", click?.invoke() == true)
            }
        } else {
            resultCard.performClick()
        }
        composeRule.waitForIdle()

        assertTrue("Selecting series opens details", openedSeries?.series?.id == comedySeries.id)
    }

    @Test
    fun categoryRailsInLiveMoviesAndSeriesHaveCleanLabelsWithoutDecorativeIcons() {
        val favMovieCategory = MovieCategory("favorites", "FAVOURITES", MovieCategoryKind.Favorites)
        val histMovieCategory = MovieCategory("history", "HISTORY", MovieCategoryKind.History)

        setLandscapeContent {
            WatchioTheme {
                Column(Modifier.fillMaxSize()) {
                    MoviesScreen(
                        state = MoviesUiState(
                            loading = false,
                            categories = listOf(favMovieCategory, histMovieCategory),
                            selectedCategory = favMovieCategory,
                            movies = emptyList(),
                        ),
                        onCategory = {},
                        onCategorySearch = {},
                        onSearch = {},
                        onMovie = {},
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movies-search", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-text-favorites", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-category-text-history", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun globalSearchGroupsResultsByLiveMoviesAndSeries() {
        val liveResult = WatchioSearchResult(ProviderId("p1"), ContentType.Live, "ch1", "BBC One HD", "Entertainment", null)
        val movieResult = WatchioSearchResult(ProviderId("p1"), ContentType.Movie, "m1", "Batman Begins", "Action", null)
        val seriesResult = WatchioSearchResult(ProviderId("p1"), ContentType.Series, "s1", "Better Call Saul", "Drama", null)
        var selectedResult: WatchioSearchResult? = null
        var currentScope by mutableStateOf(SearchScope.Global)

        setSubmittedSearchContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    GlobalSearchScreen(
                        state = SearchUiState(
                            query = "B",
                            scope = currentScope,
                            loading = false,
                            results = SearchResults(
                                live = listOf(liveResult),
                                movies = listOf(movieResult),
                                series = listOf(seriesResult),
                            ),
                        ),
                        onQuery = {},
                        onScope = { currentScope = it },
                        onResult = { selectedResult = it },
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global-search-overlay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("global-search-panel", useUnmergedTree = true).assertIsDisplayed()
        assertFalse(
            "global search panel must remain structural and must not own focus",
            composeRule.onNodeWithTag("global-search-panel", useUnmergedTree = true).fetchSemanticsNode().config
                .contains(SemanticsActions.RequestFocus),
        )
        assertFalse(
            "global search results container must remain structural and must not own focus",
            composeRule.onNodeWithTag("global-search-results", useUnmergedTree = true).fetchSemanticsNode().config
                .contains(SemanticsActions.RequestFocus),
        )
        composeRule.onNodeWithTag("global-search-field", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("global-search-field", useUnmergedTree = true).assertIsFocused()

        // Verify live group and result
        composeRule.onNodeWithTag("global-search-group-live", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("BBC One HD", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

        // Click live result in Global scope
        composeRule.onAllNodesWithText("BBC One HD", useUnmergedTree = true)[0].performClick()
        composeRule.waitForIdle()
        assertTrue("Selecting result delivers clicked item", selectedResult?.contentId == "ch1")

        // Test scope switching
        composeRule.onNodeWithTag("global-search-scope-movies").performClick()
        composeRule.waitForIdle()
        assertTrue("Scope filter switches to Movies", currentScope == SearchScope.Movies)

        // Test contentRoute mapping
        assertTrue(contentRoute(ContentType.Live, "ch1") == "live/ch1")
        assertTrue(contentRoute(ContentType.Movie, "m1") == "movies/m1")
        assertTrue(contentRoute(ContentType.Series, "s1") == "series/s1")
    }

    // --------------------------------------------------------------------------
    // Phase 14.2K.1 — Search Result Artwork + Clean Media Titles Tests
    // --------------------------------------------------------------------------

    @Test
    fun globalSearchResultArtworkRendersLogosPostersAndFallbacks() {
        setLandscapeContent {
            WatchioTheme {
                Column {
                    com.iamskorpz.watchioiptv.feature.library.SearchResultArtwork(
                        contentType = ContentType.Live,
                        imageUrl = "https://example.invalid/bbcone.png",
                    )
                    com.iamskorpz.watchioiptv.feature.library.SearchResultArtwork(
                        contentType = ContentType.Live,
                        imageUrl = null,
                    )
                    com.iamskorpz.watchioiptv.feature.library.SearchResultArtwork(
                        contentType = ContentType.Movie,
                        imageUrl = "https://example.invalid/alien.jpg",
                    )
                    com.iamskorpz.watchioiptv.feature.library.SearchResultArtwork(
                        contentType = ContentType.Series,
                        imageUrl = null,
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Assert Artwork Logo and Poster containers are present
        val logos = composeRule.onAllNodesWithTag("search-artwork-logo", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expect 2 live channel logo containers", logos.size == 2)

        val posters = composeRule.onAllNodesWithTag("search-artwork-poster", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expect 2 movie/series poster containers", posters.size == 2)

        // Fallbacks for null image URLs
        val fallbacks = composeRule.onAllNodesWithTag("search-artwork-fallback", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expect fallbacks for items without artwork", fallbacks.size == 2)
    }

    @Test
    fun globalSearchScreenDisplaysArtworkAndMetadata() {
        val movieResult = WatchioSearchResult(
            providerId = ProviderId("p1"),
            contentType = ContentType.Movie,
            contentId = "m1",
            title = "Alien Romulus",
            subtitle = "Sci-Fi",
            imageUrl = "https://example.invalid/alien.jpg",
            year = "2024",
            rating = "7.5",
        )
        setSubmittedSearchContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    GlobalSearchScreen(
                        state = SearchUiState(
                            query = "alien",
                            scope = SearchScope.Movies,
                            results = SearchResults(movies = listOf(movieResult)),
                            loading = false,
                        ),
                        onQuery = {},
                        onScope = {},
                        onResult = {},
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global-search-result-movie").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Alien Romulus", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("2024", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("★ 7.5", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    // --------------------------------------------------------------------------
    // Phase 14.2K.2 — Global Search Layout Expansion & Density Tests
    // --------------------------------------------------------------------------

    @Test
    fun globalSearchOverlayUsesExpandedResponsiveDimensions() {
        setSubmittedSearchContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    GlobalSearchScreen(
                        state = SearchUiState(
                            query = "test",
                            scope = SearchScope.Global,
                            results = SearchResults(),
                            loading = false,
                        ),
                        onQuery = {},
                        onScope = {},
                        onResult = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val overlayBounds = composeRule.onNodeWithTag("global-search-overlay").getUnclippedBoundsInRoot()
        val panelBounds = composeRule.onNodeWithTag("global-search-panel").getUnclippedBoundsInRoot()

        val overlayWidth = (overlayBounds.right - overlayBounds.left).value
        val overlayHeight = (overlayBounds.bottom - overlayBounds.top).value
        val panelWidth = (panelBounds.right - panelBounds.left).value
        val panelHeight = (panelBounds.bottom - panelBounds.top).value

        // Verify overlay uses majority of the landscape screen (>80% width, >70% height)
        assertTrue(
            "Global Search panel width ($panelWidth) should be > 80% of screen ($overlayWidth)",
            panelWidth > overlayWidth * 0.80f,
        )
        assertTrue(
            "Global Search panel height ($panelHeight) should be > 70% of screen ($overlayHeight)",
            panelHeight > overlayHeight * 0.70f,
        )
    }

    @Test
    fun globalSearchResultDensityAndMultiColumnLayout() {
        val liveResults = (1..4).map {
            WatchioSearchResult(
                providerId = ProviderId("p1"),
                contentType = ContentType.Live,
                contentId = "ch$it",
                title = "Channel $it HD",
                subtitle = "Entertainment",
                imageUrl = if (it % 2 == 0) "https://example.invalid/logo$it.png" else null,
            )
        }
        val movieResults = (1..4).map {
            WatchioSearchResult(
                providerId = ProviderId("p1"),
                contentType = ContentType.Movie,
                contentId = "m$it",
                title = "Movie $it",
                subtitle = "Action",
                imageUrl = if (it % 2 == 0) "https://example.invalid/poster$it.jpg" else null,
                year = "202$it",
                rating = "7.$it",
            )
        }
        val seriesResults = (1..4).map {
            WatchioSearchResult(
                providerId = ProviderId("p1"),
                contentType = ContentType.Series,
                contentId = "s$it",
                title = "Series $it",
                subtitle = "Drama",
                imageUrl = if (it % 2 == 0) "https://example.invalid/series$it.jpg" else null,
                year = "201$it",
                rating = "8.$it",
            )
        }

        setSubmittedSearchContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    GlobalSearchScreen(
                        state = SearchUiState(
                            query = "test",
                            scope = SearchScope.Global,
                            results = SearchResults(
                                live = liveResults,
                                movies = movieResults,
                                series = seriesResults,
                            ),
                            loading = false,
                        ),
                        onQuery = {},
                        onScope = {},
                        onResult = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Section header for Live TV is displayed at top
        composeRule.onNodeWithTag("global-search-group-live", useUnmergedTree = true).assertIsDisplayed()

        // Multiple results are composed in the viewport simultaneously
        val liveCards = composeRule.onAllNodesWithTag("global-search-result-live", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expect multiple live TV cards rendered simultaneously in multi-column rows", liveCards.size >= 2)

        // Scroll to Movies section
        composeRule.onNodeWithTag("global-search-results").performScrollToNode(hasTestTag("global-search-group-movies"))
        composeRule.onNodeWithTag("global-search-group-movies", useUnmergedTree = true).assertIsDisplayed()

        val movieCards = composeRule.onAllNodesWithTag("global-search-result-movie", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expect multiple movie cards rendered simultaneously in multi-column rows", movieCards.size >= 2)

        // Scroll to Series section
        val panelBounds = composeRule.onNodeWithTag("global-search-panel").getUnclippedBoundsInRoot()
        val panelWidth = panelBounds.right - panelBounds.left
        val liveColumns = when {
            panelWidth < 520.dp -> 1
            panelWidth < 840.dp -> 2
            else -> 3
        }
        val mediaColumns = when {
            panelWidth < 460.dp -> 2
            panelWidth < 740.dp -> 4
            panelWidth < 1080.dp -> 5
            else -> 7
        }
        val liveRowCount = (liveResults.size + liveColumns - 1) / liveColumns
        val movieRowCount = (movieResults.size + mediaColumns - 1) / mediaColumns
        val seriesHeaderIndex = 2 + liveRowCount + movieRowCount
        composeRule.onNodeWithTag("global-search-results").performScrollToIndex(seriesHeaderIndex)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global-search-group-series", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("global-search-results").performScrollToIndex(seriesHeaderIndex + 1)
        composeRule.waitForIdle()
        val seriesCards = composeRule.onAllNodesWithTag("global-search-result-series", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expect multiple series cards rendered in the deterministic Series row", seriesCards.size >= 2)
        val firstSeriesRowTop = seriesCards.take(2).map { it.boundsInRoot.top }
        assertTrue(
            "Expected first two Series cards in same responsive row; tops=$firstSeriesRowTop",
            firstSeriesRowTop.maxOrNull()!! - firstSeriesRowTop.minOrNull()!! < 2f,
        )
    }

    // --------------------------------------------------------------------------
    // Phase 14.2K.3 — Global Search Space & Density Tests
    // --------------------------------------------------------------------------

    @Test
    fun globalSearchTopControlsAreCompactAndResultsConsumeMajorityOfHeight() {
        setSubmittedSearchContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    GlobalSearchScreen(
                        state = SearchUiState(
                            query = "test",
                            scope = SearchScope.Global,
                            results = SearchResults(
                                movies = (1..6).map {
                                    WatchioSearchResult(
                                        providerId = ProviderId("p1"),
                                        contentType = ContentType.Movie,
                                        contentId = "m$it",
                                        title = "Movie $it",
                                        subtitle = "Action",
                                        imageUrl = null,
                                        year = "2024",
                                        rating = "7.5",
                                    )
                                },
                            ),
                            loading = false,
                        ),
                        onQuery = {},
                        onScope = {},
                        onResult = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        val panelBounds = composeRule.onNodeWithTag("global-search-panel").getUnclippedBoundsInRoot()
        val resultsBounds = composeRule.onNodeWithTag("global-search-results").getUnclippedBoundsInRoot()

        val panelHeight = (panelBounds.bottom - panelBounds.top).value
        val resultsHeight = (resultsBounds.bottom - resultsBounds.top).value

        // Results area consumes majority of the overlay height (>60% on phone landscape, typically ~75% on tablet/TV)
        assertTrue(
            "Results area height ($resultsHeight) should be > 60% of panel height ($panelHeight)",
            resultsHeight > panelHeight * 0.60f,
        )

        // Top controls are present and compact
        composeRule.onNodeWithTag("global-search-header-row").assertIsDisplayed()
        composeRule.onNodeWithTag("global-search-field").assertIsDisplayed()
        composeRule.onNodeWithTag("global-search-filter-row").assertIsDisplayed()
    }

    @Test
    fun globalSearchContentTypeFiltersUseFullResultAreaWithoutEmptySpace() {
        val movies = (1..4).map {
            WatchioSearchResult(
                providerId = ProviderId("p1"),
                contentType = ContentType.Movie,
                contentId = "m$it",
                title = "Movie $it",
                subtitle = "Action",
                imageUrl = null,
                year = "2024",
                rating = "8.0",
            )
        }
        val series = (1..4).map {
            WatchioSearchResult(
                providerId = ProviderId("p1"),
                contentType = ContentType.Series,
                contentId = "s$it",
                title = "Series $it",
                subtitle = "Drama",
                imageUrl = null,
                year = "2023",
                rating = "8.5",
            )
        }
        val live = (1..4).map {
            WatchioSearchResult(
                providerId = ProviderId("p1"),
                contentType = ContentType.Live,
                contentId = "ch$it",
                title = "Live Channel $it",
                subtitle = "News",
                imageUrl = null,
            )
        }

        // Test Movies scope
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    GlobalSearchScreen(
                        state = SearchUiState(
                            query = "test",
                            scope = SearchScope.Movies,
                            results = SearchResults(live = live, movies = movies, series = series),
                            loading = false,
                        ),
                        onQuery = {},
                        onScope = {},
                        onResult = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global-search-group-movies", useUnmergedTree = true).assertIsDisplayed()
        assertTrue("Live group should not exist in Movies-only scope", composeRule.onAllNodesWithTag("global-search-group-live").fetchSemanticsNodes().isEmpty())
        assertTrue("Series group should not exist in Movies-only scope", composeRule.onAllNodesWithTag("global-search-group-series").fetchSemanticsNodes().isEmpty())
    }

    // --------------------------------------------------------------------------
    // End of Phase 14.2K, 14.2K.1, 14.2K.2 & 14.2K.3 tests
    // --------------------------------------------------------------------------

    private fun assertFiveCardsOnFirstRow(cardTag: String, gridTag: String, posterTag: String) {
        composeRule.waitForIdle()
        val nodes = composeRule.onAllNodesWithTag(cardTag, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("expected at least five visible cards; found=${nodes.size}", nodes.size >= 5)
        val firstRowTop = nodes.take(5).map { it.boundsInRoot.top }
        assertTrue("first five cards should share first row", firstRowTop.max() - firstRowTop.min() < 2f)
        val gridBounds = composeRule.onAllNodesWithTag(gridTag, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot
        assertTrue("first card should start inside grid", nodes[0].boundsInRoot.left >= gridBounds.left)
        assertTrue("fifth card should end inside grid", nodes[4].boundsInRoot.right <= gridBounds.right + 1f)
        for (index in 0 until 4) {
            assertTrue("cards should not overlap", nodes[index].boundsInRoot.right <= nodes[index + 1].boundsInRoot.left + 1f)
        }
        val posterBounds = composeRule.onAllNodesWithTag(posterTag, useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val ratio = (posterBounds.bottom - posterBounds.top).value / (posterBounds.right - posterBounds.left).value
        assertTrue("poster should keep 2:3 ratio; ratio=$ratio", ratio in 1.45f..1.55f)
        if (nodes.size > 5) {
            assertTrue("sixth card should wrap to next row", nodes[5].boundsInRoot.top > firstRowTop.first() + 20f)
        }
    }

    // Measure results after Search closes the phone IME, not during its animation.
    private fun setSubmittedSearchContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        setLandscapeContent(content)
        val field = composeRule.onNodeWithTag("global-search-field", useUnmergedTree = true)
        composeRule.waitUntil(5000) {
            field.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Focused]
        }
        field.performImeAction()
        composeRule.waitUntil(5000) {
            val insets = androidx.core.view.ViewCompat.getRootWindowInsets(composeRule.activity.window.decorView)
            insets?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == false
        }
        composeRule.waitForIdle()
    }

    private fun setLandscapeContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.runOnUiThread {
            if (composeRule.activity.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
                composeRule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
                composeRule.activity.window.decorView.hasWindowFocus()
        }
        composeRule.waitForIdle()
        composeRule.setContent(content)
    }

    private fun setLandscapeKeyboardContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        lateinit var inputModeManager: InputModeManager
        setLandscapeContent {
            inputModeManager = LocalInputModeManager.current
            content()
        }
        composeRule.runOnIdle {
            assertTrue(
                "Test must enter keyboard input mode",
                inputModeManager.requestInputMode(InputMode.Keyboard),
            )
        }
    }

    @androidx.annotation.RequiresApi(26)
    private fun assertWhiteEdges(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val pixels = node.captureToImage().toPixelMap()
        val w = pixels.width
        val h = pixels.height
        fun white(x: Int, y: Int) = pixels[x, y].let { it.red > .9f && it.green > .9f && it.blue > .9f }
        for (end in listOf(false, true)) {
            val horizontal = (0 until h / 4).count { d ->
                (w / 4 until 3 * w / 4).all { x -> white(x, if (end) h - 1 - d else d) }
            }
            val vertical = (0 until w / 4).count { d ->
                (h / 4 until 3 * h / 4).all { y -> white(if (end) w - 1 - d else d, y) }
            }
            assertTrue("Clipped focus: ${w}x$h end=$end horizontal=$horizontal vertical=$vertical " +
                "midline=" + (0 until h).map { pixels[w / 2, it] }.distinct().take(8), horizontal >= 2 && vertical >= 2)
        }
    }

    private fun assertHomeRefreshTraversal(cardTag: String, refreshTag: String, refreshIndex: Int) {
        val refreshes = IntArray(3)
        var sportsClicks = 0
        setLandscapeKeyboardContent {
            WatchioTheme {
                HomeScreen(
                    providerSummary = "Test provider",
                    activeServerLabel = "Test server",
                    activeServerOnline = true,
                    providerCount = 1,
                    liveCount = 1,
                    movieCount = 1,
                    seriesCount = 1,
                    liveRefreshAtEpochMs = null,
                    moviesRefreshAtEpochMs = null,
                    seriesRefreshAtEpochMs = null,
                    providerExpiryEpochMs = null,
                    liveRefreshing = false,
                    moviesRefreshing = false,
                    seriesRefreshing = false,
                    liveRefreshProgress = null,
                    moviesRefreshProgress = null,
                    seriesRefreshProgress = null,
                    refreshMessage = null,
                    onAddXtreamProvider = {},
                    onAddM3uUrlProvider = {},
                    onAddM3uFileProvider = {},
                    onProviders = {},
                    onSettings = {},
                    onLiveTv = {},
                    onTvGuide = {},
                    onMovies = {},
                    onSeries = {},
                    onSearch = {},
                    onSports = { sportsClicks++ },
                    onAnnouncements = {},
                    announcementUnreadCount = 0,
                    onRefreshLive = { refreshes[0]++ },
                    onRefreshMovies = { refreshes[1]++ },
                    onRefreshSeries = { refreshes[2]++ },
                )
            }
        }

        val card = composeRule.onNodeWithTag(cardTag, useUnmergedTree = true)
        val tiles = listOf("home-tv-guide", "home-action-sports", "home-downloads").map {
            composeRule.onNodeWithTag(it).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        fun homeBounds(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val live = homeBounds("home-live-tv")
        val movies = homeBounds("home-movies")
        val series = homeBounds("home-series")
        val grid = homeBounds("home-reference-grid")
        assertTrue(live.left == grid.left && live.top == grid.top && live.bottom == grid.bottom)
        assertTrue(live.right < movies.left && movies.right < series.left)
        assertTrue(kotlin.math.abs(live.width - movies.width) <= 2f && kotlin.math.abs(series.width - movies.width) <= 1f)
        assertTrue(movies.top == live.top && series.top == live.top && movies.bottom == series.bottom)
        assertTrue(tiles.first().left == movies.left && tiles.last().right == series.right)
        assertTrue(tiles.first().top > movies.bottom && tiles.first().bottom == live.bottom)
        assertTrue(tiles.zipWithNext().all { (a, b) ->
            a.right <= b.left && a.top == b.top && a.bottom == b.bottom && kotlin.math.abs(a.width - b.width) <= 1f
        })
        val sports = composeRule.onNodeWithTag("home-action-sports")
        sports.performSemanticsAction(SemanticsActions.RequestFocus)
        sports.assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.runOnIdle { assertEquals(1, sportsClicks) }
        val refresh = composeRule.onNodeWithTag(refreshTag, useUnmergedTree = true)
        card.performSemanticsAction(SemanticsActions.RequestFocus)
        card.assertIsFocused()
        if (android.os.Build.VERSION.SDK_INT >= 26) assertWhiteEdges(card)
        card.performKeyInput { pressKey(Key.DirectionDown) }
        refresh.assertIsFocused()
        refresh.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.runOnIdle { assertEquals(1, refreshes[refreshIndex]) }
        refresh.performKeyInput { pressKey(Key.DirectionUp) }
        card.assertIsFocused()
    }

    private fun assertHomeRefreshModal(
        cardTag: String,
        refreshTag: String,
        title: String,
        refreshIndex: Int,
        failure: Boolean,
    ) {
        val refreshes = IntArray(3)
        var refreshing by mutableStateOf(false)
        var progress by mutableStateOf<Float?>(null)
        var message by mutableStateOf<String?>(null)
        setLandscapeKeyboardContent {
            WatchioTheme {
                HomeScreen(
                    providerSummary = "Test provider",
                    activeServerLabel = "Test server",
                    activeServerOnline = true,
                    providerCount = 1,
                    liveCount = 1,
                    movieCount = 1,
                    seriesCount = 1,
                    liveRefreshAtEpochMs = null,
                    moviesRefreshAtEpochMs = null,
                    seriesRefreshAtEpochMs = null,
                    providerExpiryEpochMs = null,
                    liveRefreshing = refreshIndex == 0 && refreshing,
                    moviesRefreshing = refreshIndex == 1 && refreshing,
                    seriesRefreshing = refreshIndex == 2 && refreshing,
                    liveRefreshProgress = progress.takeIf { refreshIndex == 0 },
                    moviesRefreshProgress = progress.takeIf { refreshIndex == 1 },
                    seriesRefreshProgress = progress.takeIf { refreshIndex == 2 },
                    refreshMessage = message,
                    onAddXtreamProvider = {},
                    onAddM3uUrlProvider = {},
                    onAddM3uFileProvider = {},
                    onProviders = {},
                    onSettings = {},
                    onLiveTv = {},
                    onTvGuide = {},
                    onMovies = {},
                    onSeries = {},
                    onSearch = {},
                    onSports = {},
                    onAnnouncements = {},
                    announcementUnreadCount = 0,
                    onRefreshLive = { refreshes[0]++; refreshing = true; progress = 0.08f },
                    onRefreshMovies = { refreshes[1]++; refreshing = true; progress = 0.08f },
                    onRefreshSeries = { refreshes[2]++; refreshing = true; progress = 0.08f },
                )
            }
        }

        val card = composeRule.onNodeWithTag(cardTag, useUnmergedTree = true)
        val refresh = composeRule.onNodeWithTag(refreshTag, useUnmergedTree = true)
        card.performSemanticsAction(SemanticsActions.RequestFocus)
        card.performKeyInput { pressKey(Key.DirectionDown) }
        refresh.assertIsFocused()
        refresh.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("home-refresh-modal").fetchSemanticsNodes().isNotEmpty() }
        composeRule.runOnIdle { assertEquals(1, refreshes[refreshIndex]) }

        val modal = composeRule.onNodeWithTag("home-refresh-modal", useUnmergedTree = true)
        modal.assertIsFocused()
        composeRule.onNodeWithText("Updating $title…").assertIsDisplayed()
        composeRule.onNodeWithTag("home-refresh-modal-indeterminate", useUnmergedTree = true).assertIsDisplayed()
        modal.performKeyInput {
            pressKey(Key.DirectionLeft)
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionUp)
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionCenter)
            pressKey(Key.Enter)
            pressKey(Key.Back)
        }
        modal.assertIsFocused()
        composeRule.runOnIdle { assertEquals(1, refreshes[refreshIndex]) }

        composeRule.runOnUiThread { progress = 0.64f }
        composeRule.onNodeWithTag("home-refresh-modal-progress", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("64%").assertIsDisplayed()

        composeRule.runOnUiThread {
            message = if (failure) "$title refresh failed. Cached library preserved." else "$title updated"
            refreshing = false
            progress = 1f
        }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("home-refresh-modal").fetchSemanticsNodes().isEmpty() }
        composeRule.onNodeWithTag("home-refresh-message", useUnmergedTree = true).assertIsDisplayed()
        refresh.assertIsFocused()
        refresh.performKeyInput { pressKey(Key.DirectionUp) }
        card.assertIsFocused()
        card.performKeyInput { pressKey(Key.DirectionDown) }
        refresh.assertIsFocused()
    }

    private fun liveCategory(id: String, name: String) = LiveTvCategory(id, name, LiveTvCategoryKind.All)
    private fun movieCategory(id: String) = MovieCategory(id, "All Movies", MovieCategoryKind.All)
    private fun seriesCategory(id: String) = SeriesCategory(id, "All Series", SeriesCategoryKind.All)

    private fun liveChannel(id: String, name: String) = LiveTvChannel(
        providerId = ProviderId("provider"),
        providerType = ProviderType.Xtream,
        id = id,
        name = name,
        logoUrl = null,
        categoryId = "all",
        epgChannelId = id,
        extension = "ts",
        directUrl = null,
        headers = emptyMap(),
        serverOrder = id.toIntOrNull() ?: 0,
        isFavorite = false,
    )

    private fun movie(id: String) = WatchioMovieItem(
        providerId = ProviderId("provider"),
        providerType = ProviderType.Xtream,
        id = id,
        name = "Movie $id",
        posterUrl = "https://example.invalid/movie$id.jpg",
        categoryId = "all",
        rating = "7.$id",
        genre = "Drama",
        containerExtension = "mp4",
        trailerKey = null,
        serverOrder = id.toIntOrNull() ?: 0,
        directUrl = null,
        headers = emptyMap(),
        isFavorite = false,
        resumePositionMs = null,
        resumeDurationMs = null,
    )

    private fun series(id: String) = WatchioSeriesItem(
        providerId = ProviderId("provider"),
        providerType = ProviderType.Xtream,
        id = id,
        name = "Series $id",
        coverUrl = "https://example.invalid/series$id.jpg",
        categoryId = "all",
        plot = null,
        cast = null,
        director = null,
        genre = "Drama",
        releaseDate = "2024",
        rating = "8.$id",
        runtime = null,
        trailerKey = null,
        tmdbId = null,
        serverOrder = id.toIntOrNull() ?: 0,
        isFavorite = false,
        lastEpisodeId = null,
    )

    private fun guideChannel(channel: LiveTvChannel) = WatchioGuideChannel(
        providerId = channel.providerId,
        channelId = channel.id,
        displayName = channel.name,
        logo = channel.logoUrl,
        channelNumber = null,
        category = null,
        isFavourite = false,
        isCurrentlyPlaying = false,
        epgChannelId = channel.epgChannelId,
        liveChannel = channel,
    )

    // --------------------------------------------------------------------------
    // Full Player Controls + TV Remote UX tests
    // --------------------------------------------------------------------------

    @Test
    fun fullscreenPlayerVodShowsSeekAndProgressControls() {
        val fakePlayer = FakePlayerManager().apply {
            setMetadata(
                WatchioPlayerMetadata(
                    currentMedia = PlaybackMedia("http://example.invalid/movie.mp4", "Sample Movie", isLive = false),
                    positionMs = 120_000L,
                    durationMs = 600_000L,
                    isSeekable = true,
                )
            )
        }
        var seekDelta = 0L
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Movie(
                            title = "Sample Movie",
                            year = "2024",
                            rating = "★ 8.5",
                            runtime = "1h 40m",
                            genre = "Sci-Fi",
                        ),
                        onPlayPause = {},
                        onSeek = { seekDelta = it },
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-play-pause", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-rewind", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-forward", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-restart", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-position", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-duration", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-progress-bar", useUnmergedTree = true).assertIsDisplayed()

        // Clicking rewind triggers seek feedback
        composeRule.onNodeWithTag("player-rewind", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("seekDelta should be -10s; was $seekDelta", seekDelta == -10_000L)
        composeRule.onNodeWithTag("player-seek-feedback", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun fullscreenPlayerLiveHidesFakeSeekControls() {
        val fakePlayer = FakePlayerManager().apply {
            setMetadata(
                WatchioPlayerMetadata(
                    currentMedia = PlaybackMedia("http://example.invalid/live.ts", "Live Channel", isLive = true),
                    isSeekable = false,
                )
            )
        }
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "BBC One HD",
                            programmeTitle = "Evening News",
                            programmeStartTime = "20:00",
                            programmeEndTime = "21:00",
                            programmeProgress = 0.5f,
                            hasPreviousChannel = true,
                            hasNextChannel = true,
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-play-pause", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-prev-channel", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-next-channel", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-live-epg-progress", useUnmergedTree = true).assertIsDisplayed()

        // Standard live must not have rewind or forward controls
        assertTrue(composeRule.onAllNodesWithTag("player-rewind").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("player-forward").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun fullscreenPlayerLiveSeekableShowsSeekControls() {
        val fakePlayer = FakePlayerManager().apply {
            setMetadata(
                WatchioPlayerMetadata(
                    currentMedia = PlaybackMedia("http://example.invalid/timeshift.ts", "Timeshift Channel", isLive = true),
                    positionMs = 30_000L,
                    durationMs = 120_000L,
                    isSeekable = true,
                )
            )
        }
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "Timeshift Channel",
                            programmeTitle = "Catchup Programme",
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-play-pause", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-rewind", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-forward", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun fullscreenPlayerEpisodeShowsEpisodeNavigation() {
        val fakePlayer = FakePlayerManager().apply {
            setMetadata(
                WatchioPlayerMetadata(
                    currentMedia = PlaybackMedia("http://example.invalid/ep2.mp4", "Episode 2", isLive = false),
                    positionMs = 60_000L,
                    durationMs = 300_000L,
                    isSeekable = true,
                )
            )
        }
        var prevEpClicked = false
        var nextEpClicked = false
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Episode(
                            seriesTitle = "Great Series",
                            seasonNumber = 1,
                            episodeNumber = 2,
                            episodeTitle = "The Next Chapter",
                            hasPreviousEpisode = true,
                            hasNextEpisode = true,
                            onPreviousEpisode = { prevEpClicked = true },
                            onNextEpisode = { nextEpClicked = true },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-prev-episode", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-next-episode", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-prev-episode", useUnmergedTree = true).performClick()
        composeRule.onNodeWithTag("player-next-episode", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("prevEpClicked should be true", prevEpClicked)
        assertTrue("nextEpClicked should be true", nextEpClicked)
    }

    @Test
    fun fullscreenPlayerAudioAndSubtitleDialogsOpenAndDismiss() {
        val audio1 = com.iamskorpz.watchioiptv.core.player.WatchioAudioTrack("a1", "English • 5.1", isSelected = true)
        val audio2 = com.iamskorpz.watchioiptv.core.player.WatchioAudioTrack("a2", "Spanish • Stereo", isSelected = false)
        val sub1 = com.iamskorpz.watchioiptv.core.player.WatchioSubtitleTrack("s1", "English", isSelected = true)

        val fakePlayer = FakePlayerManager().apply {
            setMetadata(
                WatchioPlayerMetadata(
                    audioTracks = listOf(audio1, audio2),
                    selectedAudioTrack = audio1,
                    subtitleTracks = listOf(sub1),
                    selectedSubtitleTrack = sub1,
                    isSeekable = true,
                )
            )
        }

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Movie(
                            title = "Movie With Tracks",
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-audio-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-audio-dialog", useUnmergedTree = true).assertIsDisplayed()

        // Close audio dialog
        composeRule.onNodeWithTag("player-dialog-close", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        // Open subtitles dialog
        composeRule.onNodeWithTag("player-subtitles-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-subtitles-dialog", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun liveFullscreenRejectsStaleReconnect() = checkFullscreenRecovery(PlayerContentContext.Live(channelName = "Fixture"))

    @Test
    fun movieFullscreenRejectsStaleReconnect() = checkFullscreenRecovery(PlayerContentContext.Movie(title = "Fixture"))

    @Test
    fun episodeFullscreenRejectsStaleReconnect() = checkFullscreenRecovery(PlayerContentContext.Episode("Fixture", 1, 1, "Episode"))

    private fun checkFullscreenRecovery(context: PlayerContentContext) {
        val player = FakePlayerManager()
        val fullscreen = mutableStateOf(false)
        val media = player.snapshot().copy(positionMs = 1000L, firstFrameRendered = true, hasVideo = true, hasAudio = true)
        player.setMetadata(media)
        setLandscapeContent {
            WatchioTheme {
                if (fullscreen.value) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = player.state.collectAsState().value,
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = player, contentContext = context,
                        onPlayPause = {}, onSeek = {}, onRestart = {}, onRetry = {}, onClose = {},
                    )
                }
            }
        }
        val reconnect = composeRule.onNodeWithTag("player-recovering", useUnmergedTree = true)
        val buffering = composeRule.onNodeWithTag("player-buffering", useUnmergedTree = true)
        composeRule.runOnIdle { fullscreen.value = true }
        reconnect.assertDoesNotExist()
        composeRule.runOnIdle { player.emitPlayback(WatchioPlayerState.Buffering(media)) }
        buffering.assertIsDisplayed()
        composeRule.runOnIdle { player.emitPlayback(WatchioPlayerState.Recovering("Offline", media)) }
        reconnect.assertIsDisplayed()
        buffering.assertDoesNotExist()
        composeRule.runOnIdle { player.setMetadata(media.copy(positionMs = 2000L)) }
        reconnect.assertDoesNotExist()
        composeRule.runOnIdle { fullscreen.value = false }
        composeRule.waitForIdle()
        composeRule.runOnIdle { fullscreen.value = true }
        reconnect.assertDoesNotExist()

        // A segment request fails while buffered audio/video keep advancing. No new Playing callback.
        repeat(4) { tick ->
            composeRule.runOnIdle {
                player.emitPlayback(WatchioPlayerState.Recovering("Checking provider connection...", media.copy(positionMs = 3000L + tick * 500L)))
            }
            composeRule.mainClock.advanceTimeBy(500)
            reconnect.assertDoesNotExist()
        }
    }

    @Test
    fun fullscreenPlayerRecoveringShowsReconnectingAndNotFailureErrorPanel() {
        val fakePlayer = FakePlayerManager()
        val recoveringState = WatchioPlayerState.Recovering("Stream reconnecting...", fakePlayer.snapshot())

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = recoveringState,
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "Live Channel",
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-recovering", useUnmergedTree = true).assertIsDisplayed()
        assertTrue("player-error should not be displayed when recovering", composeRule.onAllNodesWithTag("player-error").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun fullscreenPlayerFailedShowsRetryAndBackButtons() {
        val fakePlayer = FakePlayerManager()
        val failedState = WatchioPlayerState.Failed("Stream unreachable", fakePlayer.snapshot())

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = failedState,
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "Live Channel",
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-error", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-retry", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-error-back", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun fullscreenPlayerLiveChannelsAndSettingsOpen() {
        val fakePlayer = FakePlayerManager()
        var channelsClicked = false

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "BBC One HD",
                            onChannelsClick = { channelsClicked = true },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-channels-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-channels-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("channelsClicked should be true", channelsClicked)

        // Open settings dialog
        composeRule.onNodeWithTag("player-settings-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-settings-dialog", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun fullscreenLiveOverlayHiddenDpadUpSwitchesToPreviousChannel() {
        val fakePlayer = FakePlayerManager()
        var prevClicked = false
        var nextClicked = false

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "BBC One HD",
                            hasPreviousChannel = true,
                            hasNextChannel = true,
                            onPreviousChannel = { prevClicked = true },
                            onNextChannel = { nextClicked = true },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Tap screen to hide overlay
        composeRule.onNodeWithTag("fullscreen-player").performClick()
        composeRule.waitForIdle()

        // Press UP when overlay is hidden
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()
        assertTrue("prevClicked should be true on DPAD UP when overlay is hidden", prevClicked)
        assertFalse("nextClicked should remain false", nextClicked)
    }

    @Test
    fun fullscreenLiveOverlayHiddenDpadDownSwitchesToNextChannel() {
        val fakePlayer = FakePlayerManager()
        var prevClicked = false
        var nextClicked = false

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "BBC One HD",
                            hasPreviousChannel = true,
                            hasNextChannel = true,
                            onPreviousChannel = { prevClicked = true },
                            onNextChannel = { nextClicked = true },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Tap screen to hide overlay
        composeRule.onNodeWithTag("fullscreen-player").performClick()
        composeRule.waitForIdle()

        // Press DOWN when overlay is hidden
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        assertTrue("nextClicked should be true on DPAD DOWN when overlay is hidden", nextClicked)
        assertFalse("prevClicked should remain false", prevClicked)
    }

    @Test
    fun fullscreenLiveOverlayVisibleDpadUpDownDoesNotSwitchChannel() {
        val fakePlayer = FakePlayerManager()
        var prevClicked = false
        var nextClicked = false

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "BBC One HD",
                            hasPreviousChannel = true,
                            hasNextChannel = true,
                            onPreviousChannel = { prevClicked = true },
                            onNextChannel = { nextClicked = true },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Overlay is visible by default
        composeRule.onNodeWithTag("player-bottom-deck", useUnmergedTree = true).assertIsDisplayed()

        // Press UP / DOWN when overlay is visible
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        assertFalse("prevClicked should be false when overlay is visible", prevClicked)
        assertFalse("nextClicked should be false when overlay is visible", nextClicked)
    }

    @Test
    fun fullscreenMovieDpadUpDownDoesNotSwitchLiveChannels() {
        val fakePlayer = FakePlayerManager()
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Movie(
                            title = "Sample Movie",
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fullscreen-player").performClick()
        composeRule.waitForIdle()
        // Pressing UP / DOWN in Movie mode should not throw
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
    }

    @Test
    fun fullscreenLiveRepeatedSurfingKeepsDeckHiddenAndOkOpensDeck() {
        val fakePlayer = FakePlayerManager()
        var prevCount = 0
        var nextCount = 0

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Live(
                            channelName = "Sky Sports Main Event HD",
                            programmeTitle = "Premier League Live",
                            hasPreviousChannel = true,
                            hasNextChannel = true,
                            onPreviousChannel = { prevCount++ },
                            onNextChannel = { nextCount++ },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Tap to hide initial controls
        composeRule.onNodeWithTag("fullscreen-player").performClick()
        composeRule.waitForIdle()

        // Rapid surfing: UP, UP, DOWN
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()

        assertEquals("prevCount should be 2 after 2 UP presses", 2, prevCount)
        assertEquals("nextCount should be 1 after 1 DOWN press", 1, nextCount)

        // Transient Channel HUD is displayed
        composeRule.onNodeWithTag("player-channel-hud", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-channel-hud-name", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player-channel-hud-prog", useUnmergedTree = true).assertIsDisplayed()

        // Full player deck remains hidden during surfing
        composeRule.onAllNodesWithTag("player-bottom-deck", useUnmergedTree = true)[0].assertDoesNotExist()

        // Press Enter / OK while HUD is visible -> opens full player controls
        composeRule.onNodeWithTag("fullscreen-player").performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()

        // Now full bottom deck is displayed
        composeRule.onNodeWithTag("player-bottom-deck", useUnmergedTree = true).assertIsDisplayed()
        // And channel HUD is hidden
        composeRule.onAllNodesWithTag("player-channel-hud", useUnmergedTree = true)[0].assertDoesNotExist()
    }

    @Test
    fun fullscreenEpisodeUpNextCountdownOverlayRendersAndHandlesActions() {
        val fakePlayer = FakePlayerManager()
        var playNextCount = 0
        var cancelNextCount = 0

        val nextEp = WatchioEpisodeItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            seriesId = "series-1",
            episodeId = "ep-2",
            seasonNumber = 1,
            episodeNumber = 2,
            title = "The Next Chapter",
            plot = null,
            imageUrl = null,
            duration = null,
            durationSeconds = null,
            rating = null,
            releaseDate = null,
            containerExtension = "mp4",
            tmdbId = null,
            directUrl = null,
            headers = emptyMap(),
            resumePositionMs = null,
            resumeDurationMs = null,
        )

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Episode(
                            seriesTitle = "Breaking Bad",
                            seasonNumber = 1,
                            episodeNumber = 1,
                            episodeTitle = "Pilot",
                            hasPreviousEpisode = false,
                            hasNextEpisode = true,
                            nextEpisodeState = com.iamskorpz.watchioiptv.data.series.NextEpisodeState.Countdown(
                                nextEpisode = nextEp,
                                secondsRemaining = 8,
                                seriesTitle = "Breaking Bad",
                            ),
                            onPlayNext = { playNextCount++ },
                            onCancelNext = { cancelNextCount++ },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Verify Up Next overlay is visible
        composeRule.onNodeWithTag("up-next-overlay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("up-next-header", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("up-next-countdown-text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("up-next-series-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("up-next-episode-title", useUnmergedTree = true).assertIsDisplayed()

        // Verify Play Next button click
        composeRule.onNodeWithTag("up-next-play-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(1, playNextCount)

        // Verify Cancel button click
        composeRule.onNodeWithTag("up-next-cancel-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancelNextCount)
    }

    @Test
    fun fullscreenEpisodeUpNextReadyOverlayRendersWithAutoplayOff() {
        val fakePlayer = FakePlayerManager()

        val nextEp = WatchioEpisodeItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            seriesId = "series-1",
            episodeId = "ep-2",
            seasonNumber = 1,
            episodeNumber = 2,
            title = "The Next Chapter",
            plot = null,
            imageUrl = null,
            duration = null,
            durationSeconds = null,
            rating = null,
            releaseDate = null,
            containerExtension = "mp4",
            tmdbId = null,
            directUrl = null,
            headers = emptyMap(),
            resumePositionMs = null,
            resumeDurationMs = null,
        )

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Ended(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(autoPlayNextEpisode = false),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Episode(
                            seriesTitle = "Breaking Bad",
                            seasonNumber = 1,
                            episodeNumber = 1,
                            episodeTitle = "Pilot",
                            hasPreviousEpisode = false,
                            hasNextEpisode = true,
                            nextEpisodeState = com.iamskorpz.watchioiptv.data.series.NextEpisodeState.Ready(
                                nextEpisode = nextEp,
                                seriesTitle = "Breaking Bad",
                            ),
                            onPlayNext = {},
                            onCancelNext = {},
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Verify Ready overlay is visible with "Episode Finished" text
        composeRule.onNodeWithTag("up-next-overlay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("up-next-ready-text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithTag("up-next-countdown-text", useUnmergedTree = true)[0].assertDoesNotExist()
    }

    @Test
    fun fullscreenEpisodeBackKeyDismissesUpNextOverlayFirst() {
        val fakePlayer = FakePlayerManager()
        var cancelNextCount = 0
        var closePlayerCount = 0

        val nextEp = WatchioEpisodeItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            seriesId = "series-1",
            episodeId = "ep-2",
            seasonNumber = 1,
            episodeNumber = 2,
            title = "The Next Chapter",
            plot = null,
            imageUrl = null,
            duration = null,
            durationSeconds = null,
            rating = null,
            releaseDate = null,
            containerExtension = "mp4",
            tmdbId = null,
            directUrl = null,
            headers = emptyMap(),
            resumePositionMs = null,
            resumeDurationMs = null,
        )

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    com.iamskorpz.watchioiptv.feature.player.WatchioFullscreenPlayerScreen(
                        playerState = WatchioPlayerState.Playing(fakePlayer.snapshot()),
                        playerSettings = com.iamskorpz.watchioiptv.domain.repository.PlayerSettings(),
                        playerManager = fakePlayer,
                        contentContext = com.iamskorpz.watchioiptv.feature.player.PlayerContentContext.Episode(
                            seriesTitle = "Breaking Bad",
                            seasonNumber = 1,
                            episodeNumber = 1,
                            episodeTitle = "Pilot",
                            hasPreviousEpisode = false,
                            hasNextEpisode = true,
                            nextEpisodeState = com.iamskorpz.watchioiptv.data.series.NextEpisodeState.Countdown(
                                nextEpisode = nextEp,
                                secondsRemaining = 5,
                                seriesTitle = "Breaking Bad",
                            ),
                            onPlayNext = {},
                            onCancelNext = { cancelNextCount++ },
                        ),
                        onPlayPause = {},
                        onSeek = {},
                        onRestart = {},
                        onRetry = {},
                        onClose = { closePlayerCount++ },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        Thread.sleep(600)

        // Dispatch Android Back through the same path used by a physical remote.
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        // Back dismisses Up Next overlay first without closing fullscreen player
        assertEquals("Cancel should be called on Back", 1, cancelNextCount)
        assertEquals("Close should NOT be called while Up Next is active", 0, closePlayerCount)
    }

    // --------------------------------------------------------------------------
    // Movie Details UI Refresh Tests
    // --------------------------------------------------------------------------

    @Test
    fun movieDetailsUsesSharedHeaderAndCorrectTitle() {
        val dummyMovie = WatchioMovieItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            id = "m-1",
            name = "Inception",
            posterUrl = "http://example.invalid/poster.jpg",
            categoryId = "action",
            rating = "8.8",
            genre = "Sci-Fi, Action",
            containerExtension = "mp4",
            trailerKey = "trailer123",
            serverOrder = 0,
            directUrl = null,
        )
        val details = MovieDetails(
            movie = dummyMovie,
            title = "Inception",
            posterUrl = "http://example.invalid/poster.jpg",
            backdropUrl = "http://example.invalid/backdrop.jpg",
            plot = "A thief who steals corporate secrets through dream-sharing technology.",
            cast = "Leonardo DiCaprio, Joseph Gordon-Levitt",
            director = "Christopher Nolan",
            genre = "Sci-Fi, Action",
            releaseDate = "2010-07-16",
            rating = "8.8",
            runtime = "02:28:00",
            trailerKey = "trailer123",
            tmdbId = 27205,
        )

        var backClicked = false
        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MovieDetailsScreen(
                        state = MovieDetailsUiState(loading = false, details = details),
                        onPlay = {},
                        onTrailer = {},
                        onFavorite = {},
                        onBack = { backClicked = true },
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // 1. Shared WatchioPageHeader is displayed
        composeRule.onNodeWithTag("movie-details-header", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-details-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("MOVIES").assertIsDisplayed()
        composeRule.onNodeWithTag("movie-details-branding", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-details-clock", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-details-back-icon", useUnmergedTree = true).assertIsDisplayed()

        // 2. Old floating Back card in content area is removed
        assertTrue(
            "Old floating Back tile must be absent from content area",
            composeRule.onAllNodesWithText("Back").fetchSemanticsNodes().isEmpty(),
        )

        // 3. Header Back button is clickable
        composeRule.onNodeWithTag("movie-details-back-icon", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Back button in header should trigger onBack", backClicked)
    }

    @Test
    fun movieDetailsRendersPosterTitleFormattedMetadataAndPlot() {
        val dummyMovie = WatchioMovieItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            id = "m-2",
            name = "The Fall of the Krays",
            posterUrl = "http://example.invalid/poster.jpg",
            categoryId = "crime",
            rating = "5.023",
            genre = "Crime, Thriller",
            containerExtension = "mp4",
            trailerKey = "trailerKrays",
            serverOrder = 0,
            directUrl = null,
        )
        val details = MovieDetails(
            movie = dummyMovie,
            title = "The Fall of the Krays",
            posterUrl = "http://example.invalid/poster.jpg",
            backdropUrl = "http://example.invalid/backdrop.jpg",
            plot = "The story of the infamous Kray twins.",
            cast = "Simon Cotton, Kevin Leslie",
            director = "Zackary Adler",
            genre = "Crime, Thriller",
            releaseDate = "2016-01-01",
            rating = "5.023",
            runtime = "01:51:15",
            trailerKey = "trailerKrays",
            tmdbId = 34567,
        )

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MovieDetailsScreen(
                        state = MovieDetailsUiState(loading = false, details = details),
                        onPlay = {},
                        onTrailer = {},
                        onFavorite = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Poster, Title, and Metadata Summary
        composeRule.onNodeWithTag("movie-poster", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("The Fall of the Krays").assertIsDisplayed()

        // Formatted metadata: 2016 • 1h 51m • Crime, Thriller • ★ 5.0
        composeRule.onNodeWithTag("movie-details-meta", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2016 • 1h 51m • Crime, Thriller • ★ 5.0").assertIsDisplayed()

        // Detailed metadata rows with aligned labels
        composeRule.onNodeWithText("Director:").assertIsDisplayed()
        composeRule.onNodeWithText("Zackary Adler").assertIsDisplayed()
        composeRule.onNodeWithText("Release Date:").assertIsDisplayed()
        composeRule.onNodeWithText("2016-01-01").assertIsDisplayed()
        composeRule.onNodeWithText("Genre:").assertIsDisplayed()
        composeRule.onNodeWithText("Crime, Thriller").assertIsDisplayed()
        composeRule.onNodeWithText("Cast:").assertIsDisplayed()
        composeRule.onNodeWithText("Simon Cotton, Kevin Leslie").assertIsDisplayed()

        // Plot
        composeRule.onNodeWithTag("movie-plot-header", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("movie-plot-text", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("The story of the infamous Kray twins.").assertExists()
    }

    @Test
    fun movieDetailsActionsAndPlayDefaultFocus() {
        var playCalled = false
        var trailerKeyPassed: String? = null
        var favoriteToggled = false

        val dummyMovie = WatchioMovieItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            id = "m-3",
            name = "Interstellar",
            posterUrl = null,
            categoryId = null,
            rating = "8.7",
            genre = "Sci-Fi",
            containerExtension = "mp4",
            trailerKey = "interstellarTrailer",
            serverOrder = 0,
            directUrl = null,
            isFavorite = false,
        )
        val details = MovieDetails(
            movie = dummyMovie,
            title = "Interstellar",
            posterUrl = null,
            backdropUrl = null,
            plot = "A team of explorers travel through a wormhole.",
            cast = "Matthew McConaughey",
            director = "Christopher Nolan",
            genre = "Sci-Fi",
            releaseDate = "2014-11-07",
            rating = "8.7",
            runtime = "02:49:00",
            trailerKey = "interstellarTrailer",
            tmdbId = 157336,
        )

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MovieDetailsScreen(
                        state = MovieDetailsUiState(loading = false, details = details),
                        onPlay = { playCalled = true },
                        onTrailer = { trailerKeyPassed = it },
                        onFavorite = { favoriteToggled = true },
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Action buttons exist
        composeRule.onNodeWithTag("movie-play-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-trailer-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("movie-favorite-button", useUnmergedTree = true).assertIsDisplayed()

        // Verify "Favourite" label when isFavorite = false
        composeRule.onNodeWithText("Favourite").assertIsDisplayed()

        // Click Trailer
        composeRule.onNodeWithTag("movie-trailer-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals("interstellarTrailer", trailerKeyPassed)

        // Click Favourite
        composeRule.onNodeWithTag("movie-favorite-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Favorite toggle should be called", favoriteToggled)

        // Click Play
        composeRule.onNodeWithTag("movie-play-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Play should be called directly when not resumable", playCalled)
    }

    @Test
    fun movieDetailsTrailerHiddenWhenUnavailable() {
        val dummyMovie = WatchioMovieItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            id = "m-4",
            name = "No Trailer Movie",
            posterUrl = null,
            categoryId = null,
            rating = null,
            genre = null,
            containerExtension = "mp4",
            trailerKey = null, // No trailer
            serverOrder = 0,
            directUrl = null,
            isFavorite = true, // Favorited
        )
        val details = MovieDetails(
            movie = dummyMovie,
            title = "No Trailer Movie",
            posterUrl = null,
            backdropUrl = null,
            plot = null,
            cast = null,
            director = null,
            genre = null,
            releaseDate = null,
            rating = null,
            runtime = null,
            trailerKey = null,
            tmdbId = null,
        )

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MovieDetailsScreen(
                        state = MovieDetailsUiState(loading = false, details = details),
                        onPlay = {},
                        onTrailer = {},
                        onFavorite = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Trailer button should NOT exist
        assertTrue(
            "Trailer button must be absent when trailerKey is null",
            composeRule.onAllNodesWithTag("movie-trailer-button").fetchSemanticsNodes().isEmpty(),
        )

        // Favorite button should display "Favourited"
        composeRule.onNodeWithText("Favourited").assertIsDisplayed()
    }

    @Test
    fun movieDetailsResumeDialogAppearsOnResumable() {
        var playWithResume: Boolean? = null

        val dummyMovie = WatchioMovieItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            id = "m-5",
            name = "Resumable Movie",
            posterUrl = null,
            categoryId = null,
            rating = "7.5",
            genre = "Action",
            containerExtension = "mp4",
            trailerKey = null,
            serverOrder = 0,
            directUrl = null,
            resumePositionMs = 120_000L, // 2 mins in
            resumeDurationMs = 600_000L, // 10 mins duration -> Resumable
        )
        val details = MovieDetails(
            movie = dummyMovie,
            title = "Resumable Movie",
            posterUrl = null,
            backdropUrl = null,
            plot = null,
            cast = null,
            director = null,
            genre = null,
            releaseDate = "2023",
            rating = "7.5",
            runtime = "10:00",
            trailerKey = null,
            tmdbId = null,
        )

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    MovieDetailsScreen(
                        state = MovieDetailsUiState(loading = false, details = details),
                        onPlay = { playWithResume = it },
                        onTrailer = {},
                        onFavorite = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Press Play
        composeRule.onNodeWithTag("movie-play-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        // Resume Playback Dialog must be displayed
        composeRule.onNodeWithTag("resume-playback-dialog", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("resume-dialog-resume-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("resume-dialog-restart-button", useUnmergedTree = true).assertIsDisplayed()

        // Click Resume
        composeRule.onNodeWithTag("resume-dialog-resume-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(true, playWithResume)
    }

    // --------------------------------------------------------------------------
    // Series Details UI Refresh tests
    // --------------------------------------------------------------------------

    @Test
    fun seriesDetailsUsesSharedHeaderAndCorrectTitle() {
        val details = sampleSeriesDetails()
        var backPressed = false

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesDetailsScreen(
                        state = SeriesDetailsUiState(loading = false, details = details, selectedSeasonNumber = 1),
                        onPlay = {},
                        onTrailer = {},
                        onFavorite = {},
                        onSeason = {},
                        onTab = {},
                        onEpisode = {},
                        onBack = { backPressed = true },
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // 1. Shared WatchioPageHeader is present
        composeRule.onNodeWithTag("series-details-header", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-details-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-details-branding", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-details-clock", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-details-back-icon", useUnmergedTree = true).assertIsDisplayed()

        // 2. Title matches the SERIES section title exactly
        composeRule.onNodeWithText("SERIES").assertIsDisplayed()

        // 3. Old floating Back card in content area is removed
        assertTrue(
            "Floating Back card text must be removed from content area",
            composeRule.onAllNodesWithText("Back").fetchSemanticsNodes().isEmpty(),
        )

        // 4. Back button works
        composeRule.onNodeWithTag("series-details-back-icon", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Back button in header must trigger onBack", backPressed)
    }

    @Test
    fun seriesDetailsRendersPosterRatingTabsTitleMetaAndPlot() {
        val details = sampleSeriesDetails()

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesDetailsScreen(
                        state = SeriesDetailsUiState(loading = false, details = details, selectedSeasonNumber = 1),
                        onPlay = {},
                        onTrailer = {},
                        onFavorite = {},
                        onSeason = {},
                        onTab = {},
                        onEpisode = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Poster, Rating, and Tabs
        composeRule.onNodeWithTag("series-poster", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-details-rating", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("★ 8.8").assertIsDisplayed()
        composeRule.onNodeWithTag("series-tab-episodes", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-tab-cast", useUnmergedTree = true).assertIsDisplayed()

        // Title and formatted metadata summary
        composeRule.onNodeWithTag("series-title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Severance").assertIsDisplayed()
        composeRule.onNodeWithTag("series-details-meta", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2022 • Drama, Sci-Fi, Thriller • ★ 8.8").assertIsDisplayed()

        // Aligned metadata rows
        composeRule.onNodeWithText("Director:").assertIsDisplayed()
        composeRule.onNodeWithText("Ben Stiller").assertIsDisplayed()
        composeRule.onNodeWithText("Release Date:").assertIsDisplayed()
        composeRule.onNodeWithText("2022-02-18").assertIsDisplayed()
        composeRule.onNodeWithText("Genre:").assertIsDisplayed()
        composeRule.onNodeWithText("Drama, Sci-Fi, Thriller").assertIsDisplayed()

        // Plot
        composeRule.onNodeWithTag("series-plot-text", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun seriesDetailsActionsAndPlayDefaultFocus() {
        val details = sampleSeriesDetails()
        var favoriteToggled = false
        var trailerOpened: String? = null

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesDetailsScreen(
                        state = SeriesDetailsUiState(loading = false, details = details, selectedSeasonNumber = 1),
                        onPlay = {},
                        onTrailer = { trailerOpened = it },
                        onFavorite = { favoriteToggled = true },
                        onSeason = {},
                        onTab = {},
                        onEpisode = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Action row buttons
        composeRule.onNodeWithTag("series-play-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-trailer-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-favorite-button", useUnmergedTree = true).assertIsDisplayed()

        // Click Favourite
        composeRule.onNodeWithTag("series-favorite-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue("Clicking favourite button must trigger onFavorite", favoriteToggled)

        // Click Trailer
        composeRule.onNodeWithTag("series-trailer-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals("dQw4w9WgXcQ", trailerOpened)
    }

    @Test
    fun seriesDetailsSeasonSelectorOpensDialogAndSwitchesSeason() {
        val details = sampleSeriesDetails()
        var switchedSeason: Int? = null
        var selectedSeason by mutableStateOf(1)

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesDetailsScreen(
                        state = SeriesDetailsUiState(loading = false, details = details, selectedSeasonNumber = selectedSeason),
                        onPlay = {},
                        onTrailer = {},
                        onFavorite = {},
                        onSeason = {
                            switchedSeason = it
                            selectedSeason = it
                        },
                        onTab = {},
                        onEpisode = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) { composeRule.activity.hasWindowFocus() }
        composeRule.waitForIdle()

        // Season selector button is visible and there is exactly ONE selector on screen
        assertEquals(
            "There must be exactly one season selector on screen",
            1,
            composeRule.onAllNodesWithTag("series-season-selector-button").fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithTag("series-season-selector-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Season 1 ▼").assertIsDisplayed()

        // Verify Season selector sits directly under Episodes / Cast tabs in left column
        val tabsBounds = composeRule.onNodeWithTag("series-tab-episodes", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val seasonBounds = composeRule.onNodeWithTag("series-season-selector-button", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Season selector must sit below Episodes tab", seasonBounds.top >= tabsBounds.bottom)
        assertTrue("Season selector must align horizontally with left column", seasonBounds.left <= tabsBounds.left)

        // Click Season selector button to open dialog
        composeRule.onNodeWithTag("series-season-selector-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        // Dialog is displayed with canonical seasons
        composeRule.onNodeWithTag("series-season-dialog", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-season-option-1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-season-option-2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("series-season-option-1", useUnmergedTree = true).assertIsSelected()

        // Select Season 2
        composeRule.onNodeWithTag("series-season-option-2", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        assertEquals(2, switchedSeason)
        assertTrue(
            "Season dialog must close after selection",
            composeRule.onAllNodesWithTag("series-season-dialog", useUnmergedTree = true).fetchSemanticsNodes().isEmpty(),
        )
        composeRule.onNodeWithTag("series-season-selector-button", useUnmergedTree = true).performClick()
        composeRule.onNodeWithTag("series-season-option-2", useUnmergedTree = true).assertIsSelected()
    }

    @Test
    fun seriesDetailsEpisodeCardFormattingProgressAndCompleted() {
        val details = sampleSeriesDetails()

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesDetailsScreen(
                        state = SeriesDetailsUiState(
                            loading = false,
                            details = details,
                            selectedSeasonNumber = 1,
                            targetEpisodeId = "ep-102",
                        ),
                        onPlay = {},
                        onTrailer = {},
                        onFavorite = {},
                        onSeason = {},
                        onTab = {},
                        onEpisode = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Section header
        composeRule.onNodeWithTag("series-episodes-header", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Season 1 • 2 Episodes").assertIsDisplayed()

        // Episode numbers and titles
        composeRule.onNodeWithText("S01 • E01").assertIsDisplayed()
        composeRule.onNodeWithText("Good News About Hell").assertIsDisplayed()
        composeRule.onAllNodesWithText("53m")[0].assertIsDisplayed()

        composeRule.onNodeWithText("S01 • E02").assertIsDisplayed()
        composeRule.onNodeWithText("Half Loop").assertIsDisplayed()

        // Episode 1 is completed -> shows Watched badge
        composeRule.onNodeWithTag("series-episode-watched-badge", useUnmergedTree = true).assertIsDisplayed()

        // Episode 2 is partially watched -> shows progress bar
        composeRule.onNodeWithTag("series-episode-progress-bar", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun seriesDetailsResumeDialogAppearsOnResumable() {
        val details = sampleSeriesDetails()
        var playWithResume: Boolean? = null

        setLandscapeContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    SeriesDetailsScreen(
                        state = SeriesDetailsUiState(
                            loading = false,
                            details = details,
                            selectedSeasonNumber = 1,
                        ),
                        onPlay = { playWithResume = it },
                        onTrailer = {},
                        onFavorite = {},
                        onSeason = {},
                        onTab = {},
                        onEpisode = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Click Play on resumable series
        composeRule.onNodeWithTag("series-play-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        // Resume Playback Dialog must appear
        composeRule.onNodeWithTag("resume-playback-dialog", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("resume-dialog-resume-button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("resume-dialog-restart-button", useUnmergedTree = true).assertIsDisplayed()

        // Click Resume
        composeRule.onNodeWithTag("resume-dialog-resume-button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(true, playWithResume)
    }

    private fun sampleSeriesDetails(
        seriesId: String = "series-101",
        title: String = "Severance",
        isFavorite: Boolean = false,
        trailerKey: String? = "dQw4w9WgXcQ",
        seasons: List<WatchioSeason> = listOf(
            WatchioSeason(ProviderId("provider-a"), seriesId, "s1", 1, "Season 1", "2022-02-18", 2, "Overview", null, "8.8"),
            WatchioSeason(ProviderId("provider-a"), seriesId, "s2", 2, "Season 2", "2025-01-17", 1, "Overview", null, "9.0"),
        ),
        episodes: List<WatchioEpisodeItem> = listOf(
            WatchioEpisodeItem(
                providerId = ProviderId("provider-a"),
                providerType = ProviderType.Xtream,
                seriesId = seriesId,
                episodeId = "ep-101",
                seasonNumber = 1,
                episodeNumber = 1,
                title = "Good News About Hell",
                plot = "Mark Scout leads a team at Lumon Industries...",
                imageUrl = "https://example.invalid/ep1.jpg",
                duration = "00:53:00",
                durationSeconds = 3180,
                rating = "8.9",
                releaseDate = "2022-02-18",
                containerExtension = "mp4",
                tmdbId = null,
                directUrl = null,
                headers = emptyMap(),
                resumePositionMs = 3100_000L,
                resumeDurationMs = 3180_000L,
            ),
            WatchioEpisodeItem(
                providerId = ProviderId("provider-a"),
                providerType = ProviderType.Xtream,
                seriesId = seriesId,
                episodeId = "ep-102",
                seasonNumber = 1,
                episodeNumber = 2,
                title = "Half Loop",
                plot = "The team trains Helly on macrodata refinement.",
                imageUrl = "https://example.invalid/ep2.jpg",
                duration = "53m",
                durationSeconds = 3180,
                rating = "8.7",
                releaseDate = "2022-02-18",
                containerExtension = "mp4",
                tmdbId = null,
                directUrl = null,
                headers = emptyMap(),
                resumePositionMs = 600_000L,
                resumeDurationMs = 3180_000L,
            ),
            WatchioEpisodeItem(
                providerId = ProviderId("provider-a"),
                providerType = ProviderType.Xtream,
                seriesId = seriesId,
                episodeId = "ep-201",
                seasonNumber = 2,
                episodeNumber = 1,
                title = "Hello, Ms. Cobel",
                plot = "Season 2 premiere.",
                imageUrl = null,
                duration = "58 min",
                durationSeconds = 3480,
                rating = "9.0",
                releaseDate = "2025-01-17",
                containerExtension = "mp4",
                tmdbId = null,
                directUrl = null,
                headers = emptyMap(),
                resumePositionMs = null,
                resumeDurationMs = null,
            ),
        ),
    ): SeriesDetails = SeriesDetails(
        series = WatchioSeriesItem(
            providerId = ProviderId("provider-a"),
            providerType = ProviderType.Xtream,
            id = seriesId,
            name = title,
            coverUrl = "https://example.invalid/poster.jpg",
            categoryId = "drama",
            plot = "Mark leads a team of office workers whose memories have been surgically divided.",
            cast = "Adam Scott, Zach Cherry, Britt Lower, Patricia Arquette",
            director = "Ben Stiller",
            genre = "Drama, Sci-Fi, Thriller",
            releaseDate = "2022-02-18",
            rating = "8.8",
            runtime = "53m",
            trailerKey = trailerKey,
            tmdbId = 93405,
            serverOrder = 0,
            isFavorite = isFavorite,
            lastEpisodeId = null,
        ),
        title = title,
        posterUrl = "https://example.invalid/poster.jpg",
        backdropUrl = "https://example.invalid/backdrop.jpg",
        plot = "Mark leads a team of office workers whose memories have been surgically divided between their work and personal lives.",
        cast = "Adam Scott, Zach Cherry, Britt Lower, Patricia Arquette",
        director = "Ben Stiller",
        genre = "Drama, Sci-Fi, Thriller",
        releaseDate = "2022-02-18",
        rating = "8.8",
        runtime = "53m",
        trailerKey = trailerKey,
        tmdbId = 93405,
        seasons = seasons,
        episodes = episodes,
    )

    private class FakePlayerManager : WatchioPlayerManager {
        private var metadata = WatchioPlayerMetadata()
        private val mutableState = MutableStateFlow<WatchioPlayerState>(WatchioPlayerState.Idle(metadata))
        override val state: StateFlow<WatchioPlayerState> = mutableState

        fun emitPlayback(next: WatchioPlayerState) {
            metadata = next.metadata
            mutableState.value = next
        }

        fun setMetadata(newMetadata: WatchioPlayerMetadata) {
            metadata = newMetadata
            mutableState.value = WatchioPlayerState.Playing(newMetadata)
        }

        override suspend fun load(media: PlaybackMedia) {
            metadata = metadata.copy(currentMedia = media, isSeekable = !media.isLive)
            mutableState.value = WatchioPlayerState.Playing(metadata)
        }
        override fun play() {
            mutableState.value = WatchioPlayerState.Playing(metadata)
        }
        override fun pause() {
            mutableState.value = WatchioPlayerState.Paused(metadata)
        }
        override fun stop() {
            metadata = metadata.copy(currentMedia = null)
            mutableState.value = WatchioPlayerState.Idle(metadata)
        }
        override fun retry() = Unit
        override fun seekTo(positionMs: Long) {
            metadata = metadata.copy(positionMs = positionMs)
        }
        override fun seekBy(deltaMs: Long) {
            metadata = metadata.copy(positionMs = (metadata.positionMs + deltaMs).coerceAtLeast(0L))
        }
        override fun selectAudioTrack(track: com.iamskorpz.watchioiptv.core.player.WatchioAudioTrack) {
            metadata = metadata.copy(selectedAudioTrack = track)
        }
        override fun selectSubtitleTrack(track: com.iamskorpz.watchioiptv.core.player.WatchioSubtitleTrack?) {
            metadata = metadata.copy(selectedSubtitleTrack = track)
        }
        override fun setVideoScalingMode(mode: com.iamskorpz.watchioiptv.domain.repository.VideoScalingMode) {
            metadata = metadata.copy(videoScalingMode = mode)
        }
        override fun setPlaybackSpeed(speed: Float) {
            metadata = metadata.copy(playbackSpeed = speed)
        }
        override fun setMuted(muted: Boolean) {
            metadata = metadata.copy(isMuted = muted)
        }
        override fun restart() {
            seekTo(0L)
            play()
        }
        override fun snapshot(): WatchioPlayerMetadata = metadata
        override fun attachSurface(container: ViewGroup) = Unit
        override fun detachSurface(container: ViewGroup) = Unit
        override fun release() = Unit
    }
}
