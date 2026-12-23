package com.iamskorpz.watchioiptv

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.iamskorpz.watchioiptv.data.refresh.Preparation
import com.iamskorpz.watchioiptv.ui.ContentPreparationScreen
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ContentPreparationComposeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun preparingShowsCountsWithoutOfferingCachedBypass() {
        compose.setContent {
            WatchioTheme {
                ContentPreparationScreen(Preparation("Movies", 1, listOf(31, 8, 4)), {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Preparing your content").assertIsDisplayed()
        compose.onNodeWithText("Movies  8", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Use cached content").assertDoesNotExist()
    }

    @Test fun failedUpdateOffersRetryCacheAndOfflineAccess() {
        val clicks = mutableListOf<String>()
        compose.setContent {
            WatchioTheme {
                ContentPreparationScreen(
                    Preparation("TV Guide", 3, failed = true, cached = true),
                    { clicks.add("retry") }, { clicks.add("cache") }, { clicks.add("offline") }, { clicks.add("providers") },
                )
            }
        }
        for (label in listOf("Retry", "Use cached content", "Downloads", "Provider Management")) {
            compose.onNodeWithText(label).performScrollTo().performClick()
        }
        compose.runOnIdle { assertEquals(listOf("retry", "cache", "offline", "providers"), clicks) }
    }
}
