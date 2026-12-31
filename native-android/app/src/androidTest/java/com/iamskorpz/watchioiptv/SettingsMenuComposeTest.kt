package com.iamskorpz.watchioiptv

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.semantics.getOrNull
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.domain.model.InputMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsMenuComposeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun settingsRootShowsRequestedCategoryMenu() {
        openSettingsOrSkip()
        if (composeRule.onAllNodesWithTag("settings-root").fetchSemanticsNodes().isEmpty()) return

        composeRule.onNodeWithText("SETTINGS").assertIsDisplayed()
        composeRule.onNodeWithTag("settings-back-icon").assertIsDisplayed()
        composeRule.onNodeWithTag("settings-branding").assertIsDisplayed()
        composeRule.onNodeWithTag("settings-clock").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("settings-back").fetchSemanticsNodes().isEmpty())
        openGroup("accounts")
        composeRule.onNodeWithTag("settings-provider-management").assertHasClickAction()
        composeRule.onNodeWithText("Provider Management").assertIsDisplayed()
        composeRule.onNodeWithText("Account Information").assertIsDisplayed()
        scrollSettingsCard("settings-quick-login")
        leaveGroup("accounts")
        openGroup("playback")
        composeRule.onNodeWithText("Player Settings").assertIsDisplayed()
        leaveGroup("playback")
        openGroup("content")
        composeRule.onNodeWithText("EPG Settings").assertIsDisplayed()
        scrollSettingsCard("settings-football-data")
        leaveGroup("content")
        scrollSettingsCard("settings-parental-controls")
        openGroup("playback")
        scrollSettingsCard("settings-stream-format")
        leaveGroup("playback")
        openGroup("preferences")
        scrollSettingsCard("settings-input-mode")
        scrollSettingsCard("settings-appearance")
        leaveGroup("preferences")
        openGroup("system")
        scrollSettingsCard("settings-backup-restore")
        scrollSettingsCard("settings-check-updates")
        scrollSettingsCard("settings-integrations")
        composeRule.onNodeWithTag("settings-integrations").performClick()
        scrollSettingsCard("integration-google-drive")
        composeRule.onNodeWithTag("integration-google-drive").performClick()
        composeRule.onNodeWithText("Disconnected").assertIsDisplayed()
        composeRule.onNodeWithTag("storage-device").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("storage-drive").performScrollTo().assertIsNotEnabled().assertIsNotSelected()
        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("integration-google-drive"), 5_000)
        for (service in listOf("trakt-tv", "opensubtitles")) {
            val tag = "integration-$service"
            scrollSettingsCard(tag)
            composeRule.onNodeWithTag(tag).performClick()
            composeRule.onNodeWithTag("integration-coming-soon").assertIsDisplayed()
            composeRule.onNodeWithTag("integration-back").performClick()
        }
        composeRule.onNodeWithTag("settings-back-icon").performClick()
        composeRule.onNodeWithTag("settings-integrations").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("My List")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun sportsSettingsUsesSimpleLandingAndDedicatedProviderPages() {
        openSettingsOrSkip()
        if (composeRule.onAllNodesWithTag("settings-root").fetchSemanticsNodes().isEmpty()) return
        openGroup("content")
        scrollSettingsCard("settings-football-data")
        composeRule.onNodeWithTag("settings-football-data").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("SPORTS SETTINGS"), 5_000)
        composeRule.onNodeWithTag("sports-settings-landing").assertIsDisplayed()
        composeRule.onNodeWithText("Football Data").assertIsDisplayed()
        composeRule.onNodeWithText("TV Broadcasts").assertIsDisplayed()
        composeRule.onNodeWithText("Advanced Settings").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("API key", substring = true)).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithText("Football Data").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("FOOTBALL DATA"), 5_000)
        composeRule.onNodeWithText("football-data.org").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("FOOTBALL-DATA.ORG"), 5_000)
        composeRule.onNodeWithTag("sports-football-data-key").assertIsDisplayed()
        composeRule.onNodeWithTag("sports-save-test-football-data").assertHasNoClickAction()
        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("FOOTBALL DATA"), 5_000)
        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("SPORTS SETTINGS"), 5_000)

        composeRule.onNodeWithText("Advanced Settings").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("ADVANCED SETTINGS"), 5_000)
        composeRule.onNodeWithText("Manual Channel Mappings").assertIsDisplayed()
        composeRule.onNodeWithText("Refresh & Diagnostics").assertIsDisplayed()
        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("SPORTS SETTINGS"), 5_000)
        pressBack()
        leaveGroup("content")
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun settingsCategoryRoutesReturnToRoot() {
        openSettingsOrSkip()
        if (composeRule.onAllNodesWithTag("settings-root").fetchSemanticsNodes().isEmpty()) return

        openGroup("accounts")
        composeRule.onNodeWithText("Account Information").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("ACCOUNT INFORMATION"), 5_000)
        assertSingleSettingsBack()
        composeRule.onNodeWithTag("account-information-content").assertIsDisplayed()
        composeRule.onNodeWithText("Provider Name").assertIsDisplayed()
        composeRule.onAllNodesWithText("Account Status", useUnmergedTree = true)[0].assertIsDisplayed()
        composeRule.onNodeWithText("Expiration Date", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Provider Type", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("Coming in next Settings phase.")).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasText("password")).fetchSemanticsNodes().isEmpty())
        pressBack()
        leaveGroup("accounts")

        openSettingsDestination("Player Settings", "PLAYER SETTINGS")
        openGroup("preferences")
        scrollSettingsCard("settings-general")
        composeRule.onNodeWithTag("settings-general").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("GENERAL SETTINGS"), 5_000)
        listOf("history-limit", "player-setting-auto-play-next-episode", "next-delay", "audio-language",
            "subtitle-mode", "playlist-agent", "clear-artwork").forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("PREFERENCES"), 5_000)
        scrollSettingsCard("settings-time")
        composeRule.onNodeWithTag("settings-time").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("TIME FORMAT"), 5_000)
        composeRule.onNodeWithTag("time-12").performScrollTo().assertHasClickAction()
        composeRule.onNodeWithTag("time-24").performScrollTo().assertHasClickAction()
        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("PREFERENCES"), 5_000)
        scrollSettingsCard("settings-appearance")
        composeRule.onNodeWithTag("settings-appearance").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("appearance-screen"), 5_000)
        composeRule.onNodeWithTag("appearance-back").assertIsDisplayed()
        pressBack()
        leaveGroup("preferences")

        openGroup("content")
        scrollSettingsCard("settings-epg-settings")
        composeRule.onNodeWithTag("settings-epg-settings").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("EPG SETTINGS"), 5_000)
        assertSingleSettingsBack()
        composeRule.onNodeWithText("Automatic Content Refresh").assertIsDisplayed()
        composeRule.onNodeWithTag("automatic-content-refresh").assertIsDisplayed().assert(isToggleable())
        composeRule.onNodeWithTag("epg-auto-refresh").performScrollTo().assert(isToggleable())
        pressBack()
        leaveGroup("content")

        openSettingsDestination("Parental Controls", "PARENTAL CONTROLS")
        openSettingsDestination("Stream Format", "STREAM FORMAT")
        openSettingsDestination("Input Mode", "INPUT MODE")
        openSettingsDestination("Backup & Restore", "BACKUP & RESTORE")
        openGroup("system")
        scrollSettingsCard("settings-check-updates")
        composeRule.onNodeWithTag("settings-check-updates").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("UPDATES"), 5_000)
        composeRule.onNodeWithTag("updates-back-icon").assertIsDisplayed()
        composeRule.onNodeWithText("Current Version").assertIsDisplayed()
        composeRule.onNodeWithTag("updates-check").assertIsDisplayed()
        pressBack()
        leaveGroup("system")
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun settingsBackReturnsHome() {
        openSettingsOrSkip()
        if (composeRule.onAllNodesWithTag("settings-root").fetchSemanticsNodes().isEmpty()) return

        composeRule.onNodeWithTag("settings-back-icon").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home-screen").assertIsDisplayed()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun quickLoginShowsTvPairingQr() {
        val settings = (composeRule.activity.application as WatchioNativeApplication).container.settingsRepository
        val originalMode = runBlocking { settings.inputMode.first() }
        try {
            runBlocking { settings.setInputMode(InputMode.TvRemote) }
            openSettingsOrSkip()
            if (composeRule.onAllNodesWithTag("settings-root").fetchSemanticsNodes().isEmpty()) return

            openGroup("accounts")
            composeRule.onNodeWithTag("settings-quick-login").performScrollTo().performClick()
            composeRule.waitUntilAtLeastOneExists(hasText("QUICK LOGIN"), 5_000)
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("Use Watchio on your phone to scan this code.").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("Watchio Quick Login QR code").assertIsDisplayed()
        } finally {
            runBlocking { settings.setInputMode(originalMode) }
        }
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun playerSettingsPageShowsRealControls() {
        openSettingsOrSkip()
        if (composeRule.onAllNodesWithTag("settings-root").fetchSemanticsNodes().isEmpty()) return

        openGroup("playback")
        composeRule.onNodeWithText("Player Settings").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("PLAYER SETTINGS"), 5_000)

        assertSingleSettingsBack()
        composeRule.onNodeWithTag("player-settings-content").assertIsDisplayed()
        composeRule.onNodeWithText("PLAYBACK").assertIsDisplayed()
        composeRule.onNodeWithTag("player-setting-auto-resume").assertIsDisplayed().assertIsOn()
        composeRule.onNodeWithTag("player-setting-auto-play-live-channel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("player-setting-remember-last-live-channel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("CONTROLS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("RECOVERY").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("player-setting-auto-retry-streams").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("VIDEO").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Video Scaling").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("Playback and video settings will be expanded in a later phase.")).fetchSemanticsNodes().isEmpty())

        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("PLAYBACK"), 5_000)
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun playerSettingsChoiceCardsSelectAndPersist() {
        openPlayerSettingsOrSkip()
        if (composeRule.onAllNodesWithTag("player-settings-content").fetchSemanticsNodes().isEmpty()) return

        composeRule.onNodeWithTag("player-autohide").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-autohide-3").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-autohide").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("player-autohide-3").fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true }
        composeRule.onNodeWithTag("player-autohide-3").assertIsSelected()
        composeRule.onNodeWithTag("player-autohide-5").assertIsNotSelected()
        pressBack()

        composeRule.onNodeWithTag("player-autohide").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-autohide-8").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-autohide").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("player-autohide-8").fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true }
        composeRule.onNodeWithTag("player-autohide-8").assertIsSelected()
        composeRule.onNodeWithTag("player-autohide-3").assertIsNotSelected()
        pressBack()

        composeRule.onNodeWithTag("player-retry").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-retry-1").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-retry").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("player-retry-1").fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true }
        composeRule.onNodeWithTag("player-retry-1").assertIsSelected()
        pressBack()

        composeRule.onNodeWithTag("player-retry").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-retry-3").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-retry").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("player-retry-3").fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true }
        composeRule.onNodeWithTag("player-retry-3").assertIsSelected()
        composeRule.onNodeWithTag("player-retry-1").assertIsNotSelected()
        pressBack()

        composeRule.onNodeWithTag("player-scaling").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-scaling-fill").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-scaling").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("player-scaling-fill").fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true }
        composeRule.onNodeWithTag("player-scaling-fill").assertIsSelected()
        pressBack()

        composeRule.onNodeWithTag("player-scaling").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-scaling-zoom").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-scaling").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("player-scaling-zoom").fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true }
        composeRule.onNodeWithTag("player-scaling-zoom").assertIsSelected()
        composeRule.onNodeWithTag("player-scaling-fill").assertIsNotSelected()
        pressBack()

        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("PLAYBACK"), 5_000)
        composeRule.onNodeWithText("Player Settings").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("PLAYER SETTINGS"), 5_000)

        composeRule.onNodeWithTag("player-autohide").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-autohide-8").performScrollTo().assertIsSelected()
        pressBack()
        composeRule.onNodeWithTag("player-retry").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-retry-3").performScrollTo().assertIsSelected()
        pressBack()
        composeRule.onNodeWithTag("player-scaling").performScrollTo().performClick()
        composeRule.onNodeWithTag("player-scaling-zoom").performScrollTo().assertIsSelected()
        pressBack()
    }

    @OptIn(ExperimentalTestApi::class)
    private fun openSettingsOrSkip() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodes(hasText("How will you use Watchio?")).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodes(hasText("Provider Name")).fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodes(hasText("How will you use Watchio?")).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithContentDescription("TV / REMOTE\nAndroid TV, Fire TV & Remote").performClick()
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodes(hasText("Provider Name")).fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("home-settings").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("home-settings").performClick()
            composeRule.waitUntilAtLeastOneExists(hasText("SETTINGS"), 5_000)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun openSettingsDestination(cardTitle: String, pageTitle: String) {
        val tag = when (cardTitle) {
            "Player Settings" -> "settings-player-settings"
            "Parental Controls" -> "settings-parental-controls"
            "Stream Format" -> "settings-stream-format"
            "Input Mode" -> "settings-input-mode"
            "Backup & Restore" -> "settings-backup-restore"
            else -> error("Missing settings tag for $cardTitle")
        }
        val group = when (cardTitle) {
            "Player Settings", "Stream Format" -> "playback"
            "Input Mode" -> "preferences"
            "Backup & Restore" -> "system"
            else -> null
        }
        if (group != null) openGroup(group)
        scrollSettingsCard(tag)
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitUntilAtLeastOneExists(hasText(pageTitle), 5_000)
        assertSingleSettingsBack()
        pressBack()
        if (group != null) leaveGroup(group)
        composeRule.waitUntilAtLeastOneExists(hasText("SETTINGS"), 5_000)
    }

    @OptIn(ExperimentalTestApi::class)
    private fun openPlayerSettingsOrSkip() {
        openSettingsOrSkip()
        if (composeRule.onAllNodesWithTag("settings-root").fetchSemanticsNodes().isEmpty()) return
        openGroup("playback")
        composeRule.onNodeWithText("Player Settings").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("PLAYER SETTINGS"), 5_000)
    }

    private fun assertSingleSettingsBack() {
        composeRule.onNodeWithTag("settings-back-icon").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("Back")).fetchSemanticsNodes().isEmpty())
    }

    @OptIn(ExperimentalTestApi::class)
    private fun openGroup(group: String) {
        val tag = "settings-group-$group"
        scrollSettingsCard(tag)
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitUntilAtLeastOneExists(hasText(group.uppercase()), 5_000)
    }

    @OptIn(ExperimentalTestApi::class)
    private fun leaveGroup(group: String) {
        composeRule.waitUntilAtLeastOneExists(hasText(group.uppercase()), 5_000)
        pressBack()
        composeRule.waitUntilAtLeastOneExists(hasText("SETTINGS"), 5_000)
        composeRule.onNodeWithTag("settings-group-$group").assertIsDisplayed()
    }

    private fun scrollSettingsCard(tag: String) {
        composeRule.onNodeWithTag("settings-category-grid").performScrollToNode(hasTestTag(tag))
        composeRule.onNodeWithTag(tag).assertIsDisplayed()
    }
}
