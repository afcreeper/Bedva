package com.afcreeper.cbloader.bridge

import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.UsedByGodot

/**
 * Minimal Android-to-Godot bridge.
 *
 * Keep this API small and explicit. Platform file access will be added later
 * through Android's user-consented Storage Access Framework.
 */
class CBLoaderBridge(godot: Godot) : GodotPlugin(godot) {

    override fun getPluginName(): String = "CBLoaderBridge"

    @UsedByGodot
    fun getBridgeVersion(): String = "0.1.0"

    @UsedByGodot
    fun getPlatformName(): String = "Android"

    @UsedByGodot
    fun isBridgeReady(): Boolean = true
}
