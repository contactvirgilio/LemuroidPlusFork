package com.swordfish.lemuroid.lib.core

import com.swordfish.lemuroid.lib.library.CoreID

/**
 * Lemuroid Plus: three simple presets for the heavier systems (owner, 2026-12-19): Performance,
 * Balanced (default) and Quality. Each sets a group of the core's own options; any option the player
 * changed by hand keeps their value.
 */
object CorePresets {
    const val KEY = "lemuroidplus_preset"
    const val PERFORMANCE = "Performance"
    const val BALANCED = "Balanced"
    const val QUALITY = "Quality"
    val VALUES = listOf(PERFORMANCE, BALANCED, QUALITY)
    const val DEFAULT = BALANCED

    fun optionsFor(
        coreID: CoreID,
        preset: String,
    ): Map<String, String> = PRESETS[coreID]?.get(preset) ?: emptyMap()

    private val PRESETS: Map<CoreID, Map<String, Map<String, String>>> =
        mapOf(
            // PS2 (ARMSX2)
            CoreID.ARMSX2 to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "armsx2_upscale" to "1x",
                            "armsx2_blending_accuracy" to "Minimum",
                            "armsx2_mipmapping" to "disabled",
                            "armsx2_trilinear_filtering" to "Off",
                            "armsx2_anisotropic_filtering" to "0",
                            "armsx2_hw_download_mode" to "Unsynchronized",
                            "armsx2_ee_cycle_skip" to "mild",
                        ),
                    BALANCED to
                        mapOf(
                            "armsx2_upscale" to "1x",
                            "armsx2_blending_accuracy" to "Basic",
                            "armsx2_mipmapping" to "enabled",
                            "armsx2_trilinear_filtering" to "Automatic",
                            "armsx2_anisotropic_filtering" to "0",
                            // Accurate (the core's default): skipping the wait can leave the screen
                            // black after loading a state (owner, 2026-12-19).
                            "armsx2_hw_download_mode" to "Accurate",
                            "armsx2_ee_cycle_skip" to "disabled",
                        ),
                    QUALITY to
                        mapOf(
                            "armsx2_upscale" to "2x",
                            "armsx2_blending_accuracy" to "High",
                            "armsx2_mipmapping" to "enabled",
                            "armsx2_trilinear_filtering" to "Trilinear (PS2)",
                            "armsx2_anisotropic_filtering" to "4",
                            "armsx2_hw_download_mode" to "Accurate",
                            "armsx2_ee_cycle_skip" to "disabled",
                        ),
                ),
            // GameCube (Dolphin)
            CoreID.DOLPHIN to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "dolphin_efb_scale" to "1",
                            "dolphin_shader_compilation_mode" to "3",
                            "dolphin_wait_for_shaders" to "disabled",
                            "dolphin_texture_cache_accuracy" to "128",
                            "dolphin_fast_depth_calculation" to "enabled",
                            "dolphin_efb_to_texture" to "enabled",
                            "dolphin_dsp_hle" to "enabled",
                            "dolphin_max_anisotropy" to "0",
                        ),
                    BALANCED to
                        mapOf(
                            "dolphin_efb_scale" to "1",
                            "dolphin_shader_compilation_mode" to "2",
                            "dolphin_wait_for_shaders" to "disabled",
                            "dolphin_texture_cache_accuracy" to "128",
                            "dolphin_fast_depth_calculation" to "enabled",
                            "dolphin_efb_to_texture" to "enabled",
                            "dolphin_dsp_hle" to "enabled",
                            "dolphin_max_anisotropy" to "0",
                        ),
                    QUALITY to
                        mapOf(
                            "dolphin_efb_scale" to "2",
                            "dolphin_shader_compilation_mode" to "2",
                            "dolphin_wait_for_shaders" to "enabled",
                            "dolphin_texture_cache_accuracy" to "512",
                            "dolphin_fast_depth_calculation" to "disabled",
                            "dolphin_efb_to_texture" to "enabled",
                            "dolphin_dsp_hle" to "enabled",
                            "dolphin_max_anisotropy" to "2",
                        ),
                ),
            // N64 (Mupen64Plus-Next, GLideN64). A native resolution factor replaces the fixed size.
            CoreID.MUPEN64_PLUS_NEXT to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "mupen64plus-43screensize" to "320x240",
                            "mupen64plus-EnableNativeResFactor" to "0",
                            "mupen64plus-BilinearMode" to "standard",
                            "mupen64plus-MultiSampling" to "0",
                            "mupen64plus-txFilterMode" to "None",
                            "mupen64plus-txEnhancementMode" to "None",
                        ),
                    BALANCED to
                        mapOf(
                            "mupen64plus-43screensize" to "640x480",
                            "mupen64plus-EnableNativeResFactor" to "0",
                            "mupen64plus-BilinearMode" to "standard",
                            "mupen64plus-MultiSampling" to "0",
                            "mupen64plus-txFilterMode" to "None",
                            "mupen64plus-txEnhancementMode" to "None",
                        ),
                    QUALITY to
                        mapOf(
                            "mupen64plus-43screensize" to "640x480",
                            "mupen64plus-EnableNativeResFactor" to "2",
                            "mupen64plus-BilinearMode" to "3point",
                            "mupen64plus-MultiSampling" to "0",
                            "mupen64plus-txFilterMode" to "None",
                            "mupen64plus-txEnhancementMode" to "None",
                        ),
                ),
            // PS1 (SwanStation). Performance and Balanced keep the software renderer (as before);
            // Quality switches to the hardware renderer for 2x resolution and PGXP (straight 3D).
            CoreID.SWANSTATION to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "swanstation_GPU_Renderer" to "Software",
                            "swanstation_GPU_UseThread" to "true",
                            "swanstation_GPU_TrueColor" to "false",
                        ),
                    BALANCED to
                        mapOf(
                            "swanstation_GPU_Renderer" to "Software",
                            "swanstation_GPU_UseThread" to "true",
                            "swanstation_GPU_TrueColor" to "false",
                        ),
                    QUALITY to
                        mapOf(
                            // Vulkan: "Auto" picked OpenGL, which showed only a black screen
                            // (owner's RPC, 2026-12-19).
                            "swanstation_GPU_Renderer" to "Vulkan",
                            "swanstation_GPU_ResolutionScale" to "2",
                            "swanstation_GPU_TrueColor" to "true",
                            "swanstation_GPU_ScaledDithering" to "true",
                            "swanstation_GPU_TextureFilter" to "Bilinear",
                            "swanstation_GPU_PGXPEnable" to "true",
                            "swanstation_GPU_PGXPTextureCorrection" to "true",
                            "swanstation_GPU_PGXPCulling" to "true",
                        ),
                ),
            // SNES (bsnes). HD Mode 7 needs the fast PPU, so it stays on.
            CoreID.BSNES to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "bsnes_ppu_fast" to "ON",
                            "bsnes_dsp_fast" to "ON",
                            "bsnes_coprocessor_delayed_sync" to "ON",
                            "bsnes_coprocessor_prefer_hle" to "ON",
                            "bsnes_mode7_scale" to "1x",
                        ),
                    BALANCED to
                        mapOf(
                            "bsnes_ppu_fast" to "ON",
                            "bsnes_dsp_fast" to "ON",
                            "bsnes_coprocessor_delayed_sync" to "OFF",
                            "bsnes_coprocessor_prefer_hle" to "ON",
                            "bsnes_mode7_scale" to "1x",
                        ),
                    QUALITY to
                        mapOf(
                            "bsnes_ppu_fast" to "ON",
                            "bsnes_dsp_fast" to "OFF",
                            "bsnes_coprocessor_delayed_sync" to "OFF",
                            "bsnes_coprocessor_prefer_hle" to "ON",
                            "bsnes_mode7_scale" to "2x",
                            "bsnes_mode7_perspective" to "ON",
                        ),
                ),
            // PSP (PPSSPP)
            CoreID.PPSSPP to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "ppsspp_internal_resolution" to "480x272",
                            "ppsspp_texture_scaling_level" to "disabled",
                            "ppsspp_texture_anisotropic_filtering" to "disabled",
                            "ppsspp_texture_filtering" to "Auto",
                            "ppsspp_auto_frameskip" to "enabled",
                        ),
                    BALANCED to
                        mapOf(
                            "ppsspp_internal_resolution" to "960x544",
                            "ppsspp_texture_scaling_level" to "disabled",
                            "ppsspp_texture_anisotropic_filtering" to "4x",
                            "ppsspp_texture_filtering" to "Auto",
                            "ppsspp_auto_frameskip" to "disabled",
                        ),
                    QUALITY to
                        mapOf(
                            "ppsspp_internal_resolution" to "1440x816",
                            "ppsspp_texture_scaling_level" to "disabled",
                            "ppsspp_texture_anisotropic_filtering" to "16x",
                            "ppsspp_texture_filtering" to "Auto max quality",
                            "ppsspp_auto_frameskip" to "disabled",
                        ),
                ),
            // DS (DeSmuME, software renderer)
            CoreID.DESMUME to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "desmume_internal_resolution" to "256x192",
                            "desmume_frameskip" to "2",
                            "desmume_gfx_edgemark" to "disabled",
                            "desmume_advanced_timing" to "disabled",
                        ),
                    BALANCED to
                        mapOf(
                            "desmume_internal_resolution" to "256x192",
                            "desmume_frameskip" to "1",
                            "desmume_gfx_edgemark" to "enabled",
                            "desmume_advanced_timing" to "enabled",
                        ),
                    QUALITY to
                        mapOf(
                            "desmume_internal_resolution" to "512x384",
                            "desmume_frameskip" to "0",
                            "desmume_gfx_edgemark" to "enabled",
                            "desmume_advanced_timing" to "enabled",
                        ),
                ),
            // 3DS (Azahar)
            CoreID.AZAHAR to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "citra_resolution_factor" to "1",
                            "citra_shaders_accurate_mul" to "disabled",
                        ),
                    BALANCED to
                        mapOf(
                            "citra_resolution_factor" to "1",
                            "citra_shaders_accurate_mul" to "enabled",
                        ),
                    QUALITY to
                        mapOf(
                            "citra_resolution_factor" to "2",
                            "citra_shaders_accurate_mul" to "enabled",
                        ),
                ),
            // PS1 (PCSX ReARMed)
            CoreID.PCSX_REARMED to
                mapOf(
                    PERFORMANCE to
                        mapOf(
                            "pcsx_rearmed_neon_enhancement_enable" to "disabled",
                            "pcsx_rearmed_dithering" to "disabled",
                        ),
                    BALANCED to
                        mapOf(
                            "pcsx_rearmed_neon_enhancement_enable" to "disabled",
                            "pcsx_rearmed_dithering" to "enabled",
                        ),
                    QUALITY to
                        mapOf(
                            "pcsx_rearmed_neon_enhancement_enable" to "enabled",
                            "pcsx_rearmed_neon_enhancement_no_main" to "enabled",
                            "pcsx_rearmed_dithering" to "enabled",
                        ),
                ),
        )
}
