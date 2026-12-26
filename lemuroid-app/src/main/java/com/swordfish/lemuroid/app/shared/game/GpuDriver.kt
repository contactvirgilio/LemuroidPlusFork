package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import com.swordfish.lemuroid.lib.core.CoreVariable
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Custom Vulkan driver for Adreno GPUs (owner, 2026-12-18), loaded by LibretroDroid through
 * libadrenotools. Only Vulkan games use it; if it can't load, the device driver is used.
 *
 * - "Turnip": ARMSX2 Turnip, the Adreno 6xx/7xx/8xx Vulkan driver built by the ARMSX2 project
 *   (bmdhacks, github.com/bmdhacks/armsx2-turnip, Mesa, MIT). Ships in the app.
 * - Each driver .zip in Lemuroid/drivers (adrenotools packs) is its own choice, "file:<name>.zip",
 *   shown by the name in its meta.json (owner, 2026-12-26: scroll through the drivers in the menu).
 *   A game whose driver file is gone uses the device driver.
 * - "Custom": older choice, the newest .zip in that folder (still read for games set before).
 *
 * Android only loads driver code from the app's own storage, so the chosen pack is unpacked to
 * files/gpu_drivers/<name>/ and LibretroDroid is told where it is through app-side variables.
 */
object GpuDriver {
    const val DEVICE = "Device"
    const val TURNIP = "Turnip"
    const val CUSTOM = "Custom"
    val VALUES = listOf(DEVICE, TURNIP, CUSTOM)
    const val PACK_PREFIX = "file:"

    /** The choices to cycle through in the game menu: device, Turnip, then each driver pack. */
    fun values(context: Context): List<String> = listOf(DEVICE, TURNIP) + packs(context).map { PACK_PREFIX + it.name }

    /** "Custom" (older builds) means the newest pack: shown as that pack. */
    fun normalize(
        context: Context,
        value: String?,
    ): String? = if (value == CUSTOM) packs(context).maxByOrNull { it.lastModified() }?.let { PACK_PREFIX + it.name } else value

    /** Menu name of a pack choice: its meta.json name (and version), else the file name. */
    fun label(
        context: Context,
        value: String,
    ): String {
        val fileName = value.removePrefix(PACK_PREFIX)
        val zip = folder(context)?.let { File(it, fileName) }
        val cacheKey = "$fileName:${zip?.length()}:${zip?.lastModified()}"
        labels[cacheKey]?.let { return it }
        return readLabel(fileName, zip).also { labels[cacheKey] = it }
    }

    /** Reads every pack's name ahead, off the main thread, so the menu never opens a .zip. */
    fun warmLabels(context: Context) {
        packs(context).forEach { label(context, PACK_PREFIX + it.name) }
    }

    // The menu asks for names on every redraw: each pack's meta.json is read once.
    private val labels = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun readLabel(
        fileName: String,
        zip: File?,
    ): String {
        val meta =
            zip?.takeIf { it.isFile }?.let { file ->
                runCatching {
                    java.util.zip.ZipFile(file).use { z ->
                        val entry = z.entries().asSequence().firstOrNull { it.name.substringAfterLast('/') == "meta.json" } ?: return@use null
                        JSONObject(z.getInputStream(entry).bufferedReader().readText())
                    }
                }.getOrNull()
            }
        val name = meta?.optString("name")?.takeIf { it.isNotBlank() }
        val version = meta?.optString("driverVersion")?.takeIf { it.isNotBlank() }
        return when {
            name == null -> fileName.removeSuffix(".zip").removeSuffix(".ZIP")
            version == null || name.contains(version) -> name
            else -> "$name $version"
        }
    }

    private fun folder(context: Context): File? =
        if (DirectoriesManager.hasPublicStorageAccess(context)) {
            File(DirectoriesManager.getPublicRootDirectory(), "drivers").apply { mkdirs() }
        } else {
            null
        }

    private fun packs(context: Context): List<File> =
        folder(context)?.listFiles()?.filter { it.isFile && it.extension.equals("zip", true) }?.sortedBy { it.name.lowercase() }.orEmpty()

    private const val TURNIP_ASSET = "gpu-drivers/turnip.zip"

    /** The variables to add for this game, or none when it uses the device driver. */
    fun variables(
        context: Context,
        coreVariables: List<CoreVariable>,
    ): List<CoreVariable> {
        val choice = coreVariables.firstOrNull { it.key == GameSystem.LP_DRIVER_KEY }?.value ?: DEVICE
        if (choice == DEVICE) return emptyList()
        val driver = runCatching { prepare(context, choice) }.onFailure { Timber.e(it, "GPU driver $choice failed") }.getOrNull()
        if (driver == null) {
            Timber.w("GPU driver $choice not available, using the device driver")
            return emptyList()
        }
        val (dir, lib) = driver
        Timber.i("GPU driver $choice: ${dir.absolutePath}/$lib")
        val tmp = File(context.cacheDir, "gpu_driver_tmp").apply { mkdirs() }
        return listOf(
            CoreVariable("lemuroidplus_driver_dir", dir.absolutePath + "/"),
            CoreVariable("lemuroidplus_driver_lib", lib),
            CoreVariable("lemuroidplus_native_dir", context.applicationInfo.nativeLibraryDir + "/"),
            CoreVariable("lemuroidplus_tmp_dir", tmp.absolutePath + "/"),
        )
    }

    private fun prepare(
        context: Context,
        choice: String,
    ): Pair<File, String>? {
        val root = File(context.filesDir, "gpu_drivers")
        return when (choice) {
            TURNIP -> {
                // Unpacked again after each app update, which may bring a newer driver.
                val updated = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)
                unpack(File(root, "turnip"), "asset:$updated") { context.assets.open(TURNIP_ASSET) }
            }
            else -> {
                val zip =
                    when {
                        choice == CUSTOM -> packs(context).maxByOrNull { it.lastModified() }
                        choice.startsWith(PACK_PREFIX) -> folder(context)?.let { File(it, choice.removePrefix(PACK_PREFIX)) }?.takeIf { it.isFile }
                        else -> null
                    } ?: return null
                // One folder per pack, so switching between drivers doesn't unpack them again.
                val dir = File(root, "pack-" + zip.name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                unpack(dir, "${zip.name}:${zip.length()}:${zip.lastModified()}") { zip.inputStream() }
            }
        }
    }

    /** Unpacks a driver pack once per version; returns its folder and the driver library name. */
    private fun unpack(
        target: File,
        stamp: String,
        open: () -> InputStream,
    ): Pair<File, String>? {
        val marker = File(target, ".lemuroid-driver")
        if (!marker.exists() || marker.readText() != stamp) {
            target.deleteRecursively()
            target.mkdirs()
            val rootPath = target.canonicalPath + File.separator
            ZipInputStream(open().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    // Flatten: driver packs keep the .so and meta.json at the top, some in a folder.
                    val name = entry.name.substringAfterLast('/')
                    if (!entry.isDirectory && name.isNotEmpty()) {
                        val out = File(target, name)
                        if (out.canonicalPath.startsWith(rootPath)) out.outputStream().use { zip.copyTo(it) }
                    }
                    entry = zip.nextEntry
                }
            }
            marker.writeText(stamp)
        }
        val meta = File(target, "meta.json")
        val fromMeta =
            runCatching { JSONObject(meta.readText()).optString("libraryName") }.getOrNull()
                ?.takeIf { it.isNotBlank() && File(target, it).isFile }
        val lib = fromMeta ?: target.listFiles()?.firstOrNull { it.name.endsWith(".so") && it.name.contains("vulkan") }?.name
            ?: target.listFiles()?.firstOrNull { it.name.endsWith(".so") }?.name
        return lib?.let { target to it }
    }
}
