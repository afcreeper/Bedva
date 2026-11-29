package com.cbloader.bridge.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.FileNotFoundException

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
        data object InvalidFileType : ImportResult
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

    /** Build an intent for a user-visible Android file picker. */
    fun createResourcePackPickerIntent(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }

    /**
     * Opens a selected .mcpack content URI with Minecraft.
     *
     * Call only after the user explicitly chooses Import. HandoffStarted means
     * Android launched Minecraft; it does not prove the pack imported.
     */
    fun openResourcePack(contentUri: Uri): ImportResult {
        if (findMinecraft() == null) return ImportResult.MinecraftNotInstalled
        if (contentUri.scheme != "content") return ImportResult.InvalidContentUri

        val displayName = queryDisplayName(contentUri)
            ?: return ImportResult.FileNotReadable
        if (!displayName.endsWith(".mcpack", ignoreCase = true)) {
            return ImportResult.InvalidFileType
        }

        try {
            val descriptor = appContext.contentResolver
                .openAssetFileDescriptor(contentUri, "r")
                ?: return ImportResult.FileNotReadable
            descriptor.use { }
        } catch (_: SecurityException) {
            return ImportResult.FileNotReadable
        } catch (_: FileNotFoundException) {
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

    private fun queryDisplayName(uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        } catch (_: SecurityException) {
            null
        } finally {
            cursor?.close()
        }
    }
}
