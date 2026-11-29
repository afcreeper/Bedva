package com.cbloader.bridge.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

/**
 * Native Android adapter for CBLoader's first supported game integration:
 * hand a user-selected .mcpack file to the installed Minecraft app.
 *
 * This does not attach to Minecraft's process or modify its UI/runtime.
 */
class AndroidMinecraftAdapter(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    companion object {
        const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"
    }

    data class Installation(
        val packageName: String,
        val versionName: String,
        val versionCode: Long,
    )

    sealed interface ImportResult {
        data object HandoffStarted : ImportResult
        data object MinecraftNotInstalled : ImportResult
        data object InvalidContentUri : ImportResult
        data object FileNotReadable : ImportResult
        data object NoImportHandler : ImportResult
        data class LaunchFailed(val reason: String) : ImportResult
    }

    fun findMinecraft(): Installation? {
        val info = try {
            if (Build.VERSION.SDK_INT >= 33) {
                packageManager.getPackageInfo(
                    MINECRAFT_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(MINECRAFT_PACKAGE, 0)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }

        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

        return Installation(
            packageName = MINECRAFT_PACKAGE,
            versionName = info.versionName ?: "unknown",
            versionCode = versionCode,
        )
    }

    /**
     * Opens the supplied content:// URI with Minecraft.
     *
     * Obtain the URI through Android's Storage Access Framework or the app's
     * FileProvider. Call only after the user explicitly chooses Import.
     *
     * HandoffStarted means Android launched the handoff, not that Minecraft
     * successfully imported the pack.
     */
    fun openResourcePack(contentUri: Uri): ImportResult {
        if (findMinecraft() == null) return ImportResult.MinecraftNotInstalled
        if (contentUri.scheme != "content") return ImportResult.InvalidContentUri

        try {
            val descriptor = appContext.contentResolver
                .openAssetFileDescriptor(contentUri, "r")
                ?: return ImportResult.FileNotReadable
            descriptor.use { }
        } catch (_: SecurityException) {
            return ImportResult.FileNotReadable
        } catch (_: java.io.FileNotFoundException) {
            return ImportResult.FileNotReadable
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "*/*")
            setPackage(MINECRAFT_PACKAGE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (intent.resolveActivity(packageManager) == null) {
            return ImportResult.NoImportHandler
        }

        return try {
            appContext.startActivity(intent)
            ImportResult.HandoffStarted
        } catch (_: ActivityNotFoundException) {
            ImportResult.NoImportHandler
        } catch (error: SecurityException) {
            ImportResult.LaunchFailed(error.message ?: "Android denied the launch.")
        }
    }
}
