package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.feature.settings.DriveAccess
import com.iamskorpz.watchioiptv.feature.settings.DriveStorage
import com.iamskorpz.watchioiptv.feature.settings.StorageDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DriveStorageTest {
    @Test fun unconfiguredOrDisconnectedCannotSelectDrive() {
        for (storage in listOf(DriveStorage(), DriveStorage(DriveAccess.Disconnected))) {
            assertFalse(storage.canUseDrive)
            assertEquals(StorageDestination.Device, storage.select(StorageDestination.GoogleDrive).destination)
            assertEquals(storage, storage.disconnect())
        }
    }

    @Test fun syntheticGrantRequiresExplicitChoiceAndDisconnectResetsIt() {
        val available = DriveStorage(DriveAccess.FileAccessGranted)
        assertEquals(StorageDestination.Device, available.destination)
        val selected = available.select(StorageDestination.GoogleDrive)
        assertEquals(StorageDestination.GoogleDrive, selected.destination)
        assertEquals(StorageDestination.Device, selected.select(StorageDestination.Device).destination)
        val disconnected = selected.disconnect()
        assertFalse(disconnected.canUseDrive)
        assertEquals(StorageDestination.Device, disconnected.copy(access = DriveAccess.FileAccessGranted).destination)
    }
}
