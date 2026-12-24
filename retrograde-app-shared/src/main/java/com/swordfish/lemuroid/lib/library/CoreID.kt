package com.swordfish.lemuroid.lib.library

import android.content.SharedPreferences
import com.swordfish.lemuroid.lib.core.CoreUpdater
import com.swordfish.lemuroid.lib.core.assetsmanager.NoAssetsManager
import com.swordfish.lemuroid.lib.core.assetsmanager.PPSSPPAssetsManager
import com.swordfish.lemuroid.lib.storage.DirectoriesManager

enum class CoreID(
    val coreName: String,
    val coreDisplayName: String,
    val libretroFileName: String,
) {
    STELLA(
        "stella",
        "Stella",
        "libstella_libretro_android.so",
    ),
    FCEUMM(
        "fceumm",
        "FCEUmm",
        "libfceumm_libretro_android.so",
    ),
    MESEN(
        "mesen",
        "Mesen",
        "libmesen_libretro_android.so",
    ),
    SNES9X(
        "snes9x",
        "Snes9x",
        "libsnes9x_libretro_android.so",
    ),
    BSNES(
        "bsnes",
        "bsnes",
        "libbsnes_libretro_android.so",
    ),
    GENESIS_PLUS_GX(
        "genesis_plus_gx",
        "Genesis Plus GX",
        "libgenesis_plus_gx_libretro_android.so",
    ),

    // Genesis Plus GX build with support for Paprium's cartridge. Used only for that game (see Paprium).
    GENESIS_PLUS_GX_PAPRIUM(
        "genesis_plus_gx_paprium",
        "Genesis Plus GX (Paprium)",
        "libgenesis_plus_gx_paprium_libretro_android.so",
    ),
    GAMBATTE(
        "gambatte",
        "Gambatte",
        "libgambatte_libretro_android.so",
    ),
    SAMEBOY(
        "sameboy",
        "SameBoy",
        "libsameboy_libretro_android.so",
    ),
    MGBA(
        "mgba",
        "mGBA",
        "libmgba_libretro_android.so",
    ),
    GPSP(
        "gpsp",
        "gpSP",
        "libgpsp_libretro_android.so",
    ),
    PICODRIVE(
        "picodrive",
        "PicoDrive",
        "libpicodrive_libretro_android.so",
    ),
    MUPEN64_PLUS_NEXT(
        "mupen64plus_next_gles3",
        "Mupen64Plus",
        "libmupen64plus_next_gles3_libretro_android.so",
    ),
    PCSX_REARMED(
        "pcsx_rearmed",
        "PCSXReARMed",
        "libpcsx_rearmed_libretro_android.so",
    ),
    SWANSTATION(
        "swanstation",
        "SwanStation",
        "libswanstation_libretro_android.so",
    ),
    PPSSPP(
        "ppsspp",
        "PPSSPP",
        "libppsspp_libretro_android.so",
    ),
    FBNEO(
        "fbneo",
        "FBNeo",
        "libfbneo_libretro_android.so",
    ),
    MAME2003PLUS(
        "mame2003_plus",
        "MAME2003 Plus",
        "libmame2003_plus_libretro_android.so",
    ),
    DESMUME(
        "desmume",
        "DeSmuME",
        "libdesmume_libretro_android.so",
    ),
    MELONDS(
        "melonds",
        "MelonDS",
        "libmelonds_libretro_android.so",
    ),
    HANDY(
        "handy",
        "Handy",
        "libhandy_libretro_android.so",
    ),
    MEDNAFEN_PCE_FAST(
        "mednafen_pce_fast",
        "PCEFast",
        "libmednafen_pce_fast_libretro_android.so",
    ),
    PROSYSTEM(
        "prosystem",
        "ProSystem",
        "libprosystem_libretro_android.so",
    ),
    MEDNAFEN_NGP(
        "mednafen_ngp",
        "Mednafen NGP",
        "libmednafen_ngp_libretro_android.so",
    ),
    MEDNAFEN_WSWAN(
        "mednafen_wswan",
        "Beetle Cygne",
        "libmednafen_wswan_libretro_android.so",
    ),
    CITRA(
        "citra",
        "Citra",
        "libcitra_libretro_android.so",
    ),

    /** Azahar (maintained Citra successor), from its GitHub release; default for 3DS (owner, 2026-11-26). */
    AZAHAR(
        "azahar",
        "Azahar",
        "libazahar_libretro_android.so",
    ),
    /** ARMSX2 (PS2, PCSX2 fork for ARM64, GPLv3), from the libretro build server; a test (owner, 2026-12-16). */
    ARMSX2(
        "armsx2",
        "ARMSX2",
        "libarmsx2_libretro_android.so",
    ),
    /** Dolphin (GameCube, GPL-2.0+, by the Dolphin team), libretro port from the libretro build server; a test (owner, 2026-12-18). */
    DOLPHIN(
        "dolphin",
        "Dolphin",
        "libdolphin_libretro_android.so",
    ),
    /** ParaLLEl N64 (GPL-2.0, libretro), Vulkan ParaLLEl-RDP, from the libretro build server; a test (owner, 2026-12-24). */
    PARALLEL_N64(
        "parallel_n64",
        "ParaLLEl N64",
        "libparallel_n64_libretro_android.so",
    ),
    DOSBOX_PURE(
        "dosbox_pure",
        "DosBox Pure",
        "libdosbox_pure_libretro_android.so",
    ),
    ;

    companion object {
        fun getAssetManager(coreID: CoreID): AssetsManager {
            return when (coreID) {
                PPSSPP -> PPSSPPAssetsManager()
                else -> NoAssetsManager()
            }
        }
    }

    interface AssetsManager {
        suspend fun retrieveAssetsIfNeeded(
            coreUpdaterApi: CoreUpdater.CoreManagerApi,
            directoriesManager: DirectoriesManager,
            sharedPreferences: SharedPreferences,
        )

        suspend fun clearAssets(directoriesManager: DirectoriesManager)
    }
}

fun findByName(query: String): CoreID? = CoreID.values().firstOrNull { it.coreName == query }
