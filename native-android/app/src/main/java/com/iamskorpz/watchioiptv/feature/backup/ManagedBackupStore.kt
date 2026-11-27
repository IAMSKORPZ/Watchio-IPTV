package com.iamskorpz.watchioiptv.feature.backup

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ManagedBackupFile(
    val id: String,
    val displayName: String,
    val createdAtEpochMs: Long,
    val sizeBytes: Long,
    val sha256: String,
)

/** App-private encrypted backup storage. Files survive restarts, reboots and app updates, but not uninstall/data clear. */
class ManagedBackupStore internal constructor(private val directory: File) {
    constructor(context: Context) : this(File(context.filesDir, DIRECTORY_NAME))

    fun list(): List<ManagedBackupFile> {
        ensureDirectory()
        return directory.listFiles().orEmpty()
            .asSequence()
            .filter(::isManagedFile)
            .map(::metadata)
            .sortedByDescending(ManagedBackupFile::createdAtEpochMs)
            .toList()
    }

    fun save(bytes: ByteArray, requestedName: String? = null): ManagedBackupFile {
        require(bytes.size in 1..WatchioBackupCrypto.MAX_BACKUP_BYTES) { "Backup file is empty or too large." }
        ensureDirectory()
        require(directory.usableSpace >= bytes.size + STORAGE_RESERVE_BYTES) { "Not enough storage for this backup." }
        val base = requestedName?.let(::safeName) ?: defaultName()
        val target = uniqueTarget(base)
        val temporary = File(directory, ".${target.name}.${System.nanoTime()}.tmp")
        checkInside(temporary)
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.flush()
                output.fd.sync()
            }
            check(!target.exists()) { "A backup with this name already exists." }
            check(temporary.renameTo(target)) { "Unable to save managed backup." }
            return metadata(target)
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    fun read(id: String): ByteArray {
        val file = resolve(id)
        require(file.length() in 1..WatchioBackupCrypto.MAX_BACKUP_BYTES) { "Backup file is empty or too large." }
        return file.readBytes()
    }

    fun rename(id: String, requestedName: String): ManagedBackupFile {
        val source = resolve(id)
        val target = File(directory, safeName(requestedName))
        checkInside(target)
        require(!target.exists() || target == source) { "A backup with this name already exists." }
        if (target != source) check(source.renameTo(target)) { "Unable to rename managed backup." }
        return metadata(target)
    }

    fun delete(id: String) {
        val file = resolve(id)
        check(file.delete()) { "Unable to delete managed backup." }
    }

    fun fileForSharing(id: String): File = resolve(id)

    fun availableBytes(): Long {
        ensureDirectory()
        return directory.usableSpace
    }

    private fun resolve(id: String): File {
        require(id == File(id).name && id.endsWith(EXTENSION, ignoreCase = true)) { "Invalid managed backup name." }
        val file = File(directory, id)
        checkInside(file)
        require(isManagedFile(file)) { "Managed backup is unavailable." }
        return file
    }

    private fun isManagedFile(file: File): Boolean =
        file.isFile && !isSymbolicLink(file) && file.name.endsWith(EXTENSION, ignoreCase = true)

    private fun checkInside(file: File) {
        require(file.canonicalFile.parentFile == directory.canonicalFile) { "Invalid managed backup path." }
    }

    private fun ensureDirectory() {
        if (!directory.exists()) check(directory.mkdirs()) { "Managed backup storage is unavailable." }
        require(directory.isDirectory) { "Managed backup storage is unavailable." }
    }

    private fun isSymbolicLink(file: File): Boolean {
        val canonical = file.canonicalFile
        return canonical.parentFile != directory.canonicalFile || canonical.name != file.name
    }

    private fun uniqueTarget(name: String): File {
        val initial = File(directory, name)
        checkInside(initial)
        if (!initial.exists()) return initial
        val stem = name.removeSuffix(EXTENSION)
        for (suffix in 2..999) {
            val candidate = File(directory, "$stem-$suffix$EXTENSION")
            checkInside(candidate)
            if (!candidate.exists()) return candidate
        }
        error("Unable to create a unique backup filename.")
    }

    private fun safeName(input: String): String {
        val withoutExtension = input.trim().removeSuffix(EXTENSION)
        val cleaned = withoutExtension
            .replace(Regex("[^A-Za-z0-9._ -]"), "-")
            .replace(Regex("[. ]+$"), "")
            .take(MAX_NAME_LENGTH)
        require(cleaned.isNotBlank() && cleaned != "." && cleaned != "..") { "Enter a valid backup name." }
        return "$cleaned$EXTENSION"
    }

    private fun defaultName(): String =
        "Watchio-${SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.US).format(Date())}$EXTENSION"

    private fun metadata(file: File): ManagedBackupFile = ManagedBackupFile(
        id = file.name,
        displayName = file.name,
        createdAtEpochMs = file.lastModified(),
        sizeBytes = file.length(),
        sha256 = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) },
    )

    companion object {
        const val DIRECTORY_NAME = "managed-backups"
        const val EXTENSION = ".watchio"
        const val STORAGE_RESERVE_BYTES = 32L * 1024L * 1024L
        const val MAX_NAME_LENGTH = 96
    }
}
