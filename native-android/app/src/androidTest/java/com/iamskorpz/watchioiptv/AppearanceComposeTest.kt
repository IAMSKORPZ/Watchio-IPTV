package com.iamskorpz.watchioiptv

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.ui.theme.WatchioAppearanceLibrary
import androidx.compose.ui.test.assertIsSelected
import com.iamskorpz.watchioiptv.feature.settings.AppearanceScreen
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import com.iamskorpz.watchioiptv.ui.theme.WatchioThemeDefinition
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioColors
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioComponentSizes
import com.iamskorpz.watchioiptv.ui.theme.toAppearanceLong
import com.iamskorpz.watchioiptv.ui.components.WatchioButton
import com.iamskorpz.watchioiptv.ui.components.WatchioCard
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppearanceComposeTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun startupWaitsForSavedAppearanceThenTracksChanges() {
        val source = kotlinx.coroutines.flow.MutableSharedFlow<WatchioThemeDefinition>(replay = 1)
        composeRule.setContent {
            val preset = com.iamskorpz.watchioiptv.ui.loadedAppearance(source)
            if (preset != null) WatchioTheme(appearance = preset) {
                androidx.compose.material3.Text(preset.id, modifier = androidx.compose.ui.Modifier.testTag("loaded-theme"))
            }
        }
        composeRule.onNodeWithTag("loaded-theme").assertDoesNotExist()
        for (preset in listOf(WatchioBuiltInThemes.Light, WatchioBuiltInThemes.NewYearsEve)) {
            composeRule.runOnIdle { check(source.tryEmit(preset)) }
            composeRule.onNodeWithText(preset.id).assertIsDisplayed()
        }
    }

    @Test fun singleClickSelectsPresetAndRetainsLegacyTheme() {
        val custom = WatchioThemeDefinition.WatchioDefault.duplicate("Saved")
        val library = mutableStateOf(WatchioAppearanceLibrary(activeThemeId = custom.id, themes = listOf(custom)))
        composeRule.setContent {
            WatchioTheme {
                AppearanceScreen(library.value, {}, { library.value = library.value.copy(activeThemeId = it) })
            }
        }
        composeRule.onNodeWithTag("appearance-preset-builtin-midnight").performClick().assertIsSelected()
        val celebration = "appearance-preset-builtin-new-years-eve"
        composeRule.onNodeWithTag("appearance-gallery").performScrollToNode(hasTestTag(celebration))
        composeRule.onNodeWithTag(celebration).assertIsDisplayed().performClick().assertIsSelected()
        val saved = "appearance-preset-${custom.id}"
        composeRule.onNodeWithTag("appearance-gallery").performScrollToNode(hasTestTag(saved))
        composeRule.onNodeWithTag(saved).performClick().assertIsSelected()
    }

    @Test fun remoteFocusDoesNotApplyUntilOk() {
        val library = mutableStateOf(WatchioAppearanceLibrary.Default)
        lateinit var input: androidx.compose.ui.input.InputModeManager
        composeRule.setContent {
            input = androidx.compose.ui.platform.LocalInputModeManager.current
            WatchioTheme {
                AppearanceScreen(library.value, {}, { library.value = library.value.copy(activeThemeId = it) })
            }
        }
        composeRule.runOnIdle { assertTrue(input.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)) }
        val tile = composeRule.onNodeWithTag("appearance-preset-builtin-midnight")
        tile.performSemanticsAction(SemanticsActions.RequestFocus).assertIsFocused()
        composeRule.runOnIdle { assertTrue(library.value == WatchioAppearanceLibrary.Default) }
        tile.performKeyInput { pressKey(Key.DirectionCenter) }.assertIsSelected().assertIsFocused()
    }

    @Test fun realSharedComponentsReceiveLightAmoledAndOceanTokens() {
        val presetState = mutableStateOf(WatchioBuiltInThemes.Light)
        var observedBackground = 0L
        var observedCard = 0L
        var observedButton = 0L
        var observedCardWidth = 0f
        composeRule.setContent {
            WatchioTheme(appearance = presetState.value) {
                val colors = LocalWatchioColors.current
                observedBackground = colors.surfaceBase.toAppearanceLong()
                observedCard = colors.cardSurface.toAppearanceLong()
                observedButton = colors.buttonSurface.toAppearanceLong()
                observedCardWidth = LocalWatchioComponentSizes.current.cardMinWidth.value
                androidx.compose.foundation.layout.Column {
                    WatchioCard(modifier = androidx.compose.ui.Modifier.testTag("phase2-real-card"), onClick = {}) { }
                    WatchioButton("Action", onClick = {}, modifier = androidx.compose.ui.Modifier.testTag("phase2-real-button"))
                }
            }
        }
        composeRule.onNodeWithTag("phase2-real-card").assertIsDisplayed()
        composeRule.onNodeWithTag("phase2-real-button").assertIsDisplayed()

        listOf(WatchioBuiltInThemes.Light, WatchioBuiltInThemes.AmoledBlack, WatchioBuiltInThemes.Ocean).forEach { preset ->
            composeRule.runOnIdle { presetState.value = preset }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("phase2-real-card").assertIsDisplayed()
            composeRule.onNodeWithTag("phase2-real-button").assertIsDisplayed()
            composeRule.runOnIdle {
                assertTrue(observedBackground == preset.colors.appBackground)
                assertTrue(observedCard == preset.colors.cardBackground)
                assertTrue(observedButton == preset.colors.buttonBackground)
                assertTrue(observedCardWidth > 0f)
            }
        }
    }

}
