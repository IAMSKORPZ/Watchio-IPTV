package com.iamskorpz.watchioiptv

import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.ImageBitmap
import com.iamskorpz.watchioiptv.ui.components.HeaderBranding
import com.iamskorpz.watchioiptv.ui.components.LocalHeaderBranding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.feature.provider.XtreamProviderFormState
import com.iamskorpz.watchioiptv.ui.XtreamProviderScreen
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProviderFormComposeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun loginUsesHomeImageWhenAvailable() {
        val logos = HeaderBranding(composeRule.activity.cacheDir, okhttp3.OkHttpClient())
        composeRule.activity.setContent {
            CompositionLocalProvider(LocalHeaderBranding provides logos) {
                WatchioTheme {
                    XtreamProviderScreen(
                        state = XtreamProviderFormState(),
                        onProviderName = {}, onUsername = {}, onPassword = {}, onConnect = {}, onQuickLogin = {}, onBack = {},
                    )
                }
            }
        }
        composeRule.onNodeWithText("WATCHIO").assertIsDisplayed()
        composeRule.runOnIdle { logos.home.image.value = ImageBitmap(300, 100) }
        composeRule.onNodeWithTag("home-brand-image").assertIsDisplayed()
        composeRule.onNodeWithText("WATCHIO").assertDoesNotExist()
        composeRule.onNodeWithText("Add Your Provider").assertIsDisplayed()
    }

    @Test
    fun loginDescendersFitWhenFocusedAndUnfocusedAtLargerFontScales() {
        val value = "gjpqy".repeat(24)
        var scale by mutableStateOf(1f)
        composeRule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                WatchioTheme {
                    XtreamProviderScreen(
                        state = XtreamProviderFormState(providerName = "Fixture", username = value, password = "fixture"),
                        onProviderName = {}, onUsername = {}, onPassword = {}, onConnect = {}, onQuickLogin = {}, onBack = {},
                    )
                }
            }
        }
        val username = composeRule.onNodeWithTag("xtream-username")
        for (fontScale in listOf(1f, 1.5f, 2f)) {
            composeRule.runOnIdle { scale = fontScale }
            for (target in listOf("xtream-username", "xtream-password")) {
                composeRule.onNodeWithTag(target).performSemanticsAction(SemanticsActions.RequestFocus) { it() }
                composeRule.onNodeWithTag(target).assertIsFocused()
                username.assertTextContains(value)
                val field = username.fetchSemanticsNode()
                val density = field.layoutInfo.density
                val minimumPx = with(density) { 68.dp.roundToPx() }
                val heightPx = field.size.height
                assertTrue(
                    "Username height ${heightPx}px, minimum ${minimumPx}px, density ${density.density}, scale $fontScale, focus $target",
                    heightPx >= minimumPx,
                )
                val layouts = mutableListOf<TextLayoutResult>()
                username.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val text = layouts.single { it.layoutInput.text.text == value }
                assertEquals(1, text.lineCount)
                assertTrue("Clipped at scale $fontScale, focus $target", !text.didOverflowHeight && text.getLineBottom(0) <= text.size.height)
            }
        }
    }

    @Test
    fun xtreamTvDpadTraversalAndSingleConnectActivation() {
        var submissions = 0
        composeRule.activity.setContent {
            WatchioTheme {
                XtreamProviderScreen(
                    state = XtreamProviderFormState(providerName = "Test", username = "User", password = "Password"),
                    onProviderName = {},
                    onUsername = {},
                    onPassword = {},
                    onConnect = { submissions++ },
                    onQuickLogin = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("xtream-provider-name").assertIsFocused()
        composeRule.onNodeWithTag("xtream-provider-name").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("xtream-username").assertIsFocused()
        composeRule.onNodeWithTag("xtream-username").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("xtream-password").assertIsFocused()
        composeRule.onNodeWithTag("xtream-password").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitUntil(2_000) {
            composeRule.onAllNodes(hasContentDescription("SIGN IN")).fetchSemanticsNodes().singleOrNull()?.config
                ?.let { it[androidx.compose.ui.semantics.SemanticsProperties.Focused] } == true
        }
        composeRule.onNodeWithContentDescription("SIGN IN").assertIsFocused()

        composeRule.onAllNodesWithTag("xtream-dns-login").assertCountEquals(0)

        composeRule.onNodeWithContentDescription("SIGN IN").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("QUICK LOGIN").assertIsFocused()
        composeRule.onNodeWithContentDescription("QUICK LOGIN").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("Cancel").assertIsFocused()
        composeRule.onNodeWithContentDescription("Cancel").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithContentDescription("QUICK LOGIN").assertIsFocused()
        composeRule.onNodeWithContentDescription("QUICK LOGIN").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithContentDescription("SIGN IN").assertIsFocused()

        composeRule.onNodeWithContentDescription("SIGN IN").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("xtream-password").assertIsFocused()
        composeRule.onNodeWithTag("xtream-password").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("xtream-username").assertIsFocused()
        composeRule.onNodeWithTag("xtream-username").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("xtream-provider-name").assertIsFocused()

        composeRule.onNodeWithTag("xtream-provider-name").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("xtream-username").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("xtream-password").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("SIGN IN").performKeyInput { pressKey(Key.Enter) }
        composeRule.runOnIdle { assertEquals(1, submissions) }
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun xtreamLandscapeFormLowerControlsAreReachable() {
        composeRule.activity.setContent {
            WatchioTheme {
                XtreamProviderScreen(
                    state = XtreamProviderFormState(providerName = "Living Room", username = "User", password = "Password"),
                    onProviderName = {}, onUsername = {}, onPassword = {}, onConnect = {}, onQuickLogin = {}, onBack = {},
                )
            }
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Password"))
        composeRule.onNodeWithText("Password").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("SIGN IN"))
        composeRule.onNodeWithText("SIGN IN").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Cancel"))
        composeRule.onNodeWithContentDescription("Cancel").assertIsDisplayed()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun xtreamLoginFieldsAcceptTextAndKeepValuesAfterFocusChanges() {
        var state by mutableStateOf(XtreamProviderFormState())
        composeRule.activity.setContent {
            WatchioTheme {
                XtreamProviderScreen(
                    state = state,
                    onProviderName = { state = state.copy(providerName = it) },
                    onUsername = { state = state.copy(username = it) },
                    onPassword = { state = state.copy(password = it) },
                    onConnect = {}, onQuickLogin = {}, onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("xtream-provider-name").performTextInput("Test IPTV")
        composeRule.onNodeWithTag("xtream-provider-name").assertTextContains("Test IPTV")
        composeRule.onAllNodesWithTag("xtream-server-url").assertCountEquals(0)
        composeRule.onNodeWithTag("xtream-username").performTextInput("testuser")
        composeRule.onNodeWithTag("xtream-username").assertTextContains("testuser")
        composeRule.onNodeWithTag("xtream-password").performTextInput("testpass")

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("SIGN IN"))
        composeRule.onNodeWithText("SIGN IN").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Test IPTV"))
        composeRule.onNodeWithTag("xtream-provider-name").assertTextContains("Test IPTV")
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("testuser"))
        composeRule.onNodeWithTag("xtream-username").assertTextContains("testuser")
    }

    @Test
    fun xtreamFormHasCompactFieldsAllActionsAndNoUrl() {
        composeRule.activity.setContent {
            WatchioTheme {
                XtreamProviderScreen(
                    state = XtreamProviderFormState(providerName = "Living Room", username = "User", password = "secret"),
                    onProviderName = {}, onUsername = {}, onPassword = {}, onConnect = {}, onQuickLogin = {}, onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Provider Name").assertIsDisplayed()
        composeRule.onNodeWithText("Username").assertIsDisplayed()
        composeRule.onNodeWithText("Password").assertIsDisplayed()
        assertTrue(
            "password field must remain masked",
            composeRule.onNodeWithTag("xtream-password").fetchSemanticsNode().config
                .contains(androidx.compose.ui.semantics.SemanticsProperties.Password),
        )
        composeRule.onNodeWithText("SIGN IN").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("QUICK LOGIN"))
        composeRule.onNodeWithText("QUICK LOGIN").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Cancel"))
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onAllNodesWithTag("xtream-server-url").assertCountEquals(0)
        assertTrue(composeRule.onAllNodes(hasText("http://", substring = true)).fetchSemanticsNodes().isEmpty())
        val screenBounds = composeRule.onNodeWithTag("xtream-login-screen").getUnclippedBoundsInRoot()
        val fieldBounds = composeRule.onNodeWithTag("xtream-provider-name").getUnclippedBoundsInRoot()
        assertTrue("field must remain narrower than screen", fieldBounds.right - fieldBounds.left < screenBounds.right - screenBounds.left)
        assertEquals(56f, (fieldBounds.bottom - fieldBounds.top).value, 1f)
    }

    @Test
    fun xtreamBackDismissesImeBeforeNavigatingAndRestoresDpadFocus() {
        var imeVisible by mutableStateOf(true)
        var backCount = 0
        composeRule.activity.setContent {
            WatchioTheme {
                XtreamProviderScreen(
                    state = XtreamProviderFormState(providerName = "Test", username = "User", password = "Password"),
                    onProviderName = {}, onUsername = {}, onPassword = {}, onConnect = {}, onQuickLogin = {},
                    onBack = { backCount++ },
                    imeVisibleOverride = imeVisible,
                )
            }
        }

        composeRule.onNodeWithTag("xtream-password").performClick()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithTag("xtream-password").assertIsFocused()
        composeRule.runOnIdle { assertEquals(0, backCount) }

        composeRule.onNodeWithTag("xtream-password").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("xtream-username").assertIsFocused()
        composeRule.onNodeWithTag("xtream-username").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("xtream-provider-name").assertIsFocused()
        composeRule.runOnIdle { imeVisible = false }
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.runOnIdle { assertEquals(1, backCount) }
    }

    @Test
    fun xtreamTvBackUsesKeyboardRequestFallbackWhenImeInsetsAreUnavailable() {
        var backCount = 0
        composeRule.activity.setContent {
            WatchioTheme {
                XtreamProviderScreen(
                    state = XtreamProviderFormState(providerName = "Test", username = "User", password = "Password"),
                    onProviderName = {}, onUsername = {}, onPassword = {}, onConnect = {}, onQuickLogin = {},
                    onBack = { backCount++ },
                    imeVisibleOverride = false,
                )
            }
        }

        composeRule.onNodeWithTag("xtream-username").performSemanticsAction(SemanticsActions.RequestFocus) { requestFocus ->
            assertTrue(requestFocus())
        }
        composeRule.onNodeWithTag("xtream-username").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithTag("xtream-username").assertIsFocused()
        composeRule.runOnIdle { assertEquals(0, backCount) }

        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.runOnIdle { assertEquals(1, backCount) }
    }

    @Test
    fun passwordDoneDismissesImeAndFocusesLoginWithoutSubmitting() {
        var xtreamSubmissions = 0
        composeRule.activity.setContent {
            WatchioTheme {
                XtreamProviderScreen(
                    state = XtreamProviderFormState(providerName = "Test", username = "User", password = "Password"),
                    onProviderName = {}, onUsername = {}, onPassword = {}, onConnect = { xtreamSubmissions++ },
                    onQuickLogin = {}, onBack = {}, imeVisibleOverride = true,
                )
            }
        }

        composeRule.onNodeWithTag("xtream-password").performClick().performImeAction()
        composeRule.onNodeWithContentDescription("SIGN IN").assertIsFocused()
        composeRule.runOnIdle { assertEquals(0, xtreamSubmissions) }
    }

}
