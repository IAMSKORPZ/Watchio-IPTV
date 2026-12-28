package com.iamskorpz.watchioiptv.feature.backup

import android.content.ContentResolver
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.InputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.iamskorpz.watchioiptv.ui.SettingsHeading
import com.iamskorpz.watchioiptv.ui.SettingsSurface
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconKind
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.text.DateFormat
import java.io.File
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupRestoreUiState(
    val password: String = "",
    val confirmPassword: String = "",
    val includeCredentials: Boolean = false,
    val busy: Boolean = false,
    val pendingExport: ByteArray? = null,
    val exportRequestId: Int = 0,
    val pendingRestoreUri: Uri? = null,
    val restorePasswordPrompt: Boolean = false,
    val restorePayload: WatchioBackupPayload? = null,
    val preview: BackupPreview? = null,
    val message: String? = null,
    val error: String? = null,
    val managedBackups: List<ManagedBackupFile> = emptyList(),
    val managedAvailableBytes: Long = 0,
    val transfer: BackupTransferState = BackupTransferState(),
)

class BackupRestoreViewModel(
    private val repository: WatchioBackupRepository,
    private val managedStore: ManagedBackupStore,
) : ViewModel() {
    private val transferServer = SecureBackupTransferServer(managedStore)
    private val mutableState = MutableStateFlow(BackupRestoreUiState())
    val state = mutableState.asStateFlow()

    init {
        refreshManagedBackups()
        viewModelScope.launch {
            transferServer.state.collect { transfer ->
                mutableState.value = mutableState.value.copy(transfer = transfer)
                if (!transfer.active && transfer.message?.startsWith("Backup received") == true) refreshManagedBackups()
            }
        }
    }

    fun setPassword(value: String) { mutableState.value = mutableState.value.copy(password = value, error = null) }
    fun setConfirmPassword(value: String) { mutableState.value = mutableState.value.copy(confirmPassword = value, error = null) }
    fun setIncludeCredentials(value: Boolean) { mutableState.value = mutableState.value.copy(includeCredentials = value) }

    fun createBackup() {
        val current = mutableState.value
        if (current.password.length < 10) return fail("Use a backup password with at least 10 characters.")
        if (current.password != current.confirmPassword) return fail("Backup passwords do not match.")
        viewModelScope.launch {
            mutableState.value = current.copy(busy = true, error = null, message = null)
            runCatching { repository.create(current.password.toCharArray(), current.includeCredentials) }
                .onSuccess { bytes -> mutableState.value = mutableState.value.copy(busy = false, pendingExport = bytes, exportRequestId = current.exportRequestId + 1) }
                .onFailure { fail(it.safeMessage("Backup creation failed.")) }
        }
    }

    fun createManagedBackup() {
        val current = mutableState.value
        if (current.password.length < 10) return fail("Use a backup password with at least 10 characters.")
        if (current.password != current.confirmPassword) return fail("Backup passwords do not match.")
        viewModelScope.launch {
            mutableState.value = current.copy(busy = true, error = null, message = null)
            var bytes: ByteArray? = null
            runCatching {
                bytes = repository.create(current.password.toCharArray(), current.includeCredentials)
                managedStore.save(requireNotNull(bytes))
            }.onSuccess { backup ->
                bytes?.fill(0)
                mutableState.value = mutableState.value.copy(
                    busy = false,
                    password = "",
                    confirmPassword = "",
                    message = "Saved ${backup.displayName} inside Watchio.",
                    error = null,
                )
                refreshManagedBackups()
            }.onFailure { error ->
                bytes?.fill(0)
                fail(error.safeMessage("Unable to save managed backup."))
            }
        }
    }

    fun previewManagedBackup(id: String) {
        val current = mutableState.value
        if (current.password.length < 10) return fail("Enter the backup password before selecting a backup.")
        viewModelScope.launch {
            mutableState.value = current.copy(busy = true, error = null, message = null, preview = null, restorePayload = null)
            var bytes: ByteArray? = null
            runCatching {
                bytes = withContext(Dispatchers.IO) { managedStore.read(id) }
                repository.preview(requireNotNull(bytes), current.password.toCharArray())
            }.onSuccess { (payload, preview) ->
                bytes?.fill(0)
                mutableState.value = mutableState.value.copy(busy = false, restorePayload = payload, preview = preview, error = null)
            }.onFailure { error ->
                bytes?.fill(0)
                fail(error.safeMessage("Unable to read managed backup."))
            }
        }
    }

    fun renameManagedBackup(id: String, name: String) = mutateManaged("Unable to rename managed backup.") {
        managedStore.rename(id, name)
        "Managed backup renamed."
    }

    fun deleteManagedBackup(id: String) = mutateManaged("Unable to delete managed backup.") {
        managedStore.delete(id)
        "Managed backup deleted."
    }

    fun refreshManagedBackups() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { managedStore.list() to managedStore.availableBytes() }
            }.onSuccess { (backups, available) ->
                mutableState.value = mutableState.value.copy(managedBackups = backups, managedAvailableBytes = available)
            }.onFailure { error -> fail(error.safeMessage("Managed backup storage is unavailable.")) }
        }
    }

    fun managedFileForSharing(id: String): File = managedStore.fileForSharing(id)

    fun reportTransferUnavailable(error: Throwable) {
        fail(error.safeMessage("No compatible app is available to transfer this backup."))
    }

    fun startSecureExport(id: String) = runCatching { transferServer.startExport(id) }
        .onFailure { fail(it.safeMessage("Unable to start secure transfer.")) }

    fun startSecureImport() = runCatching { transferServer.startImport() }
        .onFailure { fail(it.safeMessage("Unable to start secure transfer.")) }

    fun cancelSecureTransfer() = transferServer.cancel()

    override fun onCleared() {
        transferServer.close()
        super.onCleared()
    }

    private fun mutateManaged(fallback: String, block: () -> String) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(busy = true, error = null, message = null)
            runCatching { withContext(Dispatchers.IO) { block() } }
                .onSuccess { message ->
                    mutableState.value = mutableState.value.copy(busy = false, message = message)
                    refreshManagedBackups()
                }
                .onFailure { error -> fail(error.safeMessage(fallback)) }
        }
    }

    fun writeBackup(resolver: ContentResolver, uri: Uri?) {
        val bytes = mutableState.value.pendingExport ?: return
        if (uri == null) {
            bytes.fill(0)
            mutableState.value = mutableState.value.copy(
                pendingExport = null, password = "", confirmPassword = "", error = "Backup export cancelled.",
            )
            return
        }
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(busy = true)
            runCatching {
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri, "w")?.use { it.write(bytes); it.flush() }
                        ?: error("Selected destination is unavailable.")
                }
            }.onSuccess {
                bytes.fill(0)
                mutableState.value = mutableState.value.copy(busy = false, pendingExport = null, password = "", confirmPassword = "", message = "Backup created successfully.", error = null)
            }.onFailure {
                bytes.fill(0)
                mutableState.value = mutableState.value.copy(
                    busy = false, pendingExport = null, password = "", confirmPassword = "", error = it.safeMessage("Unable to write backup."),
                )
            }
        }
    }

    fun exportPickerUnavailable(error: Throwable) {
        mutableState.value.pendingExport?.fill(0)
        mutableState.value = mutableState.value.copy(
            pendingExport = null,
            password = "",
            confirmPassword = "",
            busy = false,
            error = error.safeMessage("No compatible document picker is available to save this backup."),
        )
    }

    fun restorePickerUnavailable(error: Throwable) {
        fail(error.safeMessage("No compatible document picker is available to select a backup."))
    }

    fun selectRestoreDocument(uri: Uri?) {
        if (uri == null) return fail("Backup selection cancelled.")
        mutableState.value = mutableState.value.copy(
            password = "",
            pendingRestoreUri = uri,
            restorePasswordPrompt = true,
            restorePayload = null,
            preview = null,
            message = null,
            error = null,
        )
    }

    fun cancelRestorePasswordPrompt() {
        mutableState.value = mutableState.value.copy(
            password = "",
            pendingRestoreUri = null,
            restorePasswordPrompt = false,
            error = null,
        )
    }

    fun previewSelectedBackup(resolver: ContentResolver) {
        val current = mutableState.value
        val uri = current.pendingRestoreUri ?: return fail("Select a backup file first.")
        if (current.password.length < 10) return fail("Enter the backup password to continue.")
        viewModelScope.launch {
            mutableState.value = current.copy(busy = true, error = null, message = null, preview = null, restorePayload = null)
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { input ->
                        input.readBackupBytes()
                    } ?: error("Selected backup is unavailable.")
                }
                try {
                    repository.preview(bytes, current.password.toCharArray())
                } finally {
                    bytes.fill(0)
                }
            }.onSuccess { (payload, preview) ->
                mutableState.value = mutableState.value.copy(
                    busy = false,
                    password = "",
                    pendingRestoreUri = null,
                    restorePasswordPrompt = false,
                    restorePayload = payload,
                    preview = preview,
                    error = null,
                )
            }.onFailure { fail(it.safeMessage("Unable to read backup.")) }
        }
    }

    fun confirmRestore() {
        val payload = mutableState.value.restorePayload ?: return fail("Select and validate a backup first.")
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(busy = true, error = null, message = null)
            runCatching { repository.restore(payload) }
                .onSuccess { mutableState.value = BackupRestoreUiState(message = "Backup restored. Restart Watchio before using restored accounts.") }
                .onFailure { fail(it.safeMessage("Restore failed. Existing data was not intentionally deleted.")) }
        }
    }

    private fun fail(message: String) { mutableState.value = mutableState.value.copy(busy = false, error = message) }
    private fun Throwable.safeMessage(fallback: String) = message?.takeIf { it.length <= 160 && !it.contains("http", true) } ?: fallback
}

internal fun InputStream.readBackupBytes(maxBytes: Int = WatchioBackupCrypto.MAX_BACKUP_BYTES): ByteArray {
    require(maxBytes > 0) { "Backup size limit is invalid." }
    val output = ByteArrayOutputStream(minOf(DEFAULT_BUFFER_SIZE, maxBytes))
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        total += count
        require(total <= maxBytes) { "Backup file is too large." }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun BackupRestoreScreen(
    viewModel: BackupRestoreViewModel,
    launchCreateDocument: ((String) -> Unit)? = null,
    launchOpenDocument: ((Array<String>) -> Unit)? = null,
    platformCapabilities: BackupPlatformCapabilities? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resolver = context.contentResolver
    val capabilities = platformCapabilities ?: remember(context) { BackupPlatformCapabilityDetector.detect(context) }
    val passwordFocusRequester = remember { FocusRequester() }
    val confirmPasswordFocusRequester = remember { FocusRequester() }
    val credentialsFocusRequester = remember { FocusRequester() }
    val createFocusRequester = remember { FocusRequester() }
    val restoreFocusRequester = remember { FocusRequester() }
    val confirmRestoreFocusRequester = remember { FocusRequester() }
    val managedCreateFocusRequester = remember { FocusRequester() }
    var renameTarget by remember { mutableStateOf<ManagedBackupFile?>(null) }
    var deleteTarget by remember { mutableStateOf<ManagedBackupFile?>(null) }
    var renameValue by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        viewModel.writeBackup(resolver, it)
        createFocusRequester.requestFocus()
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        viewModel.selectRestoreDocument(it)
        restoreFocusRequester.requestFocus()
    }
    val inputModeManager = LocalInputModeManager.current
    var handledExportId by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.exportRequestId) {
        if (state.pendingExport != null && state.exportRequestId != handledExportId) {
            handledExportId = state.exportRequestId
            runCatching {
                (launchCreateDocument ?: export::launch)("Watchio-${System.currentTimeMillis()}.watchio")
            }.onFailure { error ->
                if (error is ActivityNotFoundException || error is SecurityException) {
                    viewModel.exportPickerUnavailable(error)
                    createFocusRequester.requestFocus()
                } else {
                    throw error
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        if (inputModeManager.inputMode == InputMode.Keyboard) passwordFocusRequester.requestFocus()
    }

    SettingsSurface {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsHeading("Encrypted, user-controlled backup", WatchioIconKind.Parental, ink = androidx.compose.material3.LocalContentColor.current)
            Text("Includes providers, favourites, history, settings and EPG sources. Offline videos and caches are excluded.")
            OutlinedTextField(
                value = state.password, onValueChange = viewModel::setPassword, label = { Text("Backup password") },
                visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = !state.busy,
                modifier = Modifier.fillMaxWidth()
                    .focusRequester(passwordFocusRequester)
                    .backupFocusNavigation(down = confirmPasswordFocusRequester)
                    .testTag("backup-password"),
            )
            OutlinedTextField(
                value = state.confirmPassword, onValueChange = viewModel::setConfirmPassword, label = { Text("Confirm password for export") },
                visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = !state.busy,
                modifier = Modifier.fillMaxWidth()
                    .focusRequester(confirmPasswordFocusRequester)
                    .backupFocusNavigation(up = passwordFocusRequester, down = credentialsFocusRequester)
                    .testTag("backup-password-confirm"),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Include credentials")
                    Text("Credentials are protected by backup password encryption. Disable to require sign-in after restore.")
                }
                Switch(
                    checked = state.includeCredentials,
                    onCheckedChange = viewModel::setIncludeCredentials,
                    enabled = !state.busy,
                    modifier = Modifier.focusRequester(credentialsFocusRequester)
                        .backupFocusNavigation(
                            up = confirmPasswordFocusRequester,
                            down = if (capabilities.canCreateDocument || launchCreateDocument != null) {
                                createFocusRequester
                            } else {
                                managedCreateFocusRequester
                            },
                        )
                        .testTag("backup-credentials"),
                )
            }
            HorizontalDivider()
            SettingsHeading("Backup & Restore", WatchioIconKind.BackupRestore, ink = androidx.compose.material3.LocalContentColor.current)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 420.dp
                val actionModifier = Modifier.fillMaxWidth()
                @Composable fun CreateAction() {
                    Button(
                        onClick = viewModel::createBackup,
                        enabled = !state.busy,
                        modifier = actionModifier.focusRequester(createFocusRequester)
                            .backupFocusNavigation(
                                up = credentialsFocusRequester,
                                down = restoreFocusRequester.takeIf { compact },
                                right = restoreFocusRequester.takeIf { !compact },
                            )
                            .testTag("backup-create"),
                    ) { Text("Create Backup") }
                }
                @Composable fun RestoreAction() {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                (launchOpenDocument ?: restore::launch)(arrayOf("application/octet-stream", "application/json", "*/*"))
                            }.onFailure { error ->
                                if (error is ActivityNotFoundException || error is SecurityException) {
                                    viewModel.restorePickerUnavailable(error)
                                    restoreFocusRequester.requestFocus()
                                } else {
                                    throw error
                                }
                            }
                        },
                        enabled = !state.busy,
                        modifier = actionModifier.focusRequester(restoreFocusRequester)
                            .backupFocusNavigation(
                                up = if (compact) createFocusRequester else credentialsFocusRequester,
                                down = confirmRestoreFocusRequester.takeIf { state.preview != null },
                                left = createFocusRequester.takeIf { !compact },
                            )
                            .testTag("backup-restore"),
                    ) { Text("Restore Backup") }
                }
                val showCreateDocument = capabilities.canCreateDocument || launchCreateDocument != null
                val showOpenDocument = capabilities.canOpenDocument || launchOpenDocument != null
                if (compact) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showCreateDocument) CreateAction()
                        if (showOpenDocument) RestoreAction()
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showCreateDocument) Box(Modifier.weight(1f)) { CreateAction() }
                        if (showOpenDocument) Box(Modifier.weight(1f)) { RestoreAction() }
                    }
                }
            }
            Button(
                onClick = viewModel::createManagedBackup,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().focusRequester(managedCreateFocusRequester)
                    .backupFocusNavigation(up = credentialsFocusRequester)
                    .testTag("backup-managed-create"),
            ) { Text("Save inside Watchio") }
            HorizontalDivider()
            SettingsHeading("Managed backups", WatchioIconKind.BackupRestore, ink = androidx.compose.material3.LocalContentColor.current)
            Text("Backups stored inside Watchio survive restarts and updates, but may be removed if you uninstall the app or clear its data. Transfer important backups for safekeeping.")
            Text("Available storage: ${formatBytes(state.managedAvailableBytes)}")
            OutlinedButton(onClick = viewModel::refreshManagedBackups, enabled = !state.busy) { Text("Refresh Backups") }
            OutlinedButton(
                onClick = viewModel::startSecureImport,
                enabled = !state.busy && !state.transfer.active,
                modifier = Modifier.testTag("backup-secure-import"),
            ) { Text("Receive encrypted backup from computer") }
            if (state.managedBackups.isEmpty()) {
                Text("No managed backups yet.")
            } else {
                state.managedBackups.forEach { backup ->
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("managed-backup-${backup.id}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(backup.displayName)
                        Text("${DateFormat.getDateTimeInstance().format(Date(backup.createdAtEpochMs))} • ${formatBytes(backup.sizeBytes)}")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.previewManagedBackup(backup.id) }, enabled = !state.busy) { Text("Restore") }
                            OutlinedButton(onClick = {
                                runCatching { shareManagedBackup(context, viewModel.managedFileForSharing(backup.id)) }
                                    .onFailure(viewModel::reportTransferUnavailable)
                            }, enabled = !state.busy) { Text("Transfer") }
                            OutlinedButton(
                                onClick = { viewModel.startSecureExport(backup.id) },
                                enabled = !state.busy && !state.transfer.active,
                                modifier = Modifier.testTag("backup-secure-export-${backup.id}"),
                            ) { Text("Secure transfer") }
                            OutlinedButton(onClick = { renameTarget = backup; renameValue = backup.displayName.removeSuffix(ManagedBackupStore.EXTENSION) }, enabled = !state.busy) { Text("Rename") }
                            OutlinedButton(onClick = { deleteTarget = backup }, enabled = !state.busy) { Text("Delete") }
                        }
                    }
                }
            }
            if (state.transfer.active) {
                HorizontalDivider()
                Text(if (state.transfer.direction == BackupTransferDirection.EXPORT) "Secure transfer to computer" else "Secure transfer from computer")
                Text("Computer address: ${state.transfer.host}:${state.transfer.port}")
                Text("One-use authorization: ${state.transfer.authorization}", modifier = Modifier.testTag("backup-transfer-authorization"))
                Text("This session expires in five minutes. The backup password is never transferred.")
                OutlinedButton(
                    onClick = viewModel::cancelSecureTransfer,
                    modifier = Modifier.testTag("backup-transfer-cancel"),
                ) { Text("Cancel secure transfer") }
            }
            state.transfer.message?.let { Text(it) }
            state.transfer.error?.let { Text(it) }
            if (state.busy) CircularProgressIndicator()
            state.error?.let { Text(it) }
            state.message?.let { Text(it) }
            state.preview?.let { preview ->
                HorizontalDivider()
                Text("Restore preview")
                Text("Created ${DateFormat.getDateTimeInstance().format(Date(preview.createdAtEpochMs))} with Watchio ${preview.applicationVersion}")
                Text("${preview.providers} providers, ${preview.favorites} favourites, ${preview.history} history items, ${preview.epgSources} EPG sources")
                Text(if (preview.includesCredentials) "Encrypted credentials included" else "Credentials excluded; sign-in will be required")
                Text("Existing records are merged. Nothing is silently deleted.")
                Button(
                    onClick = viewModel::confirmRestore,
                    enabled = !state.busy,
                    modifier = Modifier.focusRequester(confirmRestoreFocusRequester)
                        .backupFocusNavigation(up = restoreFocusRequester)
                        .testTag("backup-confirm-restore"),
                ) { Text("Confirm Restore") }
            }
            HorizontalDivider()
            Text("Keep your password safe. Watchio cannot recover it. TV file pickers vary by device and may require an installed file manager.")
        }
        renameTarget?.let { backup ->
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                title = { Text("Rename backup") },
                text = { OutlinedTextField(renameValue, { renameValue = it }, label = { Text("Backup name") }, singleLine = true) },
                confirmButton = { Button(onClick = { viewModel.renameManagedBackup(backup.id, renameValue); renameTarget = null }) { Text("Rename") } },
                dismissButton = { OutlinedButton(onClick = { renameTarget = null }) { Text("Cancel") } },
            )
        }
        deleteTarget?.let { backup ->
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                title = { Text("Delete managed backup?") },
                text = { Text(backup.displayName) },
                confirmButton = { Button(onClick = { viewModel.deleteManagedBackup(backup.id); deleteTarget = null }) { Text("Delete") } },
                dismissButton = { OutlinedButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
            )
        }
        if (state.restorePasswordPrompt) {
            AlertDialog(
                onDismissRequest = viewModel::cancelRestorePasswordPrompt,
                modifier = Modifier.testTag("backup-restore-password-dialog"),
                title = { Text("Enter backup password") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Enter the password used when this backup was created.")
                        OutlinedTextField(
                            value = state.password,
                            onValueChange = viewModel::setPassword,
                            label = { Text("Backup password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth().testTag("backup-restore-password"),
                        )
                        state.error?.let { Text(it) }
                        if (state.busy) CircularProgressIndicator()
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.previewSelectedBackup(resolver) },
                        enabled = !state.busy,
                        modifier = Modifier.testTag("backup-restore-password-confirm"),
                    ) { Text("Continue") }
                },
                dismissButton = {
                    OutlinedButton(onClick = viewModel::cancelRestorePasswordPrompt, enabled = !state.busy) {
                        Text("Cancel")
                    }
                },
            )
        }
    }
}

private fun shareManagedBackup(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND)
        .setType("application/octet-stream")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Transfer encrypted Watchio backup"))
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

private fun Modifier.backupFocusNavigation(
    up: FocusRequester? = null,
    down: FocusRequester? = null,
    left: FocusRequester? = null,
    right: FocusRequester? = null,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    val target = when (event.key) {
        Key.DirectionUp -> up
        Key.DirectionDown -> down
        Key.DirectionLeft -> left
        Key.DirectionRight -> right
        else -> null
    } ?: return@onPreviewKeyEvent false
    target.requestFocus()
    true
}

@Composable
fun BackupRecoveryGate(status: BackupRecoveryStatus) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (status == BackupRecoveryStatus.RECOVERING) CircularProgressIndicator()
        Text(if (status == BackupRecoveryStatus.RECOVERING) "Recovering interrupted restore" else "Backup restore recovery required")
        Text(
            if (status == BackupRecoveryStatus.RECOVERING) {
                "Watchio is restoring a consistent application state."
            } else {
                "Watchio preserved the recovery point but could not finish safely. Do not clear app data. Retry after restarting Watchio."
            },
        )
    }
}

fun backupRestoreFactory(repository: WatchioBackupRepository, managedStore: ManagedBackupStore) = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = BackupRestoreViewModel(repository, managedStore) as T
}
