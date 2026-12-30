package com.swordfish.lemuroid.app.shared.settings

import android.content.Context
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File

/**
 * Keeps a copy of the app's settings in Lemuroid/settings/settings.json, so they survive
 * uninstalling the app, and restores it on the first launch after a reinstall.
 *
 * The live settings stay in the app's normal storage; this file is only a copy. It is written
 * when leaving the library, and read once, as soon as the app has "All files access" again.
 */
object SettingsSnapshot {
    private const val FILE_NAME = "settings.json"

    // Set once the restore check has run on this install. Before that the copy is never written,
    // so a fresh install can't overwrite the saved settings with its defaults.
    private const val RESTORE_CHECKED_KEY = "pref_key_settings_snapshot_checked"

    // The ROM folder needs Android's permission, which a reinstall loses: never restore it.
    private val EXCLUDED_KEYS = setOf("external_folder", "external_folder_2", "legacy_external_folder", RESTORE_CHECKED_KEY)

    fun settingsFolder(): File = File(DirectoriesManager.getPublicRootDirectory(), "settings")

    private fun snapshotFile() = File(settingsFolder(), FILE_NAME)

    /**
     * Restores the saved settings if this install hasn't checked yet. Returns true when settings
     * were restored (the caller should reload its screen).
     */
    fun restoreIfNeeded(context: Context): Boolean {
        if (!DirectoriesManager.hasPublicStorageAccess(context)) return false
        val preferences = SharedPreferencesHelper.getSharedPreferences(context)
        if (preferences.getBoolean(RESTORE_CHECKED_KEY, false)) return false

        val restored =
            runCatching {
                val file = snapshotFile()
                if (!file.isFile) return@runCatching false
                apply(context, file.readText(), replace = false)
                true
            }.onFailure { Timber.e(it, "Cannot restore settings") }.getOrDefault(false)

        preferences.edit().putBoolean(RESTORE_CHECKED_KEY, true).commit()
        return restored
    }

    /** Writes the current settings to Lemuroid/settings/settings.json. */
    fun save(context: Context) {
        if (!DirectoriesManager.hasPublicStorageAccess(context)) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context)
        if (!preferences.getBoolean(RESTORE_CHECKED_KEY, false)) return

        runCatching {
            val text = export(context)
            // Written only when a setting changed, not each time the app is left.
            val file = snapshotFile()
            if (file.isFile && runCatching { file.readText() }.getOrNull() == text) return
            val folder = settingsFolder().apply { mkdirs() }
            val temp = File(folder, "$FILE_NAME.tmp")
            temp.writeText(text)
            if (!temp.renameTo(snapshotFile())) {
                snapshotFile().delete()
                temp.renameTo(snapshotFile())
            }
        }.onFailure { Timber.e(it, "Cannot save settings") }
    }

    /** The settings as text. In order, so the same settings always make the same text. */
    fun export(context: Context): String {
        return toJson(SharedPreferencesHelper.getSharedPreferences(context).all).toString(2)
    }

    private fun toJson(values: Map<String, Any?>): JSONObject {
        val json = JSONObject()
        values.toSortedMap().forEach { (key, value) ->
            if (key in EXCLUDED_KEYS || value == null) return@forEach
            val entry =
                when (value) {
                    is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                    is Int -> JSONObject().put("type", "int").put("value", value)
                    is Long -> JSONObject().put("type", "long").put("value", value)
                    is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
                    is String -> JSONObject().put("type", "string").put("value", value)
                    is Set<*> -> JSONObject().put("type", "set").put("value", JSONArray(value.map { it.toString() }.sorted()))
                    else -> null
                } ?: return@forEach
            json.put(key, entry)
        }
        return json
    }

    /**
     * Sets the settings in [text]. With [replace] (a backup brought in) those it doesn't have go back to
     * how they were at first, and what belongs to this device stays.
     */
    fun apply(
        context: Context,
        text: String,
        replace: Boolean,
    ) {
        val json = JSONObject(text)
        val preferences = SharedPreferencesHelper.getSharedPreferences(context)
        val untouched = if (replace) EXCLUDED_KEYS + DEVICE_KEYS else EXCLUDED_KEYS
        val editor = preferences.edit()
        if (replace) preferences.all.keys.filter { it !in untouched && !json.has(it) }.forEach { editor.remove(it) }
        json.keys().forEach { key ->
            // Settings of one game saved under its number: that number may be another game's here.
            if (key in untouched || com.swordfish.lemuroid.app.shared.game.GameSettings.isByNumber(key)) return@forEach
            val entry = json.optJSONObject(key) ?: return@forEach
            when (entry.optString("type")) {
                "boolean" -> editor.putBoolean(key, entry.getBoolean("value"))
                "int" -> editor.putInt(key, entry.getInt("value"))
                "long" -> editor.putLong(key, entry.getLong("value"))
                "float" -> editor.putFloat(key, entry.getDouble("value").toFloat())
                "string" -> editor.putString(key, entry.getString("value"))
                "set" -> {
                    val array = entry.getJSONArray("value")
                    editor.putStringSet(key, (0 until array.length()).map { array.getString(it) }.toSet())
                }
            }
        }
        editor.commit()
    }

    /** The few choices kept in files of their own: list or grid, tile size, selection colour. */
    fun exportMore(context: Context): String {
        val json = JSONObject()
        MORE_FILES.forEach { name -> json.put(name, toJson(context.getSharedPreferences(name, Context.MODE_PRIVATE).all)) }
        val color = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context).getString(SELECTION_COLOR, null)
        return json.apply { if (color != null) put(SELECTION_COLOR, color) }.toString(2)
    }

    fun applyMore(
        context: Context,
        text: String,
    ) {
        val json = JSONObject(text)
        MORE_FILES.forEach { name ->
            val values = json.optJSONObject(name) ?: return@forEach
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            values.keys().forEach { key -> editor.putString(key, values.getJSONObject(key).getString("value")) }
            editor.commit()
        }
        json.optString(SELECTION_COLOR).takeIf { it.isNotEmpty() }?.let {
            androidx.preference.PreferenceManager.getDefaultSharedPreferences(context).edit().putString(SELECTION_COLOR, it).commit()
        }
    }

    // All text: GamesViewModeStore and HomeTileSizeStore.
    private val MORE_FILES = listOf("games_view_mode", "home_tile_size")
    private const val SELECTION_COLOR = "selection_color"

    // Kids mode being on would lock the device; the PSP files are here or not.
    private val DEVICE_KEYS = setOf(com.swordfish.lemuroid.app.shared.KidsMode.KEY, "ppsspp_assets_version_key")
}
