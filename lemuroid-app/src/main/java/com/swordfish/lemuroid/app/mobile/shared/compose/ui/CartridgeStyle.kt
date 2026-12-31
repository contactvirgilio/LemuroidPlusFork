package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlin.random.Random

/** Predefined cartridge colors. The first 8 keep their indexes so saved colors stay the same. */
/**
 * Cartridge colours (owner, 2026-12-24): 18 plain colours and 18 specials (fades, patterns, effects).
 * Saved as "p<index><finish>"; older saves used the 2026-12-03 list of 16 and are mapped through
 * [LEGACY].
 */
object CartridgePalette {
    val paints: List<CartridgePaint> =
        listOf(
            // Colours
            CartridgePaint(PaintKind.SOLID, Color(0xFFD63C3C)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFEC8428)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFF2D02E)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF2E9E4E)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF1FA8A0)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF5AB8F0)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF2F4FC8)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF8C50D2)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFF07AB8)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF8A5A34)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF2B2B2E)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFE9E0C8)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF8FE3C0)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF8E1E3A)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFB9A2E8)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFF4806A)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF1F5A32)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFD42A9A)),
            // Specials
            CartridgePaint(PaintKind.FADE, Color(0xFFF2A03C), Color(0xFFE0508C)),
            CartridgePaint(PaintKind.FADE, Color(0xFF2CC8C0), Color(0xFF2F4FC8)),
            CartridgePaint(PaintKind.FADE, Color(0xFFF2D02E), Color(0xFFD63C3C)),
            CartridgePaint(PaintKind.GALAXY, Color(0xFF243A73), Color(0xFF8C50D2)),
            CartridgePaint(PaintKind.DIAGONAL, Color(0xFFB8E03C), Color(0xFF2E9E4E)),
            CartridgePaint(PaintKind.SPLIT, Color(0xFFB83232), Color(0xFFE9E0C8)),
            CartridgePaint(PaintKind.RAINBOW, Color(0xFFD63C3C), Color(0xFF8C50D2)),
            CartridgePaint(PaintKind.HOLO, Color(0xFF8FE3E8), Color(0xFFF07AB8)),
            CartridgePaint(PaintKind.CAMO, Color(0xFF4A6A32), Color(0xFF2A2418)),
            CartridgePaint(PaintKind.LAVA, Color(0xFF2A0A08), Color(0xFFFF6A1A)),
            CartridgePaint(PaintKind.MARBLE, Color(0xFFF0ECE4), Color(0xFF5A6478)),
            CartridgePaint(PaintKind.CANDY, Color(0xFFF0F0EC), Color(0xFFE0405A)),
            CartridgePaint(PaintKind.CHECKER, Color(0xFF1E1E22), Color(0xFFF2D02E)),
            CartridgePaint(PaintKind.DOTS, Color(0xFF5AB8F0), Color(0xFFFFFFFF)),
            CartridgePaint(PaintKind.DMG, Color(0xFF306230), Color(0xFF9BBC0F)),
            CartridgePaint(PaintKind.CHROME, Color(0xFF8C9096), Color(0xFFEDEFF2)),
            CartridgePaint(PaintKind.NEON, Color(0xFF39FF88), Color(0xFFDCFFEB)),
            CartridgePaint(PaintKind.GLITCH, Color(0xFF2AE0FF), Color(0xFFFF2A8A)),
            // Shades (owner, 2026-12-27; Auxio Plus palettes)
            CartridgePaint(PaintKind.SOLID, Color(0xFF1E2A5A)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF5A1420)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF6B7A2A)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFC99700)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFFFB088)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFE5989B)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF6F1D5E)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF52606D)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFB8BEC6)),
            CartridgePaint(PaintKind.SOLID, Color(0xFFF2F2EE)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF08C8C4)),
            CartridgePaint(PaintKind.SOLID, Color(0xFF3A3AC4)),
            // Two Tone (owner, 2026-12-27; Auxio Plus palettes)
            CartridgePaint(PaintKind.BANDS, Color(0xFF4361EE), Color(0xFFF72585), listOf(Color(0xFF4361EE), Color(0xFFF72585))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF1B4332), Color(0xFFE63946), listOf(Color(0xFF1B4332), Color(0xFFE63946))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF14213D), Color(0xFFFCA311), listOf(Color(0xFF14213D), Color(0xFFFCA311))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF2F3E46), Color(0xFFF4ACB7), listOf(Color(0xFF2F3E46), Color(0xFFF4ACB7))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF264653), Color(0xFFE9C46A), listOf(Color(0xFF264653), Color(0xFFE9C46A))),
            CartridgePaint(PaintKind.BANDS, Color(0xFFC9184A), Color(0xFFFFE5EC), listOf(Color(0xFFC9184A), Color(0xFFFFE5EC))),
            // Three Tone (owner, 2026-12-27; Auxio Plus palettes)
            CartridgePaint(PaintKind.BANDS, Color(0xFF006600), Color(0xFFFFCC00), listOf(Color(0xFF006600), Color(0xFFD7141A), Color(0xFFFFCC00))),
            CartridgePaint(PaintKind.BANDS, Color(0xFFFF71CE), Color(0xFF01CDFE), listOf(Color(0xFFFF71CE), Color(0xFFB967FF), Color(0xFF01CDFE))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF9D0208), Color(0xFFFFF3B0), listOf(Color(0xFF9D0208), Color(0xFFF48C06), Color(0xFFFFF3B0))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF0B1D51), Color(0xFF00A896), listOf(Color(0xFF0B1D51), Color(0xFF0E6BA8), Color(0xFF00A896))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF8A5A34), Color(0xFFF2E6C8), listOf(Color(0xFF8A5A34), Color(0xFFF07AB8), Color(0xFFF2E6C8))),
            CartridgePaint(PaintKind.BANDS, Color(0xFFD63C3C), Color(0xFF2F4FC8), listOf(Color(0xFFD63C3C), Color(0xFFF2D02E), Color(0xFF2F4FC8))),
            // Tones (owner, 2026-12-27; Auxio Plus palettes)
            CartridgePaint(PaintKind.BANDS, Color(0xFF2F4FC8), Color(0xFF8DA9F0), listOf(Color(0xFF2F4FC8), Color(0xFF8DA9F0))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF1F5A32), Color(0xFF6EC88A), listOf(Color(0xFF1F5A32), Color(0xFF6EC88A))),
            CartridgePaint(PaintKind.BANDS, Color(0xFFC9184A), Color(0xFFFF8FAB), listOf(Color(0xFFC9184A), Color(0xFFFF8FAB))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF7B0828), Color(0xFFFF8A80), listOf(Color(0xFF7B0828), Color(0xFFC1121F), Color(0xFFFF8A80))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF240046), Color(0xFFE0AAFF), listOf(Color(0xFF240046), Color(0xFF7B2CBF), Color(0xFFE0AAFF))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF05445E), Color(0xFFD4F1F4), listOf(Color(0xFF05445E), Color(0xFF189AB4), Color(0xFFD4F1F4))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF1F2933), Color(0xFF9FB3C8), listOf(Color(0xFF1F2933), Color(0xFF52606D), Color(0xFF9FB3C8))),
            CartridgePaint(PaintKind.BANDS, Color(0xFF5C3D00), Color(0xFFFFE8A3), listOf(Color(0xFF5C3D00), Color(0xFFE3A008), Color(0xFFFFE8A3))),
            // Gradients (owner, 2026-12-27; Auxio Plus palettes)
            CartridgePaint(PaintKind.STOPS, Color(0xFFFF5C8A), Color(0xFFFFC2D4), listOf(Color(0xFFFF5C8A), Color(0xFFFFC2D4))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFB4572A), Color(0xFFF2B48A), listOf(Color(0xFFB4572A), Color(0xFFF2B48A))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF3A3AC4), Color(0xFFA8B8FF), listOf(Color(0xFF3A3AC4), Color(0xFFA8B8FF))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF0B6E4F), Color(0xFFB8F2E6), listOf(Color(0xFF0B6E4F), Color(0xFF08D9D6), Color(0xFFB8F2E6))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF03045E), Color(0xFF90E0EF), listOf(Color(0xFF03045E), Color(0xFF0096C7), Color(0xFF90E0EF))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF1A0000), Color(0xFFFFB703), listOf(Color(0xFF1A0000), Color(0xFFC1121F), Color(0xFFFFB703))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF03071E), Color(0xFF4CC9F0), listOf(Color(0xFF03071E), Color(0xFF3A0CA3), Color(0xFF4CC9F0))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF3C1E6E), Color(0xFFE8DAFF), listOf(Color(0xFF3C1E6E), Color(0xFF9D7BD8), Color(0xFFE8DAFF))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF000004), Color(0xFFFCFDBF), listOf(Color(0xFF000004), Color(0xFF8C2981), Color(0xFFFE9F6D), Color(0xFFFCFDBF))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF020024), Color(0xFFF5FFB0), listOf(Color(0xFF020024), Color(0xFF0B3D91), Color(0xFF00A6A6), Color(0xFFF5FFB0))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFFF6F61), Color(0xFFFFE5B4), listOf(Color(0xFFFF6F61), Color(0xFFFFB088), Color(0xFFFFE5B4))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF0D1B2A), Color(0xFFE0E1DD), listOf(Color(0xFF0D1B2A), Color(0xFF415A77), Color(0xFFE0E1DD))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF2D0A12), Color(0xFFE5989B), listOf(Color(0xFF2D0A12), Color(0xFF8C1C3A), Color(0xFFE5989B))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF0B2545), Color(0xFFEEF4ED), listOf(Color(0xFF0B2545), Color(0xFF8DA9C4), Color(0xFFEEF4ED))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF240046), Color(0xFFE0AAFF), listOf(Color(0xFF240046), Color(0xFF7B2CBF), Color(0xFFE0AAFF))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF05445E), Color(0xFFD4F1F4), listOf(Color(0xFF05445E), Color(0xFF189AB4), Color(0xFFD4F1F4))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF3B0A45), Color(0xFFF7B2E6), listOf(Color(0xFF3B0A45), Color(0xFFC13C9D), Color(0xFFF7B2E6))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF7F2B00), Color(0xFFFFD166), listOf(Color(0xFF7F2B00), Color(0xFFFF7A00), Color(0xFFFFD166))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF2E0F4F), Color(0xFFD96AA7), listOf(Color(0xFF2E0F4F), Color(0xFF0F6E8C), Color(0xFF3FBF7F), Color(0xFFD96AA7))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF0B0033), Color(0xFFFFE74C), listOf(Color(0xFF0B0033), Color(0xFF35A7FF), Color(0xFFFF5964), Color(0xFFFFE74C))),
            // Two-color gradients (owner, 2026-12-28); some take a step in between to stay clean in the middle.
            CartridgePaint(PaintKind.STOPS, Color(0xFF7A3FF2), Color(0xFFFF6FB5), listOf(Color(0xFF7A3FF2), Color(0xFFFF6FB5))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF2563EB), Color(0xFFA855F7), listOf(Color(0xFF2563EB), Color(0xFFA855F7))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF22D3EE), Color(0xFF1D4ED8), listOf(Color(0xFF22D3EE), Color(0xFF1D4ED8))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFA0FFD6), Color(0xFF0A6B70), listOf(Color(0xFFA0FFD6), Color(0xFF2AD4BC), Color(0xFF0A6B70))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFC6F135), Color(0xFF0D9488), listOf(Color(0xFFC6F135), Color(0xFF0D9488))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFFFD93D), Color(0xFFFF5D8F), listOf(Color(0xFFFFD93D), Color(0xFFFF5D8F))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFFFA62B), Color(0xFFC81D25), listOf(Color(0xFFFFA62B), Color(0xFFC81D25))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFFFA274), Color(0xFF8A35D0), listOf(Color(0xFFFFA274), Color(0xFFF2609C), Color(0xFF8A35D0))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFEF233C), Color(0xFF5A189A), listOf(Color(0xFFEF233C), Color(0xFF5A189A))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFFF9ECF), Color(0xFF6EC6FF), listOf(Color(0xFFFF9ECF), Color(0xFF6EC6FF))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFFFB400), Color(0xFF08080A), listOf(Color(0xFFFFB400), Color(0xFFFF9800), Color(0xFF08080A))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFFF3B3B), Color(0xFF08080A), listOf(Color(0xFFFF3B3B), Color(0xFFE3122B), Color(0xFF08080A))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF3A86FF), Color(0xFF0B0F1A), listOf(Color(0xFF3A86FF), Color(0xFF0B0F1A))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF38E07B), Color(0xFF0B1A12), listOf(Color(0xFF38E07B), Color(0xFF0B1A12))),
            CartridgePaint(PaintKind.STOPS, Color(0xFFB070F5), Color(0xFF66F0B8), listOf(Color(0xFFB070F5), Color(0xFF8FB8FA), Color(0xFF66F0B8))),
            CartridgePaint(PaintKind.STOPS, Color(0xFF1D2671), Color(0xFFF05A9D), listOf(Color(0xFF1D2671), Color(0xFFF05A9D))),
            // Moving (owner, 2026-12-31); the last five are made of blocks, for Tetris games.
            CartridgePaint(PaintKind.MOVING, Color(0xFF6A35D8), art = MovingArt.VORTEX),
            CartridgePaint(PaintKind.MOVING, Color(0xFF0A86A4), art = MovingArt.WHIRLPOOL),
            CartridgePaint(PaintKind.MOVING, Color(0xFFFF3D6E), art = MovingArt.LOLLIPOP),
            CartridgePaint(PaintKind.MOVING, Color(0xFFC73FA2), art = MovingArt.OIL),
            CartridgePaint(PaintKind.MOVING, Color(0xFF9BF6FF), art = MovingArt.CANDY_RIVER),
            CartridgePaint(PaintKind.MOVING, Color(0xFFF2BC3A), art = MovingArt.GOLD),
            CartridgePaint(PaintKind.MOVING, Color(0xFF92A8C0), art = MovingArt.MERCURY),
            CartridgePaint(PaintKind.MOVING, Color(0xFFF4F4F0), art = MovingArt.OP_ART),
            CartridgePaint(PaintKind.MOVING, Color(0xFFFF7A1F), art = MovingArt.LAVA_LAMP),
            CartridgePaint(PaintKind.MOVING, Color(0xFFFF2A8A), art = MovingArt.PLASMA),
            CartridgePaint(PaintKind.MOVING, Color(0xFFFF9A3D), art = MovingArt.KALEIDOSCOPE),
            CartridgePaint(PaintKind.MOVING, Color(0xFF35AED0), art = MovingArt.RIPPLES),
            CartridgePaint(PaintKind.MOVING, Color(0xFF4DF0A0), art = MovingArt.AURORA),
            CartridgePaint(PaintKind.MOVING, Color(0xFFFF7A1A), art = MovingArt.BLACK_HOLE),
            CartridgePaint(PaintKind.MOVING, Color(0xFF7A86D8), art = MovingArt.WARP),
            CartridgePaint(PaintKind.MOVING, Color(0xFF3AA8FF), art = MovingArt.COMET),
            CartridgePaint(PaintKind.MOVING, Color(0xFFF0540F), art = MovingArt.FIRE),
            CartridgePaint(PaintKind.MOVING, Color(0xFF2C8AB8), art = MovingArt.SEA),
            CartridgePaint(PaintKind.MOVING, Color(0xFF3B5674), art = MovingArt.RAIN),
            CartridgePaint(PaintKind.MOVING, Color(0xFF38406E), art = MovingArt.STORM),
            CartridgePaint(PaintKind.MOVING, Color(0xFF6A8CC0), art = MovingArt.SNOW),
            CartridgePaint(PaintKind.MOVING, Color(0xFFF9B8D4), art = MovingArt.PETALS),
            CartridgePaint(PaintKind.MOVING, Color(0xFF9ADF3A), art = MovingArt.FIREFLIES),
            CartridgePaint(PaintKind.MOVING, Color(0xFFFFD23F), art = MovingArt.FIREWORKS),
            CartridgePaint(PaintKind.MOVING, Color(0xFFE84A7A), art = MovingArt.SYNTHWAVE),
            CartridgePaint(PaintKind.MOVING, Color(0xFF2AD84A), art = MovingArt.CODE_RAIN),
            CartridgePaint(PaintKind.MOVING, Color(0xFF1FAE78), art = MovingArt.CIRCUIT),
            CartridgePaint(PaintKind.MOVING, Color(0xFFFF8A2A), art = MovingArt.SODA),
            CartridgePaint(PaintKind.MOVING, Color(0xFF3DFFA0), art = MovingArt.HEARTBEAT),
            CartridgePaint(PaintKind.MOVING, Color(0xFFB0B0BA), art = MovingArt.STATIC),
            CartridgePaint(PaintKind.MOVING, Color(0xFF5A58A0), art = MovingArt.BLOCK_RAIN),
            CartridgePaint(PaintKind.MOVING, Color(0xFF3AA0E0), art = MovingArt.LINE_CLEAR),
            CartridgePaint(PaintKind.MOVING, Color(0xFFF0A92E), art = MovingArt.BLOCK_TOWER),
            CartridgePaint(PaintKind.MOVING, Color(0xFF9A5CE8), art = MovingArt.BLOCK_SPIRAL),
            CartridgePaint(PaintKind.MOVING, Color(0xFF8FE0FF), art = MovingArt.NEON_BLOCKS),
            // In the mood of old games (139-147), and one for each genre (148-159).
            CartridgePaint(PaintKind.MOVING, Color(0xFFC8602A), art = MovingArt.DUNGEON),
            CartridgePaint(PaintKind.MOVING, Color(0xFFC83A7A), art = MovingArt.CRYSTAL),
            CartridgePaint(PaintKind.MOVING, Color(0xFFF08A7A), art = MovingArt.SKY_ISLANDS),
            CartridgePaint(PaintKind.MOVING, Color(0xFF6AA0C0), art = MovingArt.SNOW_RALLY),
            CartridgePaint(PaintKind.MOVING, Color(0xFFD83A8A), art = MovingArt.STAR_BATTLE),
            CartridgePaint(PaintKind.MOVING, Color(0xFF20E0D0), art = MovingArt.SPEED_TUNNEL),
            CartridgePaint(PaintKind.MOVING, Color(0xFF2F68C0), art = MovingArt.LOW_POLY_PLANET),
            CartridgePaint(PaintKind.MOVING, Color(0xFF5A6A58), art = MovingArt.DARK_HALLWAY),
            CartridgePaint(PaintKind.MOVING, Color(0xFF2AE08A), art = MovingArt.RADAR),
            CartridgePaint(PaintKind.MOVING, Color(0xFF5A34A0), art = MovingArt.GENRE_RPG),
            CartridgePaint(PaintKind.MOVING, Color(0xFF268A66), art = MovingArt.GENRE_ADVENTURE),
            CartridgePaint(PaintKind.MOVING, Color(0xFFEA661E), art = MovingArt.GENRE_ACTION),
            CartridgePaint(PaintKind.MOVING, Color(0xFFC02A34), art = MovingArt.GENRE_FIGHTING),
            CartridgePaint(PaintKind.MOVING, Color(0xFF0F68AE), art = MovingArt.GENRE_SHOOTERS),
            CartridgePaint(PaintKind.MOVING, Color(0xFF48A8E4), art = MovingArt.GENRE_PLATFORM),
            CartridgePaint(PaintKind.MOVING, Color(0xFFD87222), art = MovingArt.GENRE_PUZZLE),
            CartridgePaint(PaintKind.MOVING, Color(0xFF3F7A6A), art = MovingArt.GENRE_STRATEGY),
            CartridgePaint(PaintKind.MOVING, Color(0xFFE6B020), art = MovingArt.GENRE_RACING),
            CartridgePaint(PaintKind.MOVING, Color(0xFF329844), art = MovingArt.GENRE_SPORTS),
            CartridgePaint(PaintKind.MOVING, Color(0xFF221A30), art = MovingArt.GENRE_HORROR),
            CartridgePaint(PaintKind.MOVING, Color(0xFFD03698), art = MovingArt.GENRE_MUSIC),
        )

    /** The picker's sections, in order. */
    enum class Group { COLOURS, SHADES, TWO_TONE, THREE_TONE, TONES, GRADIENTS, SPECIALS, MOVING, GENRES, BLOCKS }

    /**
     * What each section shows, sorted by colour (owner, 2026-12-31): red, orange, yellow, green, teal,
     * blue, purple, pink, greys, then those of many colours. Only this order: a saved colour is its place
     * in [paints], so new ones go at the end there.
     */
    val groups: List<Pair<Group, List<Int>>> =
        listOf(
            Group.COLOURS to listOf(13, 0, 15, 9, 1, 2, 16, 3, 12, 4, 6, 5, 7, 14, 17, 8, 10, 11),
            Group.SHADES to listOf(37, 41, 40, 39, 38, 46, 36, 47, 42, 43, 44, 45),
            Group.TWO_TONE to listOf(49, 53, 50, 52, 48, 51),
            Group.THREE_TONE to listOf(59, 56, 54, 58, 57, 55),
            Group.TONES to listOf(63, 62, 67, 61, 65, 60, 64, 66),
            Group.GRADIENTS to
                listOf(
                    99, 80, 73, 94, 98, 85, 69, 78, 101, 92, 91, 71, 83, 100, 72, 90, 70, 81,
                    74, 89, 82, 84, 75, 88, 68, 79, 96, 95, 103, 93, 97, 102, 77, 86, 76, 87,
                ),
            Group.SPECIALS to listOf(23, 29, 18, 27, 20, 30, 26, 32, 22, 34, 19, 31, 21, 28, 33, 24, 25, 35),
            Group.MOVING to
                listOf(
                    106, 120, 112, 131, 139, 141, 109, 126, 129, 130, 147, 132, 144, 105, 115, 142, 121, 122, 145,
                    124, 123, 119, 118, 104, 125, 128, 143, 140, 146, 111, 110, 133, 108, 107, 113, 114, 116, 117, 127,
                ),
            Group.GENRES to listOf(151, 150, 154, 156, 157, 149, 155, 153, 152, 148, 159, 158),
            Group.BLOCKS to (134 until 139).toList(),
        )

    fun group(group: Group): List<Int> = groups.first { it.first == group }.second

    /** Base colour of each entry, for places that need a single colour (arcade, motion effects). */
    val colors: List<Color> = paints.map { it.base }

    /** Index in the 2026-12-03 list of 16 -> index here (removed colours go to the nearest one). */
    val LEGACY = intArrayOf(0, 1, 2, 3, 4, 6, 7, 8, 10, 10, 11, 6, 2, 33, 22, 7)
}

/** The disc's own look in its jewel case: dark base and light sheen (owner, 2026-12-18). */
enum class DiscLook(val base: FloatArray, val sheen: FloatArray) {
    SILVER(floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 0f, 0f)),
    PEARL_BLACK(floatArrayOf(22f, 22f, 26f), floatArrayOf(120f, 120f, 135f)),
    PS2_BLUE(floatArrayOf(40f, 28f, 128f), floatArrayOf(146f, 128f, 240f)),
}

/** How the plastic (or disc) looks. [code] is what is saved; matte and sparkly keep their old codes. */
enum class CartridgeFinish(val code: Char) {
    MATTE('m'),
    SPARKLY('s'),
    CLEAR('c'),
    METALLIC('t'),
    PEARL('p'),
    GLOW('g'),
    RAINBOW('r'),
    ;

    companion object {
        /**
         * Cartridges: plain colour, with Sparkly as an on/off switch (owner, 2026-12-03). Other finishes were
         * removed; a saved one is drawn plain. Discs: colour only.
         */
        val forCartridges = listOf(MATTE, SPARKLY)

        /** Discs only take a colour, no finish (owner, 2026-12-03). RAINBOW stays readable but unused. */
        val forDiscs = listOf(MATTE, SPARKLY)

        fun of(code: Char) = values().firstOrNull { it.code == code }
    }
}

/** A cartridge's chosen color ([color] indexes [CartridgePalette]) and finish. */
data class CartridgeStyle(val color: Int, val finish: CartridgeFinish) {
    fun encode(): String = "p$color${finish.code}"

    companion object {
        fun parse(text: String?): CartridgeStyle? {
            if (text == null || text.length < 2) return null
            val color =
                if (text.startsWith("p")) {
                    text.drop(1).dropLast(1).toIntOrNull() ?: return null
                } else {
                    // Saved before 2026-12-24: the old list of 16.
                    CartridgePalette.LEGACY.getOrNull(text.dropLast(1).toIntOrNull() ?: return null) ?: return null
                }
            if (color !in CartridgePalette.colors.indices) return null
            val finish = CartridgeFinish.of(text.last()) ?: return null
            return CartridgeStyle(color, finish)
        }
    }
}

/** The color each game's cartridge was given, kept on the device. Games without one stay as drawn. */
object CartridgeStyles {
    private const val PREFS = "cartridge_styles"

    private val styles = mutableStateMapOf<String, CartridgeStyle>()
    private var loaded = false

    // Same game after a rescan keeps its color: the key is the system and the file name.
    private fun key(game: Game) = "${game.systemId}/${game.fileName}"

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.forEach { (key, value) ->
            CartridgeStyle.parse(value as? String)?.let { styles[key] = it }
        }
    }

    /** Reads the colors again (after a backup import). */
    fun reload(context: Context) {
        loaded = false
        styles.clear()
        ensureLoaded(context)
    }

    fun get(game: Game): CartridgeStyle? = styles[key(game)]

    fun set(
        context: Context,
        game: Game,
        style: CartridgeStyle?,
    ) {
        ensureLoaded(context)
        val editor = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (style == null) {
            styles.remove(key(game))
            editor.remove(key(game))
        } else {
            styles[key(game)] = style
            editor.putString(key(game), style.encode())
        }
        editor.apply()
    }
}

@Composable
fun rememberCartridgeStyle(game: Game): CartridgeStyle? {
    val context = LocalContext.current
    remember { CartridgeStyles.ensureLoaded(context) }
    return CartridgeStyles.get(game)
}

/** A painted cartridge or disc: the picture, and a mask of the painted part (for moving effects). */
class PaintedMedia(val image: ImageBitmap, val mask: ImageBitmap)

/** The arcade parts that take a colour, found by their own colours (no extra pictures needed). */
object ArcadeAreas {
    const val NONE = 0
    const val STRIPES = 1
    const val BOARD = 2

    /** CPS stripes with no colour picked (test, owner, 2026-12-22). */
    val BONE = androidx.compose.ui.graphics.Color(0xFFE9E3D2)

    /**
     * How much of a CPS picture pixel is stripe (0..1): saturated pixels in the stripe band under
     * "HOME CONSOLIZER" (and its slanted end on the right), so edges blend smoothly.
     */
    fun stripeWeight(
        p: Int,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
    ): Float {
        if ((p ushr 24) <= 200) return 0f
        val fx = x / w.toFloat()
        val fy = y / h.toFloat()
        if (fx <= 0.1f || fx >= 0.96f) return 0f
        val inBand = (fy > 0.655f && fy < 0.8f) || (fx > 0.78f && fy > 0.57f && fy < 0.8f)
        if (!inBand) return 0f
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        val max = maxOf(r, g, b)
        val saturation = (max - minOf(r, g, b)) / 255f
        return ((saturation - 0.12f) / 0.3f).coerceIn(0f, 1f)
    }

    /** The JAMMA board's green. */
    fun isBoard(p: Int): Boolean {
        if ((p ushr 24) <= 200) return false
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        return g > r + 12 && g > b + 4
    }
}

/**
 * Paints a cartridge picture in a chosen color. Only the plastic shell changes (low-saturation
 * pixels outside the label); label, gold contacts, stickers and the like keep their pixels.
 * Discs ([disc]) paint the ring between the hub and the edge of the disc instead.
 */
object CartridgeRecolor {
    // Painted pictures, kept by size (owner, 2026-12-26: 24 pictures wasn't a screenful of random
    // colours, so scrolling kept repainting). About a sixth of the app's memory, at most 64 MB.
    private val cache =
        object : LruCache<String, PaintedMedia>(budget(6, 64)) {
            override fun sizeOf(
                key: String,
                value: PaintedMedia,
            ): Int = bytes(value.image) + if (value.mask === value.image) 0 else bytes(value.mask)
        }

    // The original pictures, decoded once instead of once per colour.
    private val sources =
        object : LruCache<Int, Bitmap>(budget(16, 24)) {
            override fun sizeOf(
                key: Int,
                value: Bitmap,
            ): Int = value.byteCount
        }

    private fun budget(
        part: Int,
        maxMb: Int,
    ): Int = minOf(Runtime.getRuntime().maxMemory() / part, maxMb * 1024L * 1024L).toInt()

    private fun bytes(image: ImageBitmap): Int = image.width * image.height * 4

    /** Already painted (no work): lets the screen show it at once and paint the rest in the background. */
    fun peekArcade(
        @DrawableRes res: Int,
        area: Int,
        style: CartridgeStyle?,
    ): ImageBitmap? = cache.get("arcade:$res:$area:${style?.encode()}")?.image

    fun peekShell(
        @DrawableRes res: Int,
        @DrawableRes labelRes: Int?,
        style: CartridgeStyle,
        disc: Boolean = false,
    ): PaintedMedia? = cache.get("shell:$res:${labelRes ?: 0}:${style.encode()}:$disc")

    fun peekDisc(
        @DrawableRes res: Int,
        look: DiscLook,
        case: CartridgeStyle?,
    ): ImageBitmap? = cache.get("disc:$res:$look:${case?.encode()}")?.image

    /**
     * Arcade pictures (owner, 2026-12-22). CPS: the label stripes are filled with the colour like
     * Paint's bucket (edges kept smooth); with no colour picked they are bone white (test). JAMMA
     * board: the green board takes the colour, keeping its chips and texture; no colour = as drawn.
     * Sparkly adds glints on the coloured part.
     */
    fun arcade(
        context: Context,
        @DrawableRes res: Int,
        area: Int,
        style: CartridgeStyle?,
    ): ImageBitmap {
        val key = "arcade:$res:$area:${style?.encode()}"
        cache.get(key)?.let { return it.image }
        val source = decodeBitmap(context, res)
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val color = style?.let { CartridgePalette.colors.getOrNull(it.color) }
        val painted = BooleanArray(w * h)
        if (area == ArcadeAreas.STRIPES) {
            val fill = color ?: ArcadeAreas.BONE
            val fr = fill.red * 255f
            val fg = fill.green * 255f
            val fb = fill.blue * 255f
            for (i in pixels.indices) {
                val p = pixels[i]
                val k = ArcadeAreas.stripeWeight(p, i % w, i / w, w, h)
                if (k <= 0f) continue
                val r = ((p shr 16) and 0xFF) * (1 - k) + fr * k
                val g = ((p shr 8) and 0xFF) * (1 - k) + fg * k
                val b = (p and 0xFF) * (1 - k) + fb * k
                pixels[i] = (p and (0xFF shl 24)) or (r.toInt().coerceIn(0, 255) shl 16) or
                    (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
                if (k > 0.5f) painted[i] = true
            }
        } else if (area == ArcadeAreas.BOARD && color != null) {
            val cr = color.red * 255f
            val cg = color.green * 255f
            val cb = color.blue * 255f
            for (i in pixels.indices) {
                val p = pixels[i]
                if (!ArcadeAreas.isBoard(p)) continue
                val l = (0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)) / 255f
                val k = 0.25f + 1.0f * l
                pixels[i] = (p and (0xFF shl 24)) or ((cr * k).toInt().coerceIn(0, 255) shl 16) or
                    ((cg * k).toInt().coerceIn(0, 255) shl 8) or (cb * k).toInt().coerceIn(0, 255)
                painted[i] = true
            }
        }
        if (style?.finish == CartridgeFinish.SPARKLY) {
            val random = Random(res * 31 + 13)
            for (i in pixels.indices) {
                if (!painted[i] || random.nextInt(55) != 0) continue
                brighten(pixels, i, intArrayOf(70, 110, 160)[random.nextInt(3)])
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        val image = out.asImageBitmap()
        cache.put(key, PaintedMedia(image, image))
        return image
    }

    fun shell(
        context: Context,
        @DrawableRes res: Int,
        @DrawableRes labelRes: Int?,
        style: CartridgeStyle,
        disc: Boolean = false,
    ): PaintedMedia {
        val key = "shell:$res:${labelRes ?: 0}:${style.encode()}:$disc"
        cache.get(key)?.let { return it }
        val painted = paint(context, res, labelRes, style, disc)
        cache.put(key, painted)
        return painted
    }

    /**
     * A disc in its jewel case (owner, 2026-12-18): the disc always has its system's look (PS1 pearl
     * black, PS2 blue-purple, Sega CD silver), and a chosen colour tints only the clear plastic case.
     */
    fun disc(
        context: Context,
        @DrawableRes res: Int,
        look: DiscLook,
        case: CartridgeStyle?,
    ): ImageBitmap {
        val key = "disc:$res:$look:${case?.encode()}"
        cache.get(key)?.let { return it.image }
        val source = decodeBitmap(context, res)
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val scale = discScale(res)
        val ring = discMask(w, h, scale)
        val cx = w * (398f / 720f)
        val cy = w * (315f / 720f)
        val discEdge = w * (268f / 720f) * scale

        if (look != DiscLook.SILVER) {
            // The disc's own light range, spread over dark base -> sheen, keeping a little of the
            // rainbow so it still looks like a pressed disc.
            val histogram = IntArray(256)
            var count = 0
            for (i in pixels.indices) {
                if (!ring[i]) continue
                val p = pixels[i]
                histogram[(((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3]++
                count++
            }
            var lo = 0
            var hi = 255
            var run = 0
            for (v in 0..255) {
                run += histogram[v]
                if (run >= count * 0.03) {
                    lo = v
                    break
                }
            }
            run = 0
            for (v in 255 downTo 0) {
                run += histogram[v]
                if (run >= count * 0.03) {
                    hi = v
                    break
                }
            }
            val range = (hi - lo).coerceAtLeast(1).toFloat()
            for (i in pixels.indices) {
                if (!ring[i]) continue
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val l = (r + g + b) / 3f
                val t = Math.pow(((l - lo) / range).coerceIn(0f, 1f).toDouble(), 1.6).toFloat()
                val nr = (look.base[0] * (1 - t) + look.sheen[0] * t + (r - l) * 0.6f).toInt().coerceIn(0, 255)
                val ng = (look.base[1] * (1 - t) + look.sheen[1] * t + (g - l) * 0.6f).toInt().coerceIn(0, 255)
                val nb = (look.base[2] * (1 - t) + look.sheen[2] * t + (b - l) * 0.6f).toInt().coerceIn(0, 255)
                pixels[i] = (p and (0xFF shl 24)) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        if (case != null) {
            // Owner, 2026-12-22 (final): only the case's spine insert (the dark band on the left)
            // takes the colour, as a printed card; the clear case and the disc stay as they are.
            // Sparkly adds glints on the spine.
            val paint = CartridgePalette.paints[case.color]
            val x0 = (w * 0.025f).toInt()
            val x1 = (w * 0.14f).toInt()
            val y0 = (h * 0.04f).toInt()
            // Stop above the case's bottom frame (row 602 of 637), or the colour shows under the case.
            val y1 = (h * 0.944f).toInt()
            val spine = BooleanArray(w * h)
            for (y in y0 until y1) {
                for (x in x0 until x1) {
                    val i = y * w + x
                    val p = pixels[i]
                    if ((p ushr 24) == 0) continue
                    val l = (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3
                    if (l < 110) spine[i] = true
                }
            }
            // Owner, 2026-12-22: the spine card borrows the cartridge label's mottled texture
            // ("like an oil spill"), turned to run down the spine, then shades it like a label.
            val texture = spineTexture(context, x1 - x0, y1 - y0)
            val lum = FloatArray(w * h)
            val histogram = IntArray(256)
            var count = 0
            for (y in y0 until y1) {
                for (x in x0 until x1) {
                    val i = y * w + x
                    if (!spine[i]) continue
                    val p = pixels[i]
                    val l = (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3f
                    val t = texture?.get((y - y0) * (x1 - x0) + (x - x0))?.toFloat() ?: l
                    lum[i] = t * 0.8f + l * 0.2f
                    histogram[lum[i].toInt().coerceIn(0, 255)]++
                    count++
                }
            }
            var lo = 0
            var hi = 255
            var run = 0
            for (v in 0..255) {
                run += histogram[v]
                if (run >= count * 0.03) {
                    lo = v
                    break
                }
            }
            run = 0
            for (v in 255 downTo 0) {
                run += histogram[v]
                if (run >= count * 0.03) {
                    hi = v
                    break
                }
            }
            val range = (hi - lo).coerceAtLeast(1).toFloat()
            val spanX = (x1 - x0).coerceAtLeast(1).toFloat()
            val spanY = (y1 - y0).coerceAtLeast(1).toFloat()
            for (i in pixels.indices) {
                if (!spine[i]) continue
                val t = ((lum[i] - lo) / range).coerceIn(0f, 1f)
                val x = i % w
                val y = i / w
                val rgb = paint.shade((x - x0) / spanX, (y - y0) / spanY, spanX / spanY, t, x, y)
                pixels[i] = (pixels[i] and (0xFF shl 24)) or (rgb and 0xFFFFFF)
            }
            if (case.finish == CartridgeFinish.SPARKLY) {
                val random = Random(res * 31 + 11)
                for (i in pixels.indices) {
                    if (!spine[i] || random.nextInt(55) != 0) continue
                    brighten(pixels, i, intArrayOf(70, 110, 160)[random.nextInt(3)])
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        val image = out.asImageBitmap()
        cache.put(key, PaintedMedia(image, image))
        return image
    }

    /** The Game Boy Color label's light pattern, turned upright and cut to a [width] x [height] strip. */
    private fun spineTexture(
        context: Context,
        width: Int,
        height: Int,
    ): IntArray? =
        runCatching {
            val cart = decodeBitmap(context, com.swordfish.lemuroid.R.drawable.media_gbc)
            val label =
                Bitmap.createScaledBitmap(
                    decodeBitmap(context, com.swordfish.lemuroid.R.drawable.media_gbc_label),
                    cart.width,
                    cart.height,
                    true,
                )
            var left = cart.width
            var top = cart.height
            var right = 0
            var bottom = 0
            for (y in 0 until cart.height) {
                for (x in 0 until cart.width) {
                    if ((label.getPixel(x, y) ushr 24) > 127) {
                        left = minOf(left, x)
                        right = maxOf(right, x)
                        top = minOf(top, y)
                        bottom = maxOf(bottom, y)
                    }
                }
            }
            val inset = 6
            val matrix = android.graphics.Matrix().apply { postRotate(90f) }
            val upright =
                Bitmap.createBitmap(
                    cart,
                    left + inset,
                    top + inset,
                    right - left - 2 * inset,
                    bottom - top - 2 * inset,
                    matrix,
                    true,
                )
            val stripWidth = (width * upright.height / height.toFloat()).toInt().coerceIn(1, upright.width)
            val strip = Bitmap.createBitmap(upright, (upright.width - stripWidth) / 2, 0, stripWidth, upright.height)
            val sized = Bitmap.createScaledBitmap(strip, width, height, true)
            val out = IntArray(width * height)
            sized.getPixels(out, 0, width, 0, 0, width, height)
            for (i in out.indices) {
                val p = out[i]
                out[i] = (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3
            }
            out
        }.getOrNull()

    /**
     * Labels with a second tone: every label pixel more than 6 away from the label's main shade
     * (and 12 pixels around it, the soft shadow at the join) takes the shade of the label pixel
     * mirrored across the nearest main-shade pixel in its column. [histogram] is rebuilt to match.
     */
    private fun evenOutLabel(
        lum: IntArray,
        label: BooleanArray,
        histogram: IntArray,
        w: Int,
        h: Int,
    ) {
        var peak = 0
        for (v in 1..255) if (histogram[v] > histogram[peak]) peak = v
        val off = BooleanArray(w * h)
        for (i in lum.indices) if (label[i] && kotlin.math.abs(lum[i] - peak) > 6) off[i] = true
        val spread = off.copyOf()
        for (i in lum.indices) {
            if (!off[i]) continue
            val x = i % w
            val y = i / w
            for (d in 1..12) {
                if (y - d >= 0) spread[(y - d) * w + x] = true
                if (y + d < h) spread[(y + d) * w + x] = true
            }
        }
        val source = lum.copyOf()
        val below = IntArray(h)
        val above = IntArray(h)
        for (x in 0 until w) {
            var next = -1
            for (y in h - 1 downTo 0) {
                val i = y * w + x
                if (label[i] && !spread[i]) next = y
                below[y] = next
            }
            var prev = -1
            for (y in 0 until h) {
                val i = y * w + x
                if (label[i] && !spread[i]) prev = y
                above[y] = prev
            }
            for (y in 0 until h) {
                val i = y * w + x
                if (!label[i] || !spread[i]) continue
                val anchor = if (below[y] >= 0) below[y] else above[y]
                if (anchor < 0) continue
                val mirror = 2 * anchor - y
                val m = mirror * w + x
                lum[i] = if (mirror in 0 until h && label[m] && !spread[m]) source[m] else source[anchor * w + x]
            }
        }
        java.util.Arrays.fill(histogram, 0)
        for (i in lum.indices) if (label[i]) histogram[lum[i].coerceIn(0, 255)]++
    }

    private fun decodeBitmap(
        context: Context,
        res: Int,
    ): Bitmap {
        sources.get(res)?.let { return it }
        val options =
            BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        return BitmapFactory.decodeResource(context.resources, res, options).also { sources.put(res, it) }
    }

    /** The disc ring in the jewel-case pictures (PS1, Sega CD), as fractions of the picture width. */
    /** GameCube's mini disc (8 cm) sits in the same case at two thirds of the size (owner, 2026-12-18). */
    private fun discScale(
        @DrawableRes res: Int,
    ): Float = if (res == com.swordfish.lemuroid.R.drawable.media_gc) 0.667f else 1f

    private fun discMask(
        w: Int,
        h: Int,
        scale: Float = 1f,
    ): BooleanArray {
        val cx = w * (398f / 720f)
        val cy = w * (315f / 720f)
        val outer = w * (266f / 720f) * scale
        val inner = w * (99f / 720f) * scale
        val mask = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val d2 = dx * dx + dy * dy
                mask[y * w + x] = d2 <= outer * outer && d2 >= inner * inner
            }
        }
        return mask
    }

    private fun paint(
        context: Context,
        res: Int,
        labelRes: Int?,
        style: CartridgeStyle,
        disc: Boolean,
    ): PaintedMedia {
        val source = decodeBitmap(context, res)
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val labelAlpha =
            labelRes?.let {
                val label = decodeBitmap(context, it)
                IntArray(w * h).also { out ->
                    if (label.width == w && label.height == h) label.getPixels(out, 0, w, 0, 0, w, h)
                }
            }

        val shell = if (disc) discMask(w, h, discScale(res)) else BooleanArray(w * h)
        val histogram = IntArray(256)
        var count = 0
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            if (!disc) {
                if ((p ushr 24) <= 200) continue
                if (labelAlpha != null) {
                    // Owner, 2026-12-22 (final): with a label, only the label takes the colour;
                    // the shell keeps its own plastic.
                    if ((labelAlpha[i] ushr 24) <= 127) continue
                } else if (maxOf(r, g, b) - minOf(r, g, b) >= 45) {
                    continue
                }
                shell[i] = true
            } else if (!shell[i]) {
                continue
            }
            histogram[(r + g + b) / 3]++
            count++
        }
        if (count == 0) {
            val image = source.asImageBitmap()
            return PaintedMedia(image, Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8).asImageBitmap())
        }

        // Stretch the shell's own light range over a dark-to-light ramp of the chosen color.
        // Labels are one area (owner, 2026-12-22): parts in another tone (the NDS and A7800 top
        // strips, the WSC rim) take the texture of the label next to them, mirrored, so the whole
        // label gets the same mottled look.
        val lum = IntArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            lum[i] = (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3
        }
        if (labelAlpha != null) evenOutLabel(lum, shell, histogram, w, h)
        var lo = 0
        var hi = 255
        var run = 0
        for (v in 0..255) {
            run += histogram[v]
            if (run >= count * 0.03) {
                lo = v
                break
            }
        }
        run = 0
        for (v in 255 downTo 0) {
            run += histogram[v]
            if (run >= count * 0.03) {
                hi = v
                break
            }
        }
        // Labels bunched at the top of their range (A7800) came out too bright, and centring every
        // label on its middle shade made them all too dark (owner, 2026-12-22). Only such labels move,
        // and only halfway, so their middle shade sits a bit above the middle of the ramp.
        if (labelAlpha != null && hi > lo) {
            var sum = 0f
            for (v in 0..255) sum += histogram[v] * ((v - lo) / (hi - lo).toFloat()).coerceIn(0f, 1f)
            if (sum / count > 0.68f) {
                var median = lo
                run = 0
                for (v in 0..255) {
                    run += histogram[v]
                    if (run >= count / 2) {
                        median = v
                        break
                    }
                }
                val half = maxOf(median - lo, hi - median, 1)
                lo = (lo + (median - half)) / 2
                hi = (hi + (median + half)) / 2
            }
        }
        val range = (hi - lo).coerceAtLeast(1).toFloat()

        val paint = CartridgePalette.paints[style.color]
        // Where the painted area sits, so fades and patterns run across it (owner, 2026-12-24).
        var minX = w
        var minY = h
        var maxX = 0
        var maxY = 0
        for (i in pixels.indices) {
            if (!shell[i]) continue
            val x = i % w
            val y = i / w
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        val spanX = (maxX - minX).coerceAtLeast(1).toFloat()
        val spanY = (maxY - minY).coerceAtLeast(1).toFloat()
        val aspect = spanX / spanY
        // Dark end, light end and curve of the ramp for each finish.
        val (dark, lift, curve) =
            when (style.finish) {
                CartridgeFinish.METALLIC -> Triple(0.12f, 110f, 1.5f)
                CartridgeFinish.PEARL -> Triple(0.45f, 90f, 0.8f)
                CartridgeFinish.CLEAR -> Triple(0.4f, 80f, 1f)
                // Discs are a lighter, shinier surface than plastic.
                else -> if (disc) Triple(0.35f, 80f, 1f) else Triple(0.22f, 56f, 1f)
            }
        val out = pixels.copyOf()
        val maskPixels = IntArray(w * h)
        for (i in pixels.indices) {
            if (!shell[i]) continue
            val p = pixels[i]
            val l = lum[i]
            val t = ((l - lo) / range).coerceIn(0f, 1f)
            val x = i % w
            val y = i / w
            val rgb = paint.shade((x - minX) / spanX, (y - minY) / spanY, aspect, t, x, y, dark, lift, curve)
            // Clear plastic: see-through, a little more where the picture was dark (edges stay solid).
            val alpha =
                if (style.finish == CartridgeFinish.CLEAR) ((p ushr 24) * (0.5f + 0.25f * (1f - t))).toInt() else (p ushr 24)
            out[i] = (alpha shl 24) or (rgb and 0xFFFFFF)
            maskPixels[i] = (p and (0xFF shl 24)) or 0xFFFFFF
        }

        if (style.finish == CartridgeFinish.SPARKLY) {
            val random = Random(res * 31 + 7)
            for (i in out.indices) {
                if (!shell[i] || random.nextInt(55) != 0) continue
                val boost = intArrayOf(70, 110, 160)[random.nextInt(3)]
                brighten(out, i, boost)
                if (random.nextInt(8) == 0) {
                    val x = i % w
                    if (x > 0 && shell[i - 1]) brighten(out, i - 1, 70)
                    if (x < w - 1 && shell[i + 1]) brighten(out, i + 1, 70)
                    if (i >= w && shell[i - w]) brighten(out, i - w, 70)
                    if (i + w < out.size && shell[i + w]) brighten(out, i + w, 70)
                }
            }
        }

        return PaintedMedia(
            Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap(),
            Bitmap.createBitmap(maskPixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap(),
        )
    }

    private fun brighten(
        pixels: IntArray,
        index: Int,
        amount: Int,
    ) {
        val p = pixels[index]
        val r = (((p shr 16) and 0xFF) + amount).coerceAtMost(255)
        val g = (((p shr 8) and 0xFF) + amount).coerceAtMost(255)
        val b = ((p and 0xFF) + amount).coerceAtMost(255)
        pixels[index] = (p and (0xFF shl 24)) or (r shl 16) or (g shl 8) or b
    }
}
