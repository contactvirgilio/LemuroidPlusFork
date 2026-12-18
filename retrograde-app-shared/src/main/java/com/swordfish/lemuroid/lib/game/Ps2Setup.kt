package com.swordfish.lemuroid.lib.game

import android.content.Context
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import timber.log.Timber
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Gets the ARMSX2 core's files ready before a PS2 game starts (PS2 test, owner, 2026-12-16).
 *
 * The core looks in system/pcsx2/bios for a BIOS and in system/pcsx2/resources for its own data.
 * - BIOS: the player's own dump, taken from Lemuroid/bios (any folder inside it). A PS2 BIOS image
 *   is exactly 4 MB; files next to it with the same name (.nvm, .mec, .rom1...) come along.
 * - Resources: shipped in the app (from the ARMSX2 sources, GPLv3) and unpacked once.
 */
object Ps2Setup {
    private const val BIOS_SIZE = 4L * 1024 * 1024
    private const val RESOURCES_ASSET = "armsx2-resources.zip"
    private const val RESOURCES_MARKER = ".lemuroid-resources-2"

    /** Returns null when ready, or the reason the game can't start. */
    fun prepare(
        context: Context,
        directoriesManager: DirectoriesManager,
    ): String? {
        val root = File(directoriesManager.getSystemDirectory(), "pcsx2")
        val biosDir = File(root, "bios").apply { mkdirs() }
        runCatching { copyBios(directoriesManager, biosDir) }.onFailure { Timber.e(it, "PS2 BIOS copy failed") }
        runCatching { unpackResources(context, File(root, "resources")) }.onFailure { Timber.e(it, "PS2 resources failed") }
        runCatching { linkMemoryCards(context, File(root, "memcards")) }.onFailure { Timber.e(it, "PS2 memory cards failed") }

        val hasBios = biosDir.listFiles()?.any { it.isFile && it.length() == BIOS_SIZE } == true
        return if (hasBios) null else "PS2 BIOS (Lemuroid/bios)"
    }

    /**
     * PS2 memory cards live in Lemuroid/saves/ps2, where the player can see and back them up
     * (owner, 2026-12-18). The core still looks in system/pcsx2/memcards, so that folder becomes a
     * link to the public one; cards already there are moved over first (a card already in the public
     * folder is kept, and the private copy is kept next to it as "<name>.old").
     */
    private fun linkMemoryCards(
        context: Context,
        private: File,
    ) {
        if (!DirectoriesManager.hasPublicStorageAccess(context)) return
        val public = File(DirectoriesManager.getPublicRootDirectory(), "saves/ps2")
        if (!public.isDirectory && !public.mkdirs()) return
        val linked = runCatching { android.system.Os.readlink(private.absolutePath) }.getOrNull()
        if (linked == public.absolutePath) return

        if (linked == null && private.isDirectory) {
            private.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                val target = File(public, file.name)
                val destination = if (target.exists()) File(public, file.name + ".old") else target
                file.copyTo(destination, overwrite = true)
                Timber.i("PS2 memory card moved: ${file.name} -> ${destination.name}")
            }
            private.deleteRecursively()
        } else if (linked != null) {
            private.delete()
        }
        val ok = runCatching { android.system.Os.symlink(public.absolutePath, private.absolutePath) }.isSuccess
        if (ok) {
            Timber.i("PS2 memory cards now in ${public.absolutePath}")
        } else {
            // No link possible here: put the cards back where the core looks, so nothing goes missing.
            private.mkdirs()
            public.listFiles()?.filter { it.isFile && !it.name.endsWith(".old") }?.forEach { it.copyTo(File(private, it.name), overwrite = true) }
            Timber.e("PS2 memory cards: link failed, kept in ${private.absolutePath}")
        }
    }

    private fun copyBios(
        directoriesManager: DirectoriesManager,
        biosDir: File,
    ) {
        val source = directoriesManager.getPublicBiosDirectory() ?: return
        val images = source.walkTopDown().filter { it.isFile && it.length() == BIOS_SIZE }.toList()
        images.forEach { image ->
            val base = image.nameWithoutExtension
            image.parentFile?.listFiles()
                ?.filter { it.isFile && it.nameWithoutExtension == base && it.length() <= BIOS_SIZE }
                ?.forEach { file ->
                    val target = File(biosDir, file.name)
                    if (!target.exists() || target.length() != file.length()) {
                        file.copyTo(target, overwrite = true)
                        Timber.i("PS2 BIOS file copied: ${file.name}")
                    }
                }
        }
    }

    private fun unpackResources(
        context: Context,
        target: File,
    ) {
        if (File(target, RESOURCES_MARKER).exists()) return
        val stream = runCatching { context.assets.open(RESOURCES_ASSET) }.getOrNull() ?: return
        target.mkdirs()
        val rootPath = target.canonicalPath + File.separator
        ZipInputStream(stream.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                // The zip holds "resources/...": strip that first folder.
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
        File(target, RESOURCES_MARKER).createNewFile()
    }
}
