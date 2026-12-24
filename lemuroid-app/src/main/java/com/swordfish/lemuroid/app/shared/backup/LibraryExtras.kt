package com.swordfish.lemuroid.app.shared.backup

import android.content.Context
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyles
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import org.json.JSONArray
import org.json.JSONObject

/**
 * Favorites and cartridge colors in the saves backup (owner, 2026-12-24), as "library.json".
 * Games are matched by system and ROM file name, so they carry over to another device or a fresh
 * install. Favorites for games not in the library yet are kept and set after the next scan.
 */
object LibraryExtras {
    const val ENTRY = "library.json"
    private const val CARTRIDGE_PREFS = "cartridge_styles"
    private const val PREFS = "library_extras"
    private const val PENDING_FAVORITES = "pending_favorites"

    private fun key(
        systemId: String,
        fileName: String,
    ) = "$systemId/$fileName"

    suspend fun export(
        context: Context,
        db: RetrogradeDatabase,
    ): ByteArray {
        val favorites =
            db.gameDao().selectAll().filter { it.isFavorite }.map { key(it.systemId, it.fileName) }
        val cartridges = JSONObject()
        context.getSharedPreferences(CARTRIDGE_PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (v is String) cartridges.put(k, v)
        }
        return JSONObject()
            .put("favorites", JSONArray(favorites))
            .put("cartridges", cartridges)
            .toString(2)
            .toByteArray()
    }

    /** Returns how many favorites and cartridge colors were in the backup. */
    suspend fun import(
        context: Context,
        db: RetrogradeDatabase,
        data: ByteArray,
    ): Pair<Int, Int> {
        val json = JSONObject(String(data))
        val cartridges = json.optJSONObject("cartridges") ?: JSONObject()
        val editor = context.getSharedPreferences(CARTRIDGE_PREFS, Context.MODE_PRIVATE).edit()
        cartridges.keys().forEach { k -> editor.putString(k, cartridges.getString(k)) }
        editor.commit()
        CartridgeStyles.reload(context)

        val favorites = json.optJSONArray("favorites") ?: JSONArray()
        val keys = (0 until favorites.length()).map { favorites.getString(it) }.toSet()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pending = prefs.getStringSet(PENDING_FAVORITES, emptySet()).orEmpty() + keys
        prefs.edit().putStringSet(PENDING_FAVORITES, pending).commit()
        applyPending(context, db)
        return keys.size to cartridges.length()
    }

    /** Sets the imported favorites on the games now in the library; the rest wait for a scan. */
    suspend fun applyPending(
        context: Context,
        db: RetrogradeDatabase,
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pending = prefs.getStringSet(PENDING_FAVORITES, emptySet()).orEmpty()
        if (pending.isEmpty()) return
        val matched = db.gameDao().selectAll().filter { key(it.systemId, it.fileName) in pending }
        val toFavor = matched.filter { !it.isFavorite }.map { it.copy(isFavorite = true) }
        if (toFavor.isNotEmpty()) db.gameDao().update(toFavor)
        val left = pending - matched.map { key(it.systemId, it.fileName) }.toSet()
        prefs.edit().putStringSet(PENDING_FAVORITES, left).apply()
    }
}
