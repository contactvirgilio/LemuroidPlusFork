package com.swordfish.lemuroid.metadata.libretrodb

import com.swordfish.lemuroid.common.kotlin.filterNullable
import com.swordfish.lemuroid.lib.library.ArcadeFolders
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.Paprium
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.metadata.GameMetadata
import com.swordfish.lemuroid.lib.library.metadata.GameMetadataProvider
import com.swordfish.lemuroid.lib.storage.StorageFile
import com.swordfish.lemuroid.lib.storage.scanner.DiscIdentifier
import com.swordfish.lemuroid.metadata.libretrodb.db.LibretroDBManager
import com.swordfish.lemuroid.metadata.libretrodb.db.LibretroDatabase
import com.swordfish.lemuroid.metadata.libretrodb.db.entity.LibretroRom
import timber.log.Timber
import java.util.Locale

class LibretroDBMetadataProvider(private val ovgdbManager: LibretroDBManager) :
    GameMetadataProvider {
    private val sortedSystemIds: List<String> by lazy {
        SystemID.values()
            .map { it.dbname }
            .sortedByDescending { it.length }
    }

    override fun scanStarted() = ovgdbManager.scanStarted()

    override fun scanFinished(unread: Set<String>) = ovgdbManager.scanFinished(unread)

    override fun retrieveByFolder(storageFile: StorageFile): GameMetadata? =
        findPs2ByFolder(storageFile) ?: findByFolderOnly(storageFile, SystemID.GC)

    override suspend fun retrieveMetadata(storageFile: StorageFile): GameMetadata? {
        val db = ovgdbManager.dbInstance

        Timber.d("Looking metadata for file: $storageFile")

        // Arcade BIOS/system sets (neogeo.zip, pgm.zip...) in an arcade folder are not games.
        if (isArcadeBiosInArcadeFolder(storageFile)) {
            Timber.d("Skipping arcade BIOS set: ${storageFile.name}")
            return null
        }

        val metadata =
            runCatching {
                findArcadeByFolder(storageFile, db)
                    ?: findPs2ByFolder(storageFile)
                    ?: findByFolderOnly(storageFile, SystemID.GC)
                    ?: findPaprium(storageFile)
                    ?: findByCRC(storageFile, db)
                    ?: findBySerial(storageFile, db)
                    ?: findByFilename(db, storageFile)
                    ?: findByPathAndFilename(db, storageFile)
                    ?: findByUniqueExtension(storageFile)
                    ?: findByKnownSystem(storageFile)
                    ?: findByPathAndSupportedExtension(storageFile)
                    ?: findByDiscName(storageFile)
            }.getOrElse {
                Timber.e("Error in retrieving $storageFile metadata: $it... Skipping.")
                null
            }

        metadata?.let { Timber.d("Metadata retrieved for item: $it") }

        return metadata
    }

    /** Paprium isn't in the libretro database; a ROM named like it is listed as a Genesis game. */
    private fun findPaprium(file: StorageFile): GameMetadata? {
        if (!Paprium.isPapriumRom(file.name)) return null
        return GameMetadata(
            name = "Paprium",
            romName = file.name,
            system = SystemID.GENESIS.dbname,
            developer = "WaterMelon",
        )
    }

    private fun convertToGameMetadata(rom: LibretroRom): GameMetadata {
        return GameMetadata(
            name = rom.name,
            romName = rom.romName,
            system = rom.system,
            developer = rom.developer,
        )
    }

    private suspend fun findByFilename(
        db: LibretroDatabase,
        file: StorageFile,
    ): GameMetadata? {
        return db.gameDao().findByFileName(file.name)
            .filterNullable { extractGameSystem(it).scanOptions.scanByFilename }
            ?.let { convertToGameMetadata(it) }
    }

    private suspend fun findByPathAndFilename(
        db: LibretroDatabase,
        file: StorageFile,
    ): GameMetadata? {
        // The same romset name can exist for several systems (e.g. FBNeo and MAME 2003-Plus):
        // check every entry, not just the first one.
        return db.gameDao().findAllByFileName(file.name)
            .filter { extractGameSystem(it).scanOptions.scanByPathAndFilename }
            .firstOrNull { parentContainsSystem(file.path, extractGameSystem(it).id.dbname) }
            ?.let { convertToGameMetadata(it) }
    }

    private fun isArcadeBiosInArcadeFolder(file: StorageFile): Boolean {
        if (!ArcadeFolders.isRomset(file.name) || !ArcadeFolders.isInArcadeFolder(file.path)) return false
        return ovgdbManager.arcadeTitles[file.name.lowercase()]?.startsWith(".") == true
    }

    /**
     * Cannoli-style arcade detection: every romset in an arcade folder is a game, whether or not
     * it is a merged, split or non-merged set. The libretro database decides the core and title
     * when it knows the set; otherwise FBNeo is used with the title from the arcade map.
     */
    private suspend fun findArcadeByFolder(
        file: StorageFile,
        db: LibretroDatabase,
    ): GameMetadata? {
        if (!ArcadeFolders.isRomset(file.name) || !ArcadeFolders.isInArcadeFolder(file.path)) return null

        val knownSets = db.gameDao().findAllByFileName(file.name)
        val fbneo = knownSets.firstOrNull { it.system == SystemID.FBNEO.dbname }
        val mame = knownSets.firstOrNull { it.system == SystemID.MAME2003PLUS.dbname }
        val preferred =
            if (ArcadeFolders.prefersMame(file.path)) {
                mame ?: fbneo
            } else {
                fbneo ?: mame
            }

        if (preferred != null) return convertToGameMetadata(preferred)

        return GameMetadata(
            name = ovgdbManager.arcadeTitles[file.name.lowercase()] ?: file.extensionlessName,
            romName = file.name,
            system = SystemID.FBNEO.dbname,
            developer = null,
        )
    }

    /** PS2 games are found by their folder: their file types are shared with PS1 and PSP. */
    private fun findPs2ByFolder(file: StorageFile): GameMetadata? {
        val ps2 = GameSystem.findById(SystemID.PS2.dbname)
        if (file.extension.lowercase(Locale.ROOT) !in ps2.supportedExtensions) return null
        if (!parentContainsSystem(file.path, SystemID.PS2.dbname)) return null
        return GameMetadata(
            name = file.extensionlessName,
            romName = file.name,
            system = SystemID.PS2.dbname,
            developer = null,
        )
    }

    /** Systems found only by their folder (GameCube: .iso is shared with other discs, .rvz with Wii). */
    private fun findByFolderOnly(
        file: StorageFile,
        systemID: SystemID,
    ): GameMetadata? {
        val system = GameSystem.findById(systemID.dbname)
        if (file.extension.lowercase(Locale.ROOT) !in system.supportedExtensions) return null
        if (!parentContainsSystem(file.path, systemID.dbname)) return null
        return GameMetadata(
            name = file.extensionlessName,
            romName = file.name,
            system = systemID.dbname,
            developer = null,
        )
    }

    private fun findByPathAndSupportedExtension(file: StorageFile): GameMetadata? {
        val system =
            sortedSystemIds
                .filter { parentContainsSystem(file.path, it) }
                .map { GameSystem.findById(it) }
                .filter { it.scanOptions.scanByPathAndSupportedExtensions }
                .firstOrNull { it.supportedExtensions.contains(file.extension) }

        return system?.let {
            GameMetadata(
                name = file.extensionlessName,
                romName = file.name,
                system = it.id.dbname,
                developer = null,
            )
        }
    }

    private fun parentContainsSystem(
        parent: String?,
        dbname: String,
    ): Boolean {
        val path = parent?.lowercase(Locale.ROOT) ?: return false
        // Short names ("gc") would match inside other words, so those count as whole folder names only.
        if (dbname !in WHOLE_NAME_ONLY && path.contains(dbname)) return true

        // Other common folder names for the system, matched as whole folder names only
        // (a bare "ps" inside "apps" or "psp" must not count).
        val aliases = SYSTEM_FOLDER_ALIASES[dbname] ?: return false
        return path.split('/', '\\', ':').any { it.trim() in aliases }
    }

    private suspend fun findByCRC(
        file: StorageFile,
        db: LibretroDatabase,
    ): GameMetadata? {
        if (file.crc == null || file.crc == "0") return null
        return file.crc?.let { crc32 -> db.gameDao().findByCRC(crc32) }
            ?.let { convertToGameMetadata(it) }
    }

    private suspend fun findBySerial(
        file: StorageFile,
        db: LibretroDatabase,
    ): GameMetadata? {
        val serial = file.serial ?: return null
        val system = file.systemID
        // A compressed disc in its system's folder keeps its file name as title, as it always did.
        if (isCompressedDisc(file) && system != null && parentContainsSystem(file.path, system.dbname)) return null
        db.gameDao().findBySerial(serial)?.let { return convertToGameMetadata(it) }
        if (system != SystemID.PSX) return null
        return ovgdbManager.morePsxTitles[serial]?.let { GameMetadata(name = it, romName = file.name, system = SystemID.PSX.dbname, developer = null) }
    }

    private fun isCompressedDisc(file: StorageFile) = file.extension.lowercase(Locale.ROOT) in DiscIdentifier.COMPRESSED

    /**
     * A disc that couldn't be read, in a folder that doesn't tell the system: by its name, if only one
     * system it can be has a game called that (376 GameCube games are on the PS2 too). The others wait
     * for an answer, see UnsureDiscs.
     */
    private fun findByDiscName(file: StorageFile): GameMetadata? {
        val extension = file.extension.lowercase(Locale.ROOT)
        if (file.systemID != null || extension !in DISC_EXTENSIONS) return null
        val possible =
            (file.discSystems ?: SYSTEMS_WITH_DISCS).filter { extension in GameSystem.findById(it.dbname).supportedExtensions }
        if (possible.isEmpty()) return null
        val named = ovgdbManager.systemsWithDisc(DiscTitles.key(file.extensionlessName))
        // Without a known name, only what the disc itself left open is worth a question.
        val choices = possible.filter { it.dbname in named }.ifEmpty { if (file.discSystems != null) possible else emptyList() }
        val system =
            choices.singleOrNull()
                ?: ovgdbManager.answerForDisc(file.name)?.takeIf { it in choices }
                ?: return null.also { if (choices.size > 1) ovgdbManager.askAboutDisc(file, choices) }
        return GameMetadata(name = file.extensionlessName, romName = file.name, system = system.dbname, developer = null)
    }

    private fun findByKnownSystem(file: StorageFile): GameMetadata? {
        if (file.systemID == null) return null
        // A kind of file its emulator doesn't open (a PSP game as .chd).
        if (isCompressedDisc(file) && file.extension.lowercase(Locale.ROOT) !in GameSystem.findById(file.systemID!!.dbname).supportedExtensions) return null

        return GameMetadata(
            name = file.extensionlessName,
            romName = file.name,
            system = file.systemID!!.dbname,
            developer = null,
        )
    }

    private fun findByUniqueExtension(file: StorageFile): GameMetadata? {
        val system = GameSystem.findByUniqueFileExtension(file.extension)

        if (system?.scanOptions?.scanByUniqueExtension == false) {
            return null
        }

        val result =
            system?.let {
                GameMetadata(
                    name = file.extensionlessName,
                    romName = file.name,
                    system = it.id.dbname,
                    developer = null,
                )
            }

        return result
    }

    private fun extractGameSystem(rom: LibretroRom): GameSystem {
        return GameSystem.findById(rom.system!!)
    }

    companion object {
        private val SYSTEMS_WITH_DISCS = listOf(SystemID.PSX, SystemID.PS2, SystemID.PSP, SystemID.SEGACD, SystemID.GC)

        // Not .bin: cartridge games have it too.
        private val DISC_EXTENSIONS = setOf("chd", "cso", "zso", "ciso", "rvz", "gcz", "wia", "iso", "gcm")

        /** Folder names recognized for systems that are detected by folder ("psx" works anywhere in the path). */
        private val WHOLE_NAME_ONLY = setOf(SystemID.GC.dbname)

        private val SYSTEM_FOLDER_ALIASES =
            mapOf(
                SystemID.GC.dbname to
                    setOf(
                        "gc",
                        "gcn",
                        "gamecube",
                        "game cube",
                        "nintendo gamecube",
                        "nintendo - gamecube",
                        "dolphin",
                    ),
                SystemID.PS2.dbname to
                    setOf(
                        "playstation2",
                        "playstation 2",
                        "sony playstation 2",
                        "sony - playstation 2",
                        "pcsx2",
                        "armsx2",
                    ),
                SystemID.PSX.dbname to
                    setOf(
                        "ps",
                        "ps1",
                        "psone",
                        "ps one",
                        "playstation",
                        "playstation 1",
                        "sony playstation",
                        "sony - playstation",
                    ),
            )
    }
}
