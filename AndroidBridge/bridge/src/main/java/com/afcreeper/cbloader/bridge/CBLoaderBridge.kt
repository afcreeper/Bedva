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

    override fun getPluginMethods(): List<String> = listOf(
        "getBridgeVersion",
        "getPlatformName",
        "isBridgeReady",
        "isMinecraftInstalled",
        "launchMinecraft",
        "openBedrockPack"
    )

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
     * Copies a user-selected Bedrock pack into private cache and opens it with
     * Minecraft through a read-only content URI. No package code is executed
     * by CBLoader.
     */
    @UsedByGodot
    fun openBedrockPack(absolutePath: String): Boolean {
        val currentActivity = godot.getActivity() ?: return false
        val source = File(absolutePath)
        val extension = source.extension.lowercase()

        if (!source.isFile || !source.canRead() ||
            (extension != "mcpack" && extension != "mcaddon")) {
            return false
        }
        if (source.length() <= 0L || source.length() > MAX_PACK_BYTES) return false

        return try {
            val importDirectory = File(currentActivity.cacheDir, "bedrock-imports")
            if (!importDirectory.exists() && !importDirectory.mkdirs()) return false
            val safeName = source.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val cachedPack = File(importDirectory, "${System.currentTimeMillis()}-$safeName")
            source.inputStream().use { input ->
                cachedPack.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_PACK_BYTES) {
                            cachedPack.delete()
                            return false
                        }
                        output.write(buffer, 0, count)
                    }
                }
            }

            val uri = FileProvider.getUriForFile(
                currentActivity,
                "${currentActivity.packageName}.cbloader.fileprovider",
                cachedPack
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
                    cachedPack.delete()
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"
        private const val MAX_PACK_BYTES = 256L * 1024L * 1024L
    }
}
