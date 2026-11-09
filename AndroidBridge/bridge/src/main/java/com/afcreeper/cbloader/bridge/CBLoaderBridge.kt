package com.afcreeper.cbloader.bridge

import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.UsedByGodot

/**
 * Minimal Android platform bridge.
 * It intentionally does not launch or modify the original Minecraft app.
 */
class CBLoaderBridge(godot: Godot) : GodotPlugin(godot) {
    override fun getPluginName(): String = "CBLoaderBridge"

    @UsedByGodot
    fun getBridgeVersion(): String = "0.3.0"

    @UsedByGodot
    fun getPlatformName(): String = "Android"

    @UsedByGodot
    fun isBridgeReady(): Boolean = true
}
