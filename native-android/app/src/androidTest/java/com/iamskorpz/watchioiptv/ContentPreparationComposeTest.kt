package com.iamskorpz.watchioiptv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.onNodeWithTag
import com.iamskorpz.watchioiptv.ui.components.HeaderBranding
import com.iamskorpz.watchioiptv.ui.components.LocalHeaderBranding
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
        val logos = HeaderBranding(compose.activity.cacheDir, okhttp3.OkHttpClient())
        compose.setContent {
            CompositionLocalProvider(LocalHeaderBranding provides logos) {
                WatchioTheme {
                    ContentPreparationScreen(Preparation("Movies", 1, listOf(31, 8, 4)), {})
                }
            }
        }
        compose.onNodeWithText("Watchio").assertIsDisplayed()
        compose.runOnIdle { logos.home.image.value = ImageBitmap(300, 100) }
        compose.onNodeWithTag("home-brand-image").assertIsDisplayed()
        compose.onNodeWithText("Watchio").assertDoesNotExist()
        compose.onNodeWithText("Preparing your content").assertIsDisplayed()
        compose.onNodeWithText("Movies  8", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Use cached content").assertDoesNotExist()
    }

    @Test fun cachedUpgradeAndDueRefreshNeverShowRecoveryControlsDuringProgress() {
        val state = androidx.compose.runtime.mutableStateOf(Preparation("Movies", 1, cached = true))
        compose.setContent {
            WatchioTheme { ContentPreparationScreen(state.value, {}) }
        }
        for (due in listOf(false, true)) {
            compose.runOnIdle { state.value = state.value.copy(dueOnly = due) }
            compose.onNodeWithText(if (due) "Updating content" else "Preparing your content").assertIsDisplayed()
            for (label in listOf("Use cached content", "Retry", "Downloads", "Provider Management", "Still updating")) {
                compose.onNodeWithText(label, substring = true).assertDoesNotExist()
            }
        }
    }

    @Test fun failedUpdateAndGuideOfferOnlyRetry() {
        val clicks = mutableListOf<String>()
        val guide = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            WatchioTheme {
                ContentPreparationScreen(
                    Preparation("TV Guide", 3, failed = true, cached = true, guideUnavailable = guide.value),
                    { clicks.add("retry") },
                )
            }
        }
        for (guideFailed in listOf(false, true)) {
            compose.runOnIdle { guide.value = guideFailed }
            for (label in listOf("Continue", "Use cached content", "Downloads", "Provider Management")) {
                compose.onNodeWithText(label).assertDoesNotExist()
            }
            compose.onNodeWithText("Retry").performScrollTo().performClick()
        }
        compose.runOnIdle { assertEquals(listOf("retry", "retry"), clicks) }
    }
}
