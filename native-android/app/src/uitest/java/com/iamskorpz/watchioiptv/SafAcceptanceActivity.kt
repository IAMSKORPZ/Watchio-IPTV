package com.iamskorpz.watchioiptv

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.iamskorpz.watchioiptv.feature.backup.BackupRestoreScreen
import com.iamskorpz.watchioiptv.feature.backup.BackupRestoreViewModel
import com.iamskorpz.watchioiptv.feature.backup.backupRestoreFactory
import com.iamskorpz.watchioiptv.ui.theme.WatchioTheme

/** UITEST-only host for supervised physical SAF acceptance. */
class SafAcceptanceActivity : ComponentActivity() {
    private val viewModel: BackupRestoreViewModel by viewModels {
        val container = (application as WatchioNativeApplication).container
        backupRestoreFactory(container.backupRepository, container.managedBackupStore)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        setContent {
            WatchioTheme {
                Surface(Modifier.fillMaxSize()) {
                    BackupRestoreScreen(viewModel)
                }
            }
        }
    }
}
