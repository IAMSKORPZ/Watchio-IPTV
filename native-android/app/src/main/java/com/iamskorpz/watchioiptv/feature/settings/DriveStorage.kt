package com.iamskorpz.watchioiptv.feature.settings

/** Session-only policy. Never restore an authorization decision from saved UI state. */
internal enum class DriveAccess { Unconfigured, Disconnected, FileAccessGranted }

internal enum class StorageDestination { Device, GoogleDrive }

internal data class DriveStorage(
    val access: DriveAccess = DriveAccess.Unconfigured,
    private val requested: StorageDestination = StorageDestination.Device,
) {
    val canUseDrive: Boolean get() = access == DriveAccess.FileAccessGranted
    val destination: StorageDestination
        get() = if (canUseDrive) requested else StorageDestination.Device

    fun select(destination: StorageDestination): DriveStorage =
        if (destination == StorageDestination.GoogleDrive && !canUseDrive) this
        else copy(requested = destination)

    fun disconnect(): DriveStorage = DriveStorage(
        if (access == DriveAccess.Unconfigured) access else DriveAccess.Disconnected,
    )
}
