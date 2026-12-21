package com.iamskorpz.watchioiptv

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.security.AndroidSecretStore
import com.iamskorpz.watchioiptv.feature.backup.BackupRestoreScreen
import com.iamskorpz.watchioiptv.feature.backup.BackupRestoreViewModel
import com.iamskorpz.watchioiptv.feature.backup.BackupPlatformCapabilities
import com.iamskorpz.watchioiptv.feature.backup.ManagedBackupStore
import com.iamskorpz.watchioiptv.feature.backup.WatchioBackupRepository
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class BackupRestoreComposeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val allBackupCapabilities = BackupPlatformCapabilities(
        canCreateDocument = true,
        canOpenDocument = true,
        hasDocumentsProvider = true,
    )

    @Test fun backupScreenExplainsSecureIncludedAndExcludedContent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = createViewModel(context)
        lateinit var inputModeManager: InputModeManager
        compose.setContent {
            inputModeManager = LocalInputModeManager.current
            WatchioTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BackupRestoreScreen(viewModel, platformCapabilities = allBackupCapabilities)
                }
            }
        }

        compose.onNodeWithText("Encrypted, user-controlled backup").assertIsDisplayed()
        compose.onNodeWithText("Create Backup").assertIsDisplayed()
        compose.onNodeWithText("Restore Backup").assertIsDisplayed()
        compose.onNodeWithText("Offline videos and caches are excluded.", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("backup-credentials").assertIsOff().performClick().assertIsOn()
        compose.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("backup-password").requestFocus().assertIsFocused()
        compose.onNodeWithTag("backup-password").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("backup-password-confirm").assertIsFocused()
    }

    @Test fun dpadTraversalReachesEveryPrimaryAction() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = createViewModel(context)
        lateinit var inputModeManager: InputModeManager
        compose.setContent {
            inputModeManager = LocalInputModeManager.current
            WatchioTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BackupRestoreScreen(viewModel, platformCapabilities = allBackupCapabilities)
                }
            }
        }

        compose.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("backup-password").requestFocus().assertIsFocused()
        compose.onNodeWithTag("backup-password").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("backup-password-confirm").assertIsFocused()
        compose.onNodeWithTag("backup-password-confirm").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("backup-credentials").assertIsFocused()
        compose.onNodeWithTag("backup-credentials").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("backup-create").assertIsFocused()
        val createBounds = compose.onNodeWithTag("backup-create").fetchSemanticsNode().boundsInRoot
        val restoreBounds = compose.onNodeWithTag("backup-restore").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("backup-create").performKeyInput {
            pressKey(if (restoreBounds.top > createBounds.bottom) Key.DirectionDown else Key.DirectionRight)
        }
        compose.onNodeWithTag("backup-restore").assertIsFocused()
    }

    @Test fun missingDocumentPickersShowSafeErrorsAndRestoreFocus() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = createViewModel(context)
        lateinit var inputModeManager: InputModeManager
        compose.setContent {
            inputModeManager = LocalInputModeManager.current
            WatchioTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BackupRestoreScreen(
                        viewModel = viewModel,
                        launchCreateDocument = { throw ActivityNotFoundException() },
                        launchOpenDocument = { throw SecurityException() },
                        platformCapabilities = allBackupCapabilities,
                    )
                }
            }
        }

        compose.onNodeWithTag("backup-password").performTextInput("safe-password")
        compose.onNodeWithTag("backup-password-confirm").performTextInput("safe-password")
        compose.runOnIdle {
            assertTrue("Test must enter keyboard input mode", inputModeManager.requestInputMode(InputMode.Keyboard))
        }
        compose.onNodeWithTag("backup-create").performClick()
        compose.waitUntil(30_000) { viewModel.state.value.error != null }
        compose.onNodeWithText("No compatible document picker is available to save this backup.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag("backup-create").assertIsFocused()

        compose.onNodeWithTag("backup-restore").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            viewModel.state.value.error == "No compatible document picker is available to select a backup."
        }
        compose.onNodeWithText("No compatible document picker is available to select a backup.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag("backup-restore").assertIsFocused()
    }

    @Test fun cancelledRestoreShowsFeedbackWithoutChangingData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = createViewModel(context)
        compose.setContent {
            WatchioTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BackupRestoreScreen(viewModel, platformCapabilities = allBackupCapabilities)
                }
            }
        }

        compose.runOnIdle { viewModel.selectRestoreDocument(null) }
        compose.waitUntil(5_000) { viewModel.state.value.error == "Backup selection cancelled." }
        compose.onNodeWithText("Backup selection cancelled.").performScrollTo().assertIsDisplayed()
    }

    @Test fun selectedBackupUriShowsPasswordPromptBeforeReadingBackup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = createViewModel(context)
        val selectedUri = Uri.parse("content://watchio.test/backup.watchio")
        compose.setContent {
            WatchioTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BackupRestoreScreen(viewModel, platformCapabilities = allBackupCapabilities)
                }
            }
        }

        compose.runOnIdle { viewModel.selectRestoreDocument(selectedUri) }

        compose.onNodeWithTag("backup-restore-password-dialog").assertIsDisplayed()
        compose.onNodeWithText("Enter backup password").assertIsDisplayed()
        compose.onNodeWithTag("backup-restore-password").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(selectedUri, viewModel.state.value.pendingRestoreUri)
            assertEquals(true, viewModel.state.value.restorePasswordPrompt)
        }
    }

    @Test fun compactPortraitLargeFontLayoutKeepsActionsInsideViewport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = createViewModel(context)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.5f)) {
                WatchioTheme {
                    Box(Modifier.size(320.dp, 480.dp)) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            BackupRestoreScreen(viewModel, platformCapabilities = allBackupCapabilities)
                        }
                    }
                }
            }
        }

        val createBounds = compose.onNodeWithTag("backup-create").getUnclippedBoundsInRoot()
        val restoreBounds = compose.onNodeWithTag("backup-restore").getUnclippedBoundsInRoot()
        assert(createBounds.left >= 0.dp && createBounds.right <= 320.dp)
        assert(restoreBounds.left >= 0.dp && restoreBounds.right <= 320.dp)
        assert(restoreBounds.top > createBounds.bottom)
    }

    @Test fun unavailableSafUsesManagedBackupAndTvFocusReachesIt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = createViewModel(context)
        lateinit var inputModeManager: InputModeManager
        compose.setContent {
            inputModeManager = LocalInputModeManager.current
            WatchioTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BackupRestoreScreen(
                        viewModel = viewModel,
                        platformCapabilities = BackupPlatformCapabilities(false, false, false),
                    )
                }
            }
        }

        compose.onNodeWithTag("backup-create").assertDoesNotExist()
        compose.onNodeWithTag("backup-restore").assertDoesNotExist()
        compose.onNodeWithTag("backup-managed-create").assertIsDisplayed()
        compose.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("backup-credentials").requestFocus().performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("backup-managed-create").assertIsFocused()

        compose.runOnIdle {
            viewModel.setPassword("safe-password")
            viewModel.setConfirmPassword("safe-password")
        }
        compose.runOnIdle { viewModel.createManagedBackup() }
        compose.waitUntil(30_000) {
            viewModel.state.value.managedBackups.isNotEmpty() || viewModel.state.value.error != null
        }
        assertNull(viewModel.state.value.error)
        assertEquals(1, viewModel.state.value.managedBackups.size)
    }

    private fun createViewModel(context: Context): BackupRestoreViewModel {
        val database = Room.inMemoryDatabaseBuilder(context, WatchioDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(context.cacheDir, "backup-compose-${UUID.randomUUID()}.preferences_pb")
        }
        return BackupRestoreViewModel(
            WatchioBackupRepository(context, database, dataStore, AndroidSecretStore(context)),
            ManagedBackupStore(File(context.cacheDir, "managed-backup-compose-${UUID.randomUUID()}")),
        )
    }
}
