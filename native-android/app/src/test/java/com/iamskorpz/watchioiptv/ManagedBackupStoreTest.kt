package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.feature.backup.ManagedBackupStore
import com.iamskorpz.watchioiptv.feature.backup.WatchioBackupCrypto
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ManagedBackupStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Test fun saveListReadAndDeleteRoundTrip() {
        val directory = temporaryFolder.newFolder("managed")
        val store = ManagedBackupStore(directory)
        val payload = "encrypted-watchio-backup".encodeToByteArray()

        val saved = store.save(payload, "Living room")

        assertEquals("Living room.watchio", saved.id)
        assertEquals(listOf(saved.id), store.list().map { it.id })
        assertArrayEquals(payload, store.read(saved.id))
        assertTrue(saved.sha256.matches(Regex("[0-9a-f]{64}")))

        store.delete(saved.id)
        assertTrue(store.list().isEmpty())
        assertFalse(File(directory, saved.id).exists())
    }

    @Test fun duplicateNamesNeverOverwriteExistingBackup() {
        val store = ManagedBackupStore(temporaryFolder.newFolder("managed"))
        val first = store.save(byteArrayOf(1), "Backup")
        val second = store.save(byteArrayOf(2), "Backup")

        assertEquals("Backup.watchio", first.id)
        assertEquals("Backup-2.watchio", second.id)
        assertArrayEquals(byteArrayOf(1), store.read(first.id))
        assertArrayEquals(byteArrayOf(2), store.read(second.id))
    }

    @Test fun requestedNamesAreSanitisedAndCannotEscapeManagedDirectory() {
        val directory = temporaryFolder.newFolder("managed")
        val store = ManagedBackupStore(directory)

        val saved = store.save(byteArrayOf(7), "../outside/backup")

        assertEquals("..-outside-backup.watchio", saved.id)
        assertEquals(directory.canonicalFile, File(directory, saved.id).canonicalFile.parentFile)
        assertThrows(IllegalArgumentException::class.java) { store.read("../outside.watchio") }
        assertFalse(File(directory.parentFile, "outside.watchio").exists())
    }

    @Test fun renamePreservesPayloadAndRejectsExistingTarget() {
        val store = ManagedBackupStore(temporaryFolder.newFolder("managed"))
        val first = store.save(byteArrayOf(3), "First")
        store.save(byteArrayOf(4), "Existing")

        val renamed = store.rename(first.id, "Renamed")

        assertEquals("Renamed.watchio", renamed.id)
        assertArrayEquals(byteArrayOf(3), store.read(renamed.id))
        assertThrows(IllegalArgumentException::class.java) { store.rename(renamed.id, "Existing") }
    }

    @Test fun rejectsEmptyAndOversizedBackupsWithoutTemporaryFiles() {
        val directory = temporaryFolder.newFolder("managed")
        val store = ManagedBackupStore(directory)

        assertThrows(IllegalArgumentException::class.java) { store.save(byteArrayOf()) }
        assertThrows(IllegalArgumentException::class.java) {
            store.save(ByteArray(WatchioBackupCrypto.MAX_BACKUP_BYTES + 1))
        }

        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test fun listIgnoresUnmanagedAndTemporaryFiles() {
        val directory = temporaryFolder.newFolder("managed")
        val store = ManagedBackupStore(directory)
        File(directory, "notes.txt").writeText("not a backup")
        File(directory, ".partial.tmp").writeText("partial")
        store.save(byteArrayOf(8), "Valid")

        assertEquals(listOf("Valid.watchio"), store.list().map { it.id })
    }
}
