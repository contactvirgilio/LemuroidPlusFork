package com.swordfish.lemuroid.app.shared.backup

import android.content.Context
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyles
import com.swordfish.lemuroid.lib.library.DiscNames
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import org.json.JSONArray
import org.json.JSONObject

/**
 * What the library knows about games besides the files, for the backup: "library.json" with favorites,
 * custom names, cartridge colors and the Kids mode colors, and "last_played.json" (owner, 2026-12-24 and
 * 2026-12-30). Games are matched by system and ROM file name, so it carries over to another device or a
 * fresh install. What is about games not in the library yet is kept and set after the next scan.
 */
object LibraryExtras {
    const val ENTRY = "library.json"
    const val LAST_PLAYED_ENTRY = "last_played.json"
    private const val CARTRIDGE_PREFS = "cartridge_styles"
    private const val KIDS_PREFS = "kids_colors"
    private const val PREFS = "library_extras"
    private const val PENDING_FAVORITES = "pending_favorites"
    private const val PENDING_NAMES = "pending_names"
    private const val PENDING_LAST_PLAYED = "pending_last_played"

    suspend fun export(
        context: Context,
        db: RetrogradeDatabase,
    ): ByteArray {
        val games = db.gameDao().selectAll()
        val names = JSONObject()
        games.forEach { game -> game.customName?.let { names.put(game.settingsKey(), it) } }
        val cartridges = JSONObject()
        prefs(context, CARTRIDGE_PREFS).all.forEach { (k, v) -> if (v is String) cartridges.put(k, v) }
        val kids = JSONObject()
        prefs(context, KIDS_PREFS).all.forEach { (k, v) -> if (v is Int) kids.put(k, v) }
        return JSONObject()
            .put("favorites", JSONArray(games.filter { it.isFavorite }.map { it.settingsKey() }))
            .put("names", names)
            .put("cartridges", cartridges)
            .put("kidsColors", kids)
            .toString(2)
            .toByteArray()
    }

    suspend fun exportLastPlayed(db: RetrogradeDatabase): ByteArray {
        val json = JSONObject()
        db.gameDao().selectAll().forEach { game -> game.lastPlayedAt?.let { json.put(game.settingsKey(), it) } }
        return json.toString(2).toByteArray()
    }

    /** Adds what is in the backup to what is there. Returns how many things it held. */
    suspend fun import(
        context: Context,
        db: RetrogradeDatabase,
        data: ByteArray,
    ): Int {
        val json = JSONObject(String(data))
        val cartridges = json.optJSONObject("cartridges") ?: JSONObject()
        val editor = prefs(context, CARTRIDGE_PREFS).edit()
        cartridges.keys().forEach { k -> editor.putString(k, cartridges.getString(k)) }
        editor.commit()
        CartridgeStyles.reload(context)

        val kids = json.optJSONObject("kidsColors") ?: JSONObject()
        val kidsEditor = prefs(context, KIDS_PREFS).edit()
        kids.keys().forEach { k -> kidsEditor.putInt(k, kids.getInt(k)) }
        kidsEditor.commit()

        val favorites = json.optJSONArray("favorites") ?: JSONArray()
        val keys = (0 until favorites.length()).map { favorites.getString(it) }.toSet()
        val names = json.optJSONObject("names") ?: JSONObject()
        val waiting = prefs(context, PREFS)
        waiting.edit()
            .putStringSet(PENDING_FAVORITES, waiting.getStringSet(PENDING_FAVORITES, emptySet()).orEmpty() + keys)
            .putString(PENDING_NAMES, merged(waiting.getString(PENDING_NAMES, null), names).toString())
            .commit()
        applyPending(context, db)
        return keys.size + names.length() + cartridges.length() + kids.length()
    }

    suspend fun importLastPlayed(
        context: Context,
        db: RetrogradeDatabase,
        data: ByteArray,
    ): Int {
        val json = JSONObject(String(data))
        val waiting = prefs(context, PREFS)
        waiting.edit()
            .putString(PENDING_LAST_PLAYED, merged(waiting.getString(PENDING_LAST_PLAYED, null), json).toString())
            .commit()
        applyPending(context, db)
        return json.length()
    }

    /** Sets what was imported on the games now in the library; the rest waits for a scan. */
    suspend fun applyPending(
        context: Context,
        db: RetrogradeDatabase,
    ) {
        val waiting = prefs(context, PREFS)
        val favorites = waiting.getStringSet(PENDING_FAVORITES, emptySet()).orEmpty()
        val names = merged(waiting.getString(PENDING_NAMES, null))
        val lastPlayed = merged(waiting.getString(PENDING_LAST_PLAYED, null))
        val wanted = favorites + names.keys().asSequence() + lastPlayed.keys().asSequence()
        if (wanted.isEmpty()) return

        val games = db.gameDao().selectAll().associateBy { it.settingsKey() }
        val changed = LinkedHashMap<String, Game>()
        val done = HashSet<String>()
        wanted.forEach { key ->
            val found = gameKeyFor(key, games.keys) ?: return@forEach
            val game = changed[found] ?: games.getValue(found)
            val updated =
                game.copy(
                    isFavorite = game.isFavorite || key in favorites,
                    // A name given here stays.
                    customName = game.customName ?: names.optString(key).takeIf { it.isNotBlank() },
                    lastPlayedAt = listOfNotNull(game.lastPlayedAt, lastPlayed.optLong(key).takeIf { it > 0 }).maxOrNull(),
                )
            if (updated != games.getValue(found)) changed[found] = updated
            done += key
        }
        if (changed.isNotEmpty()) db.gameDao().update(changed.values.toList())
        done.forEach {
            names.remove(it)
            lastPlayed.remove(it)
        }
        waiting.edit()
            .putStringSet(PENDING_FAVORITES, favorites - done)
            .putString(PENDING_NAMES, names.toString())
            .putString(PENDING_LAST_PLAYED, lastPlayed.toString())
            .apply()
    }

    /** The game itself, or the one its disc is part of by now. */
    private fun gameKeyFor(
        key: String,
        games: Set<String>,
    ): String? {
        if (key in games) return key
        val playlist = DiscNames.playlistFor(key.substringAfter('/')) ?: return null
        return "${key.substringBefore('/')}/$playlist".takeIf { it in games }
    }

    private fun merged(
        first: String?,
        second: JSONObject = JSONObject(),
    ): JSONObject {
        val all = runCatching { JSONObject(first ?: "{}") }.getOrDefault(JSONObject())
        second.keys().forEach { all.put(it, second.get(it)) }
        return all
    }

    private fun prefs(
        context: Context,
        name: String,
    ) = context.getSharedPreferences(name, Context.MODE_PRIVATE)
}
