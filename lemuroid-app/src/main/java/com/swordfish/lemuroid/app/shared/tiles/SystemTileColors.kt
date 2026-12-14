package com.swordfish.lemuroid.app.shared.tiles

import android.content.SharedPreferences
import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.ColorUtils
import com.swordfish.lemuroid.lib.library.MetaSystemID
import com.swordfish.lemuroid.lib.library.SystemID
import java.util.concurrent.ConcurrentHashMap

// Top level so it exists before any SystemTileColors is created.
private val DARK_TEXT_COLOR = Color.parseColor("#1C1C1C")

/**
 * Solid color used to draw the default game tile. It is the same color the Systems screen uses
 * for the system's card, so a game's tile always matches its system.
 *
 * Some Systems cards group two systems (Genesis + Sega CD, Neo Geo Pocket + Color,
 * WonderSwan + Color, FBNeo + MAME). The second system in each pair gets a slightly darker
 * shade of the same color so the two can still be told apart.
 */
data class SystemTileColors(
    val base: Int,
) {
    /** White or near-black, whichever reads better on the base color. */
    val text: Int =
        run {
            val whiteContrast = ColorUtils.calculateContrast(Color.WHITE, base)
            val darkContrast = ColorUtils.calculateContrast(DARK_TEXT_COLOR, base)
            if (darkContrast > whiteContrast) DARK_TEXT_COLOR else Color.WHITE
        }

    companion object {
        private val DEFAULT = SystemTileColors(Color.parseColor("#5A5A66"))

        private const val SECONDARY_SHADE_DARKEN = 0.18f

        private val SECONDARY_SYSTEMS =
            setOf(
                SystemID.SEGACD,
                SystemID.NGC,
                SystemID.WSC,
                SystemID.MAME2003PLUS,
            )

        /**
         * Soft colors picked in Settings or the Style button; each system has its own, so none is
         * darkened. Compose state, so tiles on screen redraw when it changes.
         */
        var pastelEnabled: Boolean by mutableStateOf(false)

        const val PASTEL_PREF_KEY = "pref_key_pastel_tiles"

        /** Systems and apps can show letters instead of pictures (owner, 2026-12-08). Compose state. */
        var letterSystems: Boolean by mutableStateOf(false)
        var letterApps: Boolean by mutableStateOf(false)

        /** "Shelf" skin, a test (owner, 2026-12-14): charcoal look, side bar in landscape, Continue card. */
        var shelfSkin: Boolean by mutableStateOf(false)
        const val SHELF_SKIN_KEY = "pref_key_skin_shelf"

        const val LETTER_SYSTEMS_KEY = "pref_key_letter_systems"
        const val LETTER_APPS_KEY = "pref_key_letter_apps"

        fun refresh(preferences: SharedPreferences) {
            pastelEnabled = preferences.getBoolean(PASTEL_PREF_KEY, false)
            letterSystems = preferences.getBoolean(LETTER_SYSTEMS_KEY, false)
            letterApps = preferences.getBoolean(LETTER_APPS_KEY, false)
            shelfSkin = preferences.getBoolean(SHELF_SKIN_KEY, false)
        }

        /** Tile colours for an app: one of the systems' colours, picked from the app's name. */
        fun forApp(key: String): SystemTileColors {
            val systems = SystemID.values()
            return forSystemId(systems[Math.floorMod(key.hashCode(), systems.size)].dbname)
        }

        private val PASTEL =
            mapOf(
                SystemID.FBNEO to "#FFADAD",
                SystemID.MAME2003PLUS to "#FFADAD",
                SystemID.GB to "#A8C5A0",
                SystemID.GBC to "#F5E6A0",
                SystemID.GBA to "#B7A6E8",
                SystemID.GENESIS to "#7FD3C3",
                SystemID.NES to "#D4D4D4",
                SystemID.PSX to "#8EC5F0",
                SystemID.SNES to "#E0B0D0",
                SystemID.ATARI2600 to "#E8D5B5",
                SystemID.ATARI7800 to "#B8C4CE",
                SystemID.LYNX to "#F5C19A",
                SystemID.GG to "#B8E0D2",
                SystemID.SMS to "#94A7DB",
                SystemID.N64 to "#C5E384",
                SystemID.NINTENDO_3DS to "#E0A98F",
                SystemID.NDS to "#D3E0F5",
                SystemID.NGP to "#C3CCD6",
                SystemID.NGC to "#F5D0B8",
                SystemID.PC_ENGINE to "#E88E9E",
                SystemID.PSP to "#9EA3A8",
                SystemID.SEGACD to "#A58FCF",
                SystemID.WS to "#F1EFE6",
                SystemID.WSC to "#F0C8D8",
                SystemID.DOS to "#B9B29A",
            )

        /** The color of a Systems card, which can stand for two systems (the first one is used). */
        fun forMetaSystem(meta: MetaSystemID): SystemTileColors = forSystemId(meta.systemIDs.first().dbname)

        // Every tile asks for its system's colors; they are worked out once per system and
        // palette (normal or soft) instead of on every draw.
        private val cache = ConcurrentHashMap<String, SystemTileColors>()

        fun forSystemId(systemId: String): SystemTileColors {
            val key = if (pastelEnabled) "p:$systemId" else "n:$systemId"
            return cache.getOrPut(key) { compute(systemId, pastelEnabled) }
        }

        /** Base colors for a few systems in either palette (the Settings preview). */
        fun previewColors(
            pastel: Boolean,
            systems: List<SystemID>,
        ): List<Int> = systems.map { compute(it.dbname, pastel).base }

        private fun compute(
            systemId: String,
            pastel: Boolean,
        ): SystemTileColors {
            val id = SystemID.values().firstOrNull { it.dbname == systemId } ?: return DEFAULT
            if (pastel) {
                PASTEL[id]?.let { return SystemTileColors(Color.parseColor(it)) }
            }
            val systemColor = MetaSystemID.fromSystemID(id).color()
            val base =
                if (id in SECONDARY_SYSTEMS) {
                    ColorUtils.blendARGB(systemColor, Color.BLACK, SECONDARY_SHADE_DARKEN)
                } else {
                    systemColor
                }
            return SystemTileColors(base)
        }
    }
}
