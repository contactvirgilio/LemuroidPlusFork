package com.swordfish.lemuroid.lib.core

import android.content.SharedPreferences
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.SystemID
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.InvalidParameterException

class CoreVariablesManager(private val sharedPreferences: Lazy<SharedPreferences>) {
    suspend fun getOptionsForCore(
        systemID: SystemID,
        systemCoreConfig: SystemCoreConfig,
        // Game.settingsKey, for the options remembered per game.
        gameKey: String? = null,
    ): List<CoreVariable> {
        val defaultMap = convertCoreVariablesToMap(systemCoreConfig.defaultSettings)
        val coreVariables = retrieveCustomCoreVariables(systemID, systemCoreConfig)
        val customMap = convertCoreVariablesToMap(coreVariables)
        val perGame = perGameVariables(systemID, gameKey)
        // Lemuroid Plus presets (owner, 2026-12-19): the preset wins over older hand-set values of
        // the same options, so a preset always does what it says.
        val hasPreset = systemCoreConfig.exposedSettings.any { it.key == CorePresets.KEY }
        val presetMap =
            if (!hasPreset) {
                emptyMap()
            } else {
                val preset = perGame[CorePresets.KEY] ?: customMap[CorePresets.KEY] ?: CorePresets.DEFAULT
                CorePresets.optionsFor(systemCoreConfig.coreID, preset)
            }
        val coreVariablesMap = defaultMap + customMap + presetMap + perGame
        return convertMapToCoreVariables(
            coreVariablesMap + vulkanOptions(systemCoreConfig, coreVariablesMap) + widescreenOptions(systemCoreConfig, coreVariablesMap),
        )
    }

    /** Lemuroid Plus widescreen switch: each core's own widescreen hack, as a 16:9 picture. */
    private fun widescreenOptions(
        systemCoreConfig: SystemCoreConfig,
        variables: Map<String, String>,
    ): Map<String, String> {
        val on = variables[com.swordfish.lemuroid.lib.library.GameSystem.LP_WIDESCREEN_KEY] == "enabled"
        return when (systemCoreConfig.coreID) {
            com.swordfish.lemuroid.lib.library.CoreID.ARMSX2 ->
                if (on) mapOf("armsx2_widescreen_patches" to "enabled", "armsx2_aspect_ratio" to "16:9") else emptyMap()
            com.swordfish.lemuroid.lib.library.CoreID.DOLPHIN ->
                mapOf("dolphin_widescreen_hack" to if (on) "enabled" else "disabled")
            com.swordfish.lemuroid.lib.library.CoreID.SWANSTATION ->
                if (on) mapOf("swanstation_GPU_WidescreenHack" to "true", "swanstation_Display_AspectRatio" to "16:9") else emptyMap()
            com.swordfish.lemuroid.lib.library.CoreID.MUPEN64_PLUS_NEXT ->
                if (on) mapOf("mupen64plus-aspect" to "16:9 adjusted") else emptyMap()
            else -> emptyMap()
        }
    }

    /**
     * Lemuroid Plus Vulkan switch (PSP, PS1 SwanStation): on, the core draws with Vulkan, which
     * also lets the GPU driver option work. Off keeps what the preset says (PS1 Quality already
     * uses Vulkan, since OpenGL showed a black screen there).
     */
    private fun vulkanOptions(
        systemCoreConfig: SystemCoreConfig,
        variables: Map<String, String>,
    ): Map<String, String> {
        if (variables[com.swordfish.lemuroid.lib.library.GameSystem.LP_VULKAN_KEY] != "enabled") return emptyMap()
        val graphics = com.swordfish.lemuroid.lib.library.GameSystem.LP_GRAPHICS_KEY to "Vulkan"
        return when (systemCoreConfig.coreID) {
            com.swordfish.lemuroid.lib.library.CoreID.PPSSPP -> mapOf("ppsspp_backend" to "vulkan", graphics)
            com.swordfish.lemuroid.lib.library.CoreID.SWANSTATION -> mapOf("swanstation_GPU_Renderer" to "Vulkan", graphics)
            else -> emptyMap()
        }
    }

    // Options saved for one game only (see PER_GAME_KEYS).
    private suspend fun perGameVariables(
        systemID: SystemID,
        gameKey: String?,
    ): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (gameKey == null) return@withContext emptyMap()
            val prefs = sharedPreferences.get()
            PER_GAME_KEYS.mapNotNull { key ->
                when (val raw = prefs.all[computeGameKey(key, systemID.dbname, gameKey)]) {
                    is Boolean -> key to (if (raw) "enabled" else "disabled")
                    is String -> key to raw
                    else -> null
                }
            }.toMap()
        }

    private fun convertMapToCoreVariables(variablesMap: Map<String, String>): List<CoreVariable> {
        return variablesMap.entries.map { CoreVariable(it.key, it.value) }
    }

    private fun convertCoreVariablesToMap(coreVariables: List<CoreVariable>): Map<String, String> {
        return coreVariables.associate { it.key to it.value }
    }

    private suspend fun retrieveCustomCoreVariables(
        systemID: SystemID,
        systemCoreConfig: SystemCoreConfig,
    ): List<CoreVariable> =
        withContext(Dispatchers.IO) {
            val exposedKeys = systemCoreConfig.exposedSettings
            val exposedAdvancedKeys = systemCoreConfig.exposedAdvancedSettings

            val requestedKeys =
                (exposedKeys + exposedAdvancedKeys).map { it.key }
                    .map { computeSharedPreferenceKey(it, systemID.dbname) }

            sharedPreferences.get().all.filter { it.key in requestedKeys }
                .map { (key, value) ->
                    val result =
                        when (value!!) {
                            is Boolean -> if (value as Boolean) "enabled" else "disabled"
                            is String -> value as String
                            else -> throw InvalidParameterException("Invalid setting in SharedPreferences")
                        }
                    CoreVariable(computeOriginalKey(key, systemID.dbname), result)
                }
        }

    companion object {
        private const val RETRO_OPTION_PREFIX = "cv"

        /** Options remembered per game instead of per system (owner, 2026-11-23: SNES Reduce slowdown). */
        val PER_GAME_KEYS = setOf("snes9x_overclock_cycles", "bsnes_cpu_overclock", "lemuroidplus_gpu_driver", "lemuroidplus_vulkan", "lemuroidplus_widescreen", "pcsx_rearmed_drc", CorePresets.KEY)

        fun computeGameKey(
            retroVariableName: String,
            systemID: String,
            gameKey: String,
        ): String {
            return "${computeSharedPreferenceKey(retroVariableName, systemID)}_game_$gameKey"
        }

        fun computeSharedPreferenceKey(
            retroVariableName: String,
            systemID: String,
        ): String {
            return "${computeSharedPreferencesPrefix(systemID)}$retroVariableName"
        }

        fun computeOriginalKey(
            sharedPreferencesKey: String,
            systemID: String,
        ): String {
            return sharedPreferencesKey.replace(computeSharedPreferencesPrefix(systemID), "")
        }

        private fun computeSharedPreferencesPrefix(systemID: String): String {
            return "${RETRO_OPTION_PREFIX}_${systemID}_"
        }
    }
}
