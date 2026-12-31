package com.iamskorpz.watchioiptv

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import com.iamskorpz.watchioiptv.ui.components.HeaderBranding
import com.iamskorpz.watchioiptv.ui.components.LocalHeaderBranding
import com.iamskorpz.watchioiptv.ui.components.WatchioPageHeader
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.iamskorpz.watchioiptv.ui.HomeTopBar
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import java.time.LocalDateTime
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeHeaderActionsComposeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun cachedBrandingReplacesFallbackWithoutMovingHeaderActions() {
        val logos = HeaderBranding(composeRule.activity.cacheDir, okhttp3.OkHttpClient())
        composeRule.setContent {
            CompositionLocalProvider(LocalHeaderBranding provides logos) {
                WatchioTheme {
                    Column {
                        HomeTopBar(
                            now = LocalDateTime.of(2026, 8, 30, 12, 0),
                            onSearch = {}, onSports = {}, onAnnouncements = {}, onSettings = {},
                        )
                        WatchioPageHeader(title = "MOVIES", onBack = {}, testTagPrefix = "movies")
                    }
                }
            }
        }
        composeRule.onNodeWithTag("home-brand-image").assertDoesNotExist()
        val search = composeRule.onNodeWithTag("home-search")
        val before = search.getUnclippedBoundsInRoot()
        composeRule.runOnIdle {
            logos.home.image.value = ImageBitmap(300, 100)
        }
        composeRule.onNodeWithTag("home-brand-image").assertIsDisplayed()
        composeRule.onNodeWithTag("movies-title").assertIsDisplayed()
        if (composeRule.activity.resources.configuration.screenWidthDp >= 700) {
            composeRule.onNodeWithTag("header-brand-image").assertIsDisplayed()
                .assertWidthIsEqualTo(if (composeRule.activity.resources.configuration.screenWidthDp <= 980) 108.dp else 144.dp)
                .assertHeightIsEqualTo(48.dp)
        }
        assertTrue(search.getUnclippedBoundsInRoot() == before)
    }

    @Test
    fun tvHeaderActionsAreIconOnlyAccessibleFocusableEvenAndInteractive() {
        var searchClicked = false
        var sportsClicked = false
        var announcementsClicked = false
        var settingsClicked = false

        composeRule.runOnUiThread {
            composeRule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        composeRule.waitForIdle()
        composeRule.setContent {
            WatchioTheme {
                Box(Modifier.fillMaxSize()) {
                    HomeTopBar(
                        now = LocalDateTime.of(2026, 8, 30, 12, 0),
                        onSearch = { searchClicked = true },
                        onSports = { sportsClicked = true },
                        onAnnouncements = { announcementsClicked = true },
                        onSettings = { settingsClicked = true },
                        announcementUnreadCount = 12,
                    )
                }
            }
        }

        val actions = listOf(
            "Search" to "home-search",
            "Sports" to "home-action-sports",
            "Notifications, 12 unread notifications" to "home-notifications",
            "Settings" to "home-settings",
        )
        val leftEdges = actions.map { (label, tag) ->
            composeRule.onNodeWithContentDescription(label).assertIsDisplayed()
            assertTrue(
                "$label must not render visible header text",
                composeRule.onAllNodesWithText(label, useUnmergedTree = true).fetchSemanticsNodes().isEmpty(),
            )
            val bounds = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            val pixels = with(composeRule.density) { 52.dp.roundToPx() }
            val size = composeRule.onNodeWithTag(tag).fetchSemanticsNode().size
            assertTrue("$tag width must remain 52dp", size.width == pixels)
            assertTrue("$tag height must remain 52dp", size.height == pixels)
            val semantics = composeRule.onNodeWithTag(tag).fetchSemanticsNode().config
            assertTrue("$tag must remain focusable", semantics.contains(SemanticsProperties.Focused))
            assertTrue("$tag must expose RequestFocus", semantics.contains(SemanticsActions.RequestFocus))
            composeRule.onNodeWithTag(tag).performClick()
            bounds.left
        }
        assertTrue(searchClicked && sportsClicked && announcementsClicked && settingsClicked)
        assertTrue("header actions must preserve left-to-right DPAD order", leftEdges == leftEdges.sorted())
        composeRule.onNodeWithTag("home-announcements-badge").assertIsDisplayed()
        composeRule.onNodeWithText("9+").assertIsDisplayed()
    }

    @Test
    fun zeroUnreadNotificationsHidesBadge() {
        composeRule.setContent {
            WatchioTheme {
                HomeTopBar(
                    now = LocalDateTime.of(2026, 8, 30, 12, 0),
                    onSearch = {}, onSports = {}, onAnnouncements = {}, onSettings = {},
                    announcementUnreadCount = 0,
                )
            }
        }
        composeRule.onNodeWithTag("home-notifications").assertIsDisplayed()
        composeRule.onNodeWithTag("home-announcements-badge").assertDoesNotExist()
    }

    @Test
    fun activeServerLabelShowsSafeIdentityWithoutRawUrl() {
        composeRule.setContent {
            WatchioTheme {
                HomeTopBar(
                    now = LocalDateTime.of(2026, 9, 13, 12, 0),
                    activeServerLabel = "MediaTitans",
                    onSearch = {},
                    onSports = {},
                    onAnnouncements = {},
                    onSettings = {},
                )
            }
        }

        composeRule.onNodeWithTag("active-server-indicator").assertIsDisplayed()
        composeRule.onNodeWithText("MediaTitans").assertIsDisplayed()
        composeRule.onNodeWithText("Connected").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("http://mediatitans.live:8880", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun offlineServerShowsInactiveWithoutRawUrl() {
        composeRule.setContent {
            WatchioTheme {
                HomeTopBar(
                    now = LocalDateTime.of(2026, 9, 13, 12, 0),
                    activeServerLabel = "AW999",
                    activeServerOnline = false,
                    onSearch = {},
                    onSports = {},
                    onAnnouncements = {},
                    onSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("Connection issue").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("http://aw999.test:8880", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }
}
