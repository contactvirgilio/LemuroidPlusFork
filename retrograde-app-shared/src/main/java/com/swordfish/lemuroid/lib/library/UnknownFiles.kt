package com.swordfish.lemuroid.lib.library

import android.content.Context
import com.swordfish.lemuroid.lib.storage.BaseStorageFile

/**
 * Files in the games folders that turned out to be neither a game nor a BIOS, so a scan doesn't read
 * them whole again each time (owner, 2026-12-30). One that changes is looked at again, and all of them
 * are after an app update, which may know more games, or when scanning by hand.
 */
class UnknownFiles(context: Context) {
    private val app = context.applicationContext
    private val prefs by lazy { app.getSharedPreferences(FILE, Context.MODE_PRIVATE) }

    /** From the file's address to its [mark]. */
    fun load(): Map<String, String> {
        if (prefs.getLong(UPDATED_KEY, 0L) != appUpdated()) return emptyMap()
        val files = HashMap<String, String>()
        prefs.all.forEach { (key, value) -> if (value is String) files[key] = value }
        return files
    }

    fun save(files: Map<String, String>) {
        if (prefs.contains(UPDATED_KEY) && files == load()) return
        val editor = prefs.edit().clear().putLong(UPDATED_KEY, appUpdated())
        files.forEach { (uri, mark) -> editor.putString(uri, mark) }
        editor.apply()
    }

    private fun appUpdated(): Long =
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime }.getOrDefault(-1L)

    companion object {
        private const val FILE = "unknown_files"
        private const val UPDATED_KEY = "app_updated"

        /** What tells that a file changed, or null when its date isn't known. */
        fun mark(file: BaseStorageFile): String? = if (file.lastModified > 0) "${file.size}:${file.lastModified}" else null
    }
}
