package com.iamskorpz.watchioiptv.feature.backup

import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract

data class BackupPlatformCapabilities(
    val canCreateDocument: Boolean,
    val canOpenDocument: Boolean,
    val hasDocumentsProvider: Boolean,
) {
    val usableSaf: Boolean get() = hasDocumentsProvider && (canCreateDocument || canOpenDocument)
}

object BackupPlatformCapabilityDetector {
    fun detect(context: Context): BackupPlatformCapabilities {
        val packageManager = context.packageManager
        val hasProvider = packageManager.queryIntentContentProviders(
            Intent(DocumentsContract.PROVIDER_INTERFACE),
            0,
        ).any { info ->
            val provider = info.providerInfo
            provider != null && provider.enabled && provider.exported &&
                provider.packageName != FRAMEWORK_STUB_PACKAGE
        }
        return BackupPlatformCapabilities(
            canCreateDocument = hasProvider && resolves(packageManager, Intent.ACTION_CREATE_DOCUMENT),
            canOpenDocument = hasProvider && resolves(packageManager, Intent.ACTION_OPEN_DOCUMENT),
            hasDocumentsProvider = hasProvider,
        )
    }

    private fun resolves(packageManager: android.content.pm.PackageManager, action: String): Boolean {
        val intent = Intent(action)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream")
        return packageManager.queryIntentActivities(intent, 0).any { info ->
            val activity = info.activityInfo
            activity != null && activity.enabled && activity.exported &&
                activity.packageName != FRAMEWORK_STUB_PACKAGE
        }
    }

    private const val FRAMEWORK_STUB_PACKAGE = "com.android.tv.frameworkpackagestubs"
}
