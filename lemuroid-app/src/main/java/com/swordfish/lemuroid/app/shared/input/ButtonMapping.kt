package com.swordfish.lemuroid.app.shared.input

import android.content.Context
import android.view.KeyEvent
import java.io.File
import java.util.Properties

/**
 * Button mapping per system, or per game (2026-11-20). Kept in a small file rather than shared
 * preferences: the menu and the game run in different processes, and a file is always read fresh.
 *
 * A mapping says, for a button you press (in RetroPad terms, after the gamepad's own bindings),
 * which button the game receives; [UNBOUND] means nothing. The logic follows Cannoli's (2026-11-21):
 * no swapping, a button can be unbound, two buttons may send the same thing, and a game stores
 * only what differs from its system, laid over the system's mapping when playing.
 */
object ButtonMapping {
    private const val FILE = "button_mapping.properties"

    /** "Sends nothing." */
    const val UNBOUND = 0

    fun systemKey(systemId: String) = "sys:$systemId"

    /**
     * The id mappings are kept under: the game's system, except Neo Geo and CPS1-3 games, which run on
     * the arcade cores but have their own button layouts (and their own tile in Settings).
     */
    fun mappingId(
        systemId: String,
        fileName: String,
    ): String {
        if (systemId != "fbneo" && systemId != "mame2003plus") return systemId
        return when {
            com.swordfish.lemuroid.app.shared.game.NeoGeoSets.isNeoGeo(fileName) -> "neogeo"
            // Exact CPS1/CPS3 sets first: "sfzch" (CPS Changer, CPS1) would match the CPS2 "sfz" family.
            com.swordfish.lemuroid.app.shared.game.CpsMappingSets.isCps1(fileName) -> "cps1"
            com.swordfish.lemuroid.app.shared.game.CpsMappingSets.isCps3(fileName) -> "cps3"
            com.swordfish.lemuroid.app.shared.game.Cps2Sets.isCps2(fileName) -> "cps2"
            else -> systemId
        }
    }

    fun gameKey(
        systemId: String,
        fileName: String,
    ) = "game:$systemId/$fileName"

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE)

    private fun load(context: Context): Properties {
        val props = Properties()
        val f = file(context)
        if (f.exists()) runCatching { f.inputStream().use { props.load(it) } }
        return props
    }

    private fun save(
        context: Context,
        props: Properties,
    ) {
        val f = file(context)
        val temp = File(f.path + ".tmp")
        temp.outputStream().use { props.store(it, null) }
        temp.renameTo(f)
    }

    private fun decode(text: String?): Map<Int, Int> =
        text.orEmpty().split(',').mapNotNull { pair ->
            val parts = pair.split(':')
            val from = parts.getOrNull(0)?.toIntOrNull()
            val to = parts.getOrNull(1)?.toIntOrNull()
            if (from != null && to != null) from to to else null
        }.toMap()

    private fun encode(map: Map<Int, Int>): String = map.entries.joinToString(",") { "${it.key}:${it.value}" }

    /** The stored mapping (pressed -> sent) for [key], or empty. */
    fun get(
        context: Context,
        key: String,
    ): Map<Int, Int> = decode(load(context).getProperty(key))

    fun has(
        context: Context,
        key: String,
    ): Boolean = load(context).getProperty(key)?.isNotEmpty() == true

    /** Saves [map] as is: callers drop the entries that need no storing (see [systemDelta], [gameDelta]). */
    fun set(
        context: Context,
        key: String,
        map: Map<Int, Int>,
    ) {
        val props = load(context)
        val text = encode(map)
        if (text.isEmpty()) props.remove(key) else props.setProperty(key, text)
        save(context, props)
    }

    /** What a system needs stored: buttons that don't send themselves (defaults included, harmless). */
    fun systemDelta(map: Map<Int, Int>): Map<Int, Int> = map.filter { it.key != it.value }

    /** What a game needs stored: buttons that send something else than they do for its system. */
    fun gameDelta(
        map: Map<Int, Int>,
        system: Map<Int, Int>,
    ): Map<Int, Int> {
        val keys = map.keys + system.keys
        return keys.mapNotNull { k ->
            val game = map[k] ?: k
            val sys = system[k] ?: k
            if (game != sys) k to game else null
        }.toMap()
    }

    /**
     * Systems whose real controller has no X or Y: some cores put hidden rapid fire there
     * (mGBA and Gambatte: X/Y = turbo A/B; FCEUmm's turbo buttons), so X and Y send nothing by
     * default (owner, 2026-11-22). Mapping X or Y in Button mapping brings it back.
     */
    private val NO_XY = setOf("gb", "gbc", "gba", "nes", "sms", "gg", "pce", "ngp", "ngc", "lynx", "atari2600", "atari7800")

    fun defaults(systemId: String): Map<Int, Int> =
        if (systemId in NO_XY) {
            mapOf(KeyEvent.KEYCODE_BUTTON_X to UNBOUND, KeyEvent.KEYCODE_BUTTON_Y to UNBOUND)
        } else {
            emptyMap()
        }

    /** The mapping in effect for a game: the defaults, its system's, then the game's own differences. */
    fun effective(
        context: Context,
        systemId: String,
        fileName: String?,
    ): Map<Int, Int> {
        val props = load(context)
        val system = decode(props.getProperty(systemKey(systemId)))
        val game = fileName?.let { decode(props.getProperty(gameKey(systemId, it))) }.orEmpty()
        return defaults(systemId) + system + game
    }

    /** Short name of a RetroPad button, as printed on the RPC and most pads. */
    fun keyName(keyCode: Int): String =
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> "A"
            KeyEvent.KEYCODE_BUTTON_B -> "B"
            KeyEvent.KEYCODE_BUTTON_X -> "X"
            KeyEvent.KEYCODE_BUTTON_Y -> "Y"
            KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
            KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
            KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
            KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
            KeyEvent.KEYCODE_BUTTON_START -> "Start"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
            KeyEvent.KEYCODE_DPAD_UP -> "Up"
            KeyEvent.KEYCODE_DPAD_DOWN -> "Down"
            KeyEvent.KEYCODE_DPAD_LEFT -> "Left"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "Right"
            UNBOUND -> "—"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        }

    /** Buttons that can be mapped, in list order: face, shoulders, sticks, Start/Select, D-pad. */
    val MAPPABLE =
        listOf(
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
            KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR,
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        )

    /** Whether PlayStation player 1 is set to the DualShock (the only pad with L3/R3). */
    fun psxDualShock(context: Context): Boolean =
        com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(context).all.any { (key, value) ->
            key.startsWith("pref_key_controller_type_psx_") && key.endsWith("_0") && value.toString().contains("dualshock", ignoreCase = true)
        }

    // ---- Shortcuts (2026-11-22): button combos for the game menu, fast forward, save, load menu.

    enum class Shortcut { MENU, FAST_FORWARD, SAVE_STATE, LOAD_MENU, SCREENSHOT, SWAP_SCREENS }

    /** Defaults: hold Select and press another button. */
    val DEFAULT_SHORTCUTS: Map<Shortcut, Set<Int>> =
        mapOf(
            Shortcut.MENU to setOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START),
            Shortcut.FAST_FORWARD to setOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_R2),
            Shortcut.SAVE_STATE to setOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_R1),
            Shortcut.LOAD_MENU to setOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_L1),
            Shortcut.SCREENSHOT to setOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_L2),
            // DS / 3DS single screen only (owner, 2026-12-08).
            Shortcut.SWAP_SCREENS to setOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_DPAD_DOWN),
        )

    const val GLOBAL_SHORTCUTS = "sc:all"

    /** Settings > Controls > Shortcuts switch (on by default). */
    const val SHORTCUTS_ENABLED_KEY = "pref_key_shortcuts_enabled"

    fun shortcutsEnabled(context: Context): Boolean =
        com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(context).getBoolean(SHORTCUTS_ENABLED_KEY, true)

    fun shortcutsKey(mappingKey: String) = "sc:$mappingKey"

    private fun decodeShortcuts(text: String?): Map<Shortcut, Set<Int>>? {
        if (text == null) return null
        return text.split(';').mapNotNull { entry ->
            val name = entry.substringBefore('=', "")
            val type = Shortcut.values().firstOrNull { it.name == name } ?: return@mapNotNull null
            val keys = entry.substringAfter('=', "").split('+').mapNotNull { it.toIntOrNull() }.toSet()
            type to keys
        }.toMap()
    }

    private fun encodeShortcuts(map: Map<Shortcut, Set<Int>>): String =
        map.entries.joinToString(";") { "${it.key.name}=${it.value.joinToString("+")}" }

    fun getShortcuts(
        context: Context,
        key: String,
    ): Map<Shortcut, Set<Int>>? = decodeShortcuts(load(context).getProperty(key))

    fun setShortcuts(
        context: Context,
        key: String,
        map: Map<Shortcut, Set<Int>>?,
    ) {
        val props = load(context)
        if (map == null) props.remove(key) else props.setProperty(key, encodeShortcuts(map))
        save(context, props)
    }

    /** Shortcuts in effect: the game's, else its system's, else the ones for all systems, else the defaults. */
    fun effectiveShortcuts(
        context: Context,
        systemId: String?,
        fileName: String?,
    ): Map<Shortcut, Set<Int>> {
        val props = load(context)
        val game = if (systemId != null && fileName != null) decodeShortcuts(props.getProperty(shortcutsKey(gameKey(systemId, fileName)))) else null
        val system = systemId?.let { decodeShortcuts(props.getProperty(shortcutsKey(systemKey(it)))) }
        val all = decodeShortcuts(props.getProperty(GLOBAL_SHORTCUTS))
        return DEFAULT_SHORTCUTS + (all ?: emptyMap()) + (system ?: emptyMap()) + (game ?: emptyMap())
    }

    /** Used while a game runs: re-reads the file only when it changed. */
    class Runtime(
        private val context: Context,
        gameSystemId: String,
        private val fileName: String,
    ) {
        private val systemId = mappingId(gameSystemId, fileName)

        private var stamp = -1L
        private var map: Map<Int, Int> = emptyMap()

        fun apply(keyCode: Int): Int {
            val f = file(context)
            val now = if (f.exists()) f.lastModified() else 0L
            if (now != stamp) {
                stamp = now
                map = effective(context, systemId, fileName)
            }
            // UNBOUND (0) means: don't send anything.
            return map[keyCode] ?: keyCode
        }

        /** The shortcut whose combo is complete now that [keyCode] went down, if any. */
        fun shortcutFor(
            keyCode: Int,
            held: Set<Int>,
        ): Shortcut? {
            if (!shortcutsEnabled(context)) return null
            apply(keyCode) // refreshes the file if it changed
            return shortcuts.entries.firstOrNull { (_, keys) ->
                keys.size >= 2 && keyCode in keys && held.containsAll(keys)
            }?.key
        }

        private val shortcuts: Map<Shortcut, Set<Int>>
            get() {
                if (shortcutsStamp != stamp) {
                    shortcutsStamp = stamp
                    shortcutsCache = effectiveShortcuts(context, systemId, fileName)
                }
                return shortcutsCache
            }
        private var shortcutsStamp = -2L
        private var shortcutsCache: Map<Shortcut, Set<Int>> = DEFAULT_SHORTCUTS
    }

    /** Arcade cores (incl. Neo Geo / CPS2 on FBNeo): the only ones whose button names we show (owner, 2026-11-28). */
    private val NAMED_BUTTON_SYSTEMS = setOf("fbneo", "mame2003plus", "neogeo", "cps1", "cps2", "cps3")

    fun showsButtonNames(systemId: String): Boolean = systemId in NAMED_BUTTON_SYSTEMS

    private fun buttonNamesKey(fileName: String) = "button_names_$fileName"

    /** Saves the game's own button names (Android key code to name), reported by the core when the game runs. */
    fun saveButtonNames(
        context: Context,
        fileName: String,
        names: Map<Int, String>,
    ) {
        val text = names.entries.joinToString("\n") { "${it.key}\t${it.value}" }
        com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(context)
            .edit().putString(buttonNamesKey(fileName), text).apply()
    }

    fun buttonNames(
        context: Context,
        fileName: String?,
    ): Map<Int, String> {
        if (fileName == null) return emptyMap()
        val text =
            com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(context)
                .getString(buttonNamesKey(fileName), null) ?: return emptyMap()
        return text.lines().mapNotNull { line ->
            val key = line.substringBefore('\t').toIntOrNull() ?: return@mapNotNull null
            key to line.substringAfter('\t')
        }.toMap()
    }

    /** RetroPad button id (libretro) to the Android key code our mapping list uses. */
    val RETROPAD_TO_KEYCODE =
        mapOf(
            0 to KeyEvent.KEYCODE_BUTTON_B,
            1 to KeyEvent.KEYCODE_BUTTON_Y,
            2 to KeyEvent.KEYCODE_BUTTON_SELECT,
            3 to KeyEvent.KEYCODE_BUTTON_START,
            8 to KeyEvent.KEYCODE_BUTTON_A,
            9 to KeyEvent.KEYCODE_BUTTON_X,
            10 to KeyEvent.KEYCODE_BUTTON_L1,
            11 to KeyEvent.KEYCODE_BUTTON_R1,
            12 to KeyEvent.KEYCODE_BUTTON_L2,
            13 to KeyEvent.KEYCODE_BUTTON_R2,
            14 to KeyEvent.KEYCODE_BUTTON_THUMBL,
            15 to KeyEvent.KEYCODE_BUTTON_THUMBR,
        )

    /** Fire buttons in pad order; the game's used ones (from its names) make the reduced arcade pad. */
    private val ARCADE_FIRE_ORDER =
        listOf(
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_L2,
            KeyEvent.KEYCODE_BUTTON_R2,
        )

    fun usedFireButtons(names: Map<Int, String>): List<Int> = ARCADE_FIRE_ORDER.filter { it in names }

    /**
     * Neo Geo games all report "Button A" to "D" whatever they use. Our own table (assets/neogeo_buttons.txt,
     * from the community controls.xml with fixes) gives each game's real names and drops the unused ones
     * (owner, 2026-11-28). Games not in the table keep A to D.
     */
    fun applyNeoGeoTable(
        context: Context,
        fileName: String,
        names: Map<Int, String>,
    ): Map<Int, String> {
        val letters = listOf("Button A", "Button B", "Button C", "Button D")
        if (names.values.none { it in letters }) return names
        val rom = fileName.substringBeforeLast('.').lowercase()
        val entry =
            runCatching {
                context.assets.open("neogeo_buttons.txt").bufferedReader().useLines { lines ->
                    lines.firstOrNull { !it.startsWith("#") && it.substringBefore('|') == rom }
                }
            }.getOrNull() ?: return names
        val labels = entry.split('|').drop(1)
        return names.mapNotNull { (key, name) ->
            val index = letters.indexOf(name)
            if (index < 0) return@mapNotNull key to name
            val label = labels.getOrNull(index).orEmpty()
            if (label.isEmpty()) null else key to label
        }.toMap()
    }

    /**
     * Other arcade games (not Neo Geo) that only report "Button 1".."Button 6" get real names from
     * assets/arcade_buttons.txt (controls.xml, clones take their parent's). Rename only: nothing is hidden, and
     * games that already report real names (CPS1-3) are left alone (owner, 2026-11-28).
     */
    fun applyArcadeTable(
        context: Context,
        fileName: String,
        names: Map<Int, String>,
    ): Map<Int, String> {
        val generic = Regex("Button ([1-6])")
        if (names.values.none { generic.matches(it) }) return names
        val rom = fileName.substringBeforeLast('.').lowercase()
        val entry =
            runCatching {
                context.assets.open("arcade_buttons.txt").bufferedReader().useLines { lines ->
                    lines.firstOrNull { !it.startsWith("#") && it.substringBefore('|') == rom }
                }
            }.getOrNull() ?: return names
        val labels = entry.split('|').drop(1)
        return names.mapValues { (_, name) ->
            val index = generic.matchEntire(name)?.groupValues?.get(1)?.toInt() ?: return@mapValues name
            labels.getOrNull(index - 1)?.takeIf { it.isNotEmpty() } ?: name
        }
    }

    /**
     * Console games (owner, 2026-12-17): what each button does in the best-known games, from our own
     * table (assets/console_buttons.txt), keyed by the console's button names ("B", "Y", "C"...).
     * Shown in the button mapping list next to the usual chip; buttons not in the table keep their name.
     */
    fun consoleLabels(
        context: Context,
        systemId: String,
        title: String,
        fileName: String,
    ): Map<String, String>? {
        val wanted = setOf(normalizeTitle(title), normalizeTitle(fileName.substringBeforeLast('.')))
        val entry =
            runCatching {
                context.assets.open("console_buttons.txt").bufferedReader().useLines { lines ->
                    lines.firstOrNull { line ->
                        if (line.startsWith("#") || line.isBlank()) return@firstOrNull false
                        val parts = line.split('|')
                        parts.size >= 3 && parts[0] == systemId && normalizeTitle(parts[1]) in wanted
                    }
                }
            }.getOrNull() ?: return null
        return entry.split('|')[2].split(';').mapNotNull { pair ->
            val button = pair.substringBefore('=').trim()
            val label = pair.substringAfter('=', "").trim()
            if (button.isEmpty() || label.isEmpty()) null else button.lowercase() to label
        }.toMap()
    }

    /** "Legend of Zelda, The - A Link to the Past (USA) [!]" and "legend_of_zelda_a_link_to_the_past" match. */
    fun normalizeTitle(text: String): String =
        text.lowercase()
            .replace(Regex("\\([^)]*\\)|\\[[^\\]]*\\]"), " ")
            .replace("&", " and ")
            .replace(Regex("\\bthe\\b"), " ")
            .replace(Regex("[^a-z0-9]"), "")

    /** Where each console button sits on the RetroPad, if the core doesn't name its buttons. */
    val CONSOLE_BUTTON_KEYS: Map<String, Map<String, Int>> =
        mapOf(
            "snes" to
                mapOf(
                    "b" to KeyEvent.KEYCODE_BUTTON_B, "y" to KeyEvent.KEYCODE_BUTTON_Y,
                    "a" to KeyEvent.KEYCODE_BUTTON_A, "x" to KeyEvent.KEYCODE_BUTTON_X,
                    "l" to KeyEvent.KEYCODE_BUTTON_L1, "r" to KeyEvent.KEYCODE_BUTTON_R1,
                    "select" to KeyEvent.KEYCODE_BUTTON_SELECT, "start" to KeyEvent.KEYCODE_BUTTON_START,
                ),
            "nes" to
                mapOf(
                    "a" to KeyEvent.KEYCODE_BUTTON_A, "b" to KeyEvent.KEYCODE_BUTTON_B,
                    "select" to KeyEvent.KEYCODE_BUTTON_SELECT, "start" to KeyEvent.KEYCODE_BUTTON_START,
                ),
            // Genesis Plus GX: RetroPad Y/B/A are A/B/C, L/X/R are X/Y/Z, Select is Mode.
            "genesis" to
                mapOf(
                    "a" to KeyEvent.KEYCODE_BUTTON_Y, "b" to KeyEvent.KEYCODE_BUTTON_B,
                    "c" to KeyEvent.KEYCODE_BUTTON_A, "x" to KeyEvent.KEYCODE_BUTTON_L1,
                    "y" to KeyEvent.KEYCODE_BUTTON_X, "z" to KeyEvent.KEYCODE_BUTTON_R1,
                    "mode" to KeyEvent.KEYCODE_BUTTON_SELECT, "start" to KeyEvent.KEYCODE_BUTTON_START,
                ),
        )
}
