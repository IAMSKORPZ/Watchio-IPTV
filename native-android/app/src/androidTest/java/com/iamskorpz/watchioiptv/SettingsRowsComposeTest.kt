package com.iamskorpz.watchioiptv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.iamskorpz.watchioiptv.feature.settings.SettingsUiState
import com.iamskorpz.watchioiptv.ui.EpgSettingsContent
import com.iamskorpz.watchioiptv.ui.StreamFormatSettingsContent
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import org.junit.Rule
import org.junit.Test

class SettingsRowsComposeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allLiveFormatsVisibleAndRemoteFocusAloneDoesNotSelect() {
        val state = mutableStateOf(SettingsUiState())
        compose.setContent {
            WatchioTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    StreamFormatSettingsContent(state.value) { state.value = state.value.copy(streamFormat = it) }
                }
            }
        }
        val auto = compose.onNodeWithTag("stream-format-Auto")
        val ts = compose.onNodeWithTag("stream-format-Ts")
        val hls = compose.onNodeWithTag("stream-format-Hls")
        auto.assertIsSelected().performSemanticsAction(SemanticsActions.RequestFocus)
        auto.performKeyInput { pressKey(Key.DirectionDown) }
        ts.assertIsFocused().assertIsNotSelected().performKeyInput { pressKey(Key.DirectionCenter) }
        ts.assertIsSelected()
        hls.performScrollTo().performClick().assertIsSelected()
        auto.performScrollTo().performClick().assertIsSelected()
    }

    @Test fun guideSwitchesAreIndependentAndRemoteCanOpenTheCurrentValue() {
        val state = mutableStateOf(SettingsUiState())
        val preset = mutableStateOf(WatchioBuiltInThemes.Light)
        compose.setContent {
            WatchioTheme(appearance = preset.value) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    EpgSettingsContent(state.value,
                        onAutomaticContentRefresh = { state.value = state.value.copy(automaticContentRefreshEnabled = it) },
                        onEpgAutoRefresh = { state.value = state.value.copy(epgAutoRefreshEnabled = it) },
                        onEpgRefreshInterval = { state.value = state.value.copy(epgRefreshInterval = it) },
                        onRefreshEpgNow = {},
                    )
                }
            }
        }
        val catalogue = compose.onNodeWithTag("automatic-content-refresh")
        val guide = compose.onNodeWithTag("epg-auto-refresh")
        catalogue.assertIsOn().performClick().assertIsOff()
        guide.assertIsOn().performScrollTo().performSemanticsAction(SemanticsActions.RequestFocus)
        guide.assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }.assertIsOff()
        catalogue.assertIsOff()
        compose.runOnIdle { preset.value = WatchioBuiltInThemes.PurpleNeon }
        guide.performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("epg-interval").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.onNodeWithTag("epg-interval-${state.value.epgRefreshInterval.name}").assertIsSelected().assertIsFocused()
    }
}
