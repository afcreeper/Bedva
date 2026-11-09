package com.afcreeper.cbloader.bridge

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.content.FileProvider
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.UsedByGodot
import java.io.File

/**
 * Android bridge for supported Bedrock hand-off workflows.
 *
 * This opens Minecraft and hands Bedrock add-on archives to Minecraft through
 * Android intents. It does not inject code into, patch, or modify the process.
 */
class CBLoaderBridge(godot: Godot) : GodotPlugin(godot) {

    override fun getPluginName(): String = "CBLoaderBridge"

    @UsedByGodot
    fun getBridgeVersion(): String = "0.2.0"

    @UsedByGodot
    fun getPlatformName(): String = "Android"

    @UsedByGodot
    fun isBridgeReady(): Boolean = true

    @UsedByGodot
    fun isMinecraftInstalled(): Boolean {
        val currentActivity = godot.getActivity() ?: return false
        return try {
            currentActivity.packageManager.getPackageInfo(MINECRAFT_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    @UsedByGodot
    fun launchMinecraft(): Boolean {
        val currentActivity = godot.getActivity() ?: return false
        val launchIntent = currentActivity.packageManager
            .getLaunchIntentForPackage(MINECRAFT_PACKAGE) ?: return false

        currentActivity.runOnUiThread {
            try {
                currentActivity.startActivity(launchIntent)
            } catch (_: ActivityNotFoundException) {
                // The caller receives false only for checks before dispatch;
                // Android reports launch-time failures through its normal UI.
            }
        }
        return true
    }

    /**
     * Opens a Bedrock .mcpack/.mcaddon archive with Minecraft using a
     * temporary content URI. The file must already be inside this app's
     * private files/cache directory.
     */
    @UsedByGodot
    fun openBedrockPack(absolutePath: String): Boolean {
        val currentActivity = godot.getActivity() ?: return false
        val pack = File(absolutePath)
        val extension = pack.extension.lowercase()

        if (!pack.isFile || !pack.canRead() ||
            (extension != "mcpack" && extension != "mcaddon")) {
            return false
        }

        val privateFiles = currentActivity.filesDir.canonicalFile
        val privateCache = currentActivity.cacheDir.canonicalFile
        val canonicalPack = pack.canonicalFile
        val isInAppStorage = canonicalPack.path.startsWith(privateFiles.path + File.separator) ||
            canonicalPack.path.startsWith(privateCache.path + File.separator)
        if (!isInAppStorage) return false

        return try {
            val uri = FileProvider.getUriForFile(
                currentActivity,
                "${currentActivity.packageName}.cbloader.fileprovider",
                canonicalPack
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/zip")
                setPackage(MINECRAFT_PACKAGE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            currentActivity.runOnUiThread {
                try {
                    currentActivity.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    // Minecraft may not have a handler for this pack on this build.
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"
    }
}
