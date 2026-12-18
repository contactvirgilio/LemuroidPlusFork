package com.swordfish.lemuroid.lib.game

import android.content.Context
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import timber.log.Timber
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Gets Dolphin's files ready before a GameCube game starts (GameCube test, owner, 2026-12-18).
 *
 * Dolphin reads its own data (game fixes, fonts, shaders) from system/dolphin-emu/Sys. That folder
 * ships in the app (from the Dolphin sources, GPL-2.0+, by the Dolphin team) and is unpacked once
 * per app version of the data. No BIOS is needed: Dolphin starts GameCube games directly.
 */
object GcSetup {
    private const val SYS_ASSET = "dolphin-sys.zip"
    private const val SYS_MARKER = ".lemuroid-sys-1"

    /** Returns null when ready, or the reason the game can't start. */
    fun prepare(
        context: Context,
        directoriesManager: DirectoriesManager,
    ): String? {
        val sys = File(directoriesManager.getSystemDirectory(), "dolphin-emu/Sys")
        runCatching { unpackSys(context, sys) }.onFailure { Timber.e(it, "GameCube Sys files failed") }
        return if (File(sys, SYS_MARKER).exists()) null else "GameCube data files (reinstall the app)"
    }

    private fun unpackSys(
        context: Context,
        target: File,
    ) {
        if (File(target, SYS_MARKER).exists()) return
        val stream = runCatching { context.assets.open(SYS_ASSET) }.getOrNull() ?: return
        target.deleteRecursively()
        target.mkdirs()
        val rootPath = target.canonicalPath + File.separator
        ZipInputStream(stream.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                // The zip holds "Sys/...": strip that first folder.
                val relative = entry.name.substringAfter('/', "")
                if (relative.isNotEmpty()) {
                    val out = File(target, relative)
                    if (out.canonicalPath.startsWith(rootPath)) {
                        if (entry.isDirectory) {
                            out.mkdirs()
                        } else {
                            out.parentFile?.mkdirs()
                            out.outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
                entry = zip.nextEntry
            }
        }
        File(target, SYS_MARKER).createNewFile()
    }
}
