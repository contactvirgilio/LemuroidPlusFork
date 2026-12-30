package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.BlurLinear
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelTabMove
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelTabMove
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.GameMenuContract
import kotlin.reflect.KFunction1

private class MenuEntry(
    val label: String,
    val sublabel: String? = null,
    val active: Boolean = false,
    val icon: @Composable (Color) -> Unit,
    val onClick: () -> Unit,
    val group: MenuGroup = MenuGroup.GAME,
)

/** Kind of a game menu tile; tiles are kept together by kind, in this order, with a strip in its colour. */
private enum class MenuGroup(val color: Color) {
    GAME(Color(0xFFB4B2A9)),
    PICTURE(Color(0xFF85B7EB)),
    CONTROLS(Color(0xFF5DCAA5)),
    PERFORMANCE(Color(0xFFEF9F27)),
}

/** Pixel theme: the icon as a pixel drawing (owner, 2026-12-22); [normal] otherwise. */
private fun pixelOr(
    rows: List<String>,
    normal: @Composable (Color) -> Unit,
): @Composable (Color) -> Unit =
    { tint ->
        if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelGameIcons()) {
            // The chosen tile's icon makes a small move of its own (owner, 2026-12-28).
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.pixelTabMove(iconMove(rows), LocalMenuTileChosen.current && MenuColors.pixel, tint),
            ) {
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcon(rows, tint, 28.dp, PixelGameIcons.MENU_CELLS)
            }
        } else {
            normal(tint)
        }
    }

private fun iconMove(rows: List<String>): PixelTabMove =
    when (rows) {
        PixelGameIcons.MENU_SAVE -> PixelTabMove.DROP
        PixelGameIcons.MENU_LOAD -> PixelTabMove.RISE
        PixelGameIcons.RESTART, PixelGameIcons.DISC -> PixelTabMove.SPIN
        PixelGameIcons.CAMERA -> PixelTabMove.FLASH
        PixelGameIcons.QUIT -> PixelTabMove.LEAVE
        PixelGameIcons.PALETTE -> PixelTabMove.BEAT
        PixelGameIcons.HAND -> PixelTabMove.HOP
        PixelGameIcons.SLIDERS -> PixelTabMove.GROW
        else -> PixelTabMove.WIGGLE
    }

private fun drawableIcon(
    id: Int,
    description: String,
): @Composable (Color) -> Unit =
    { tint ->
        Icon(
            painterResource(id),
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(28.dp),
        )
    }

/** The menu home: one tile per action, in the same style as the Tetris DX / DKC menus. */
@Composable
fun GameMenuHomeScreen(
    navController: NavController,
    gameMenuRequest: GameMenuActivity.GameMenuRequest,
    onResult: KFunction1<Intent.() -> Unit, Unit>,
) {
    val entries = mutableListOf<MenuEntry>()

    if (gameMenuRequest.coreConfig.statesSupported) {
        val save = stringResource(id = R.string.game_menu_save)
        entries +=
            MenuEntry(
                label = save,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.MENU_SAVE, drawableIcon(R.drawable.ic_menu_save, save)),
                onClick = { navController.navigateToRoute(GameMenuRoute.SAVE) },
            )
        val load = stringResource(id = R.string.game_menu_load)
        entries +=
            MenuEntry(
                label = load,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.MENU_LOAD, drawableIcon(R.drawable.ic_menu_load, load)),
                onClick = { navController.navigateToRoute(GameMenuRoute.LOAD) },
            )
    }

    val restart = stringResource(id = R.string.game_menu_restart)
    entries +=
        MenuEntry(
            label = restart,
            icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.RESTART, drawableIcon(R.drawable.ic_menu_restart, restart)),
            onClick = { onResult { putExtra(GameMenuContract.RESULT_RESET, true) } },
        )

    // Saves the game's picture to Lemuroid/Screenshots (owner, 2026-11-25), replacing the last one.
    val screenshot = stringResource(id = R.string.game_menu_screenshot)
    entries +=
        MenuEntry(
            label = screenshot,
            icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.CAMERA, { tint ->
                Icon(
                    androidx.compose.material.icons.Icons.Outlined.PhotoCamera,
                    contentDescription = screenshot,
                    tint = tint,
                    modifier = Modifier.size(28.dp),
                )
            }),
            onClick = { onResult { putExtra(GameMenuContract.RESULT_SCREENSHOT, true) } },
        )

    val quit = stringResource(id = R.string.game_menu_quit)
    entries +=
        MenuEntry(
            label = quit,
            icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.QUIT, drawableIcon(R.drawable.ic_menu_quit, quit)),
            onClick = { onResult { putExtra(GameMenuContract.RESULT_QUIT, true) } },
        )

    if (gameMenuRequest.numDisks > 1) {
        // Each tap on the tile goes to the next disk.
        val nextDisk = (gameMenuRequest.currentDisk + 1) % gameMenuRequest.numDisks
        val disk = stringResource(id = R.string.game_menu_change_disk_button)
        entries +=
            MenuEntry(
                label = stringResource(R.string.game_menu_change_disk_disk, gameMenuRequest.currentDisk + 1),
                sublabel = disk,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.DISC, drawableIcon(R.drawable.ic_menu_disk, disk)),
                onClick = { onResult { putExtra(GameMenuContract.RESULT_CHANGE_DISK, nextDisk) } },
            )
    }

    // Touch controls are hidden while a gamepad (e.g. the device's own buttons) is in use, so
    // there would be nothing to edit.
    if (gameMenuRequest.touchControlsVisible) {
        val edit = stringResource(id = R.string.game_menu_edit_touch_controls)
        entries +=
            MenuEntry(
                label = edit,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.HAND, drawableIcon(R.drawable.ic_menu_controls, edit)),
                onClick = { onResult { putExtra(GameMenuContract.RESULT_EDIT_TOUCH_CONTROLS, true) } },
                group = MenuGroup.CONTROLS,
            )
    }

    // Button mapping for this game or its system (with a gamepad, e.g. the RPC's own buttons).
    if (LocalMenuHasGamepad.current && com.swordfish.lemuroid.app.mobile.feature.buttonmapping.ControllerSpecs.forSystem(com.swordfish.lemuroid.app.shared.input.ButtonMapping.mappingId(gameMenuRequest.game.systemId, gameMenuRequest.game.fileName)) != null) {
        val buttons = stringResource(id = R.string.game_menu_map_buttons)
        entries +=
            MenuEntry(
                label = buttons,
                // Its own icon: Edit touch controls already uses the hand (owner review, 2026-12-22).
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.MAP_BUTTONS, { tint ->
                    Icon(Icons.Outlined.Gamepad, contentDescription = buttons, tint = tint, modifier = Modifier.size(28.dp))
                }),
                onClick = { navController.navigateToRoute(GameMenuRoute.BUTTONS) },
                group = MenuGroup.CONTROLS,
            )
    }

    if (gameMenuRequest.colorCorrection >= 0) {
        val colorCorrection = stringResource(id = R.string.game_menu_color_correction)
        val isOn = gameMenuRequest.colorCorrection == 1
        entries +=
            MenuEntry(
                label = colorCorrection,
                sublabel = stringResource(if (isOn) R.string.game_menu_on else R.string.game_menu_off),
                active = isOn,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.PALETTE, { tint ->
                    Icon(
                        Icons.Outlined.Palette,
                        contentDescription = colorCorrection,
                        tint = tint,
                        modifier = Modifier.size(28.dp),
                    )
                }),
                onClick = { onResult { putExtra(GameMenuContract.RESULT_COLOR_CORRECTION, !isOn) } },
                group = MenuGroup.PICTURE,
            )
    }

    if (gameMenuRequest.motionBlur >= 0) {
        val motionBlur = stringResource(id = R.string.game_menu_motion_blur)
        val isOn = gameMenuRequest.motionBlur == 1
        entries +=
            MenuEntry(
                label = motionBlur,
                sublabel = stringResource(if (isOn) R.string.game_menu_on else R.string.game_menu_off),
                active = isOn,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.BLUR, { tint ->
                    Icon(
                        Icons.Outlined.BlurLinear,
                        contentDescription = motionBlur,
                        tint = tint,
                        modifier = Modifier.size(28.dp),
                    )
                }),
                onClick = { onResult { putExtra(GameMenuContract.RESULT_MOTION_BLUR, !isOn) } },
                group = MenuGroup.PICTURE,
            )
    }

    // Every core option is a tile right here (no separate Settings page): a tap moves to the next
    // value and is saved at once; the game picks it up when the menu closes.
    entries += coreOptionEntries(gameMenuRequest)

    // Kids mode: only Save, Load, Quit (and the disc change for multi-disc games) (owner, 2026-12-20).
    val kidsContext = LocalContext.current
    if (remember { com.swordfish.lemuroid.app.shared.KidsMode.isOn(kidsContext) }) {
        val keep =
            setOf(
                stringResource(id = R.string.game_menu_save),
                stringResource(id = R.string.game_menu_load),
                stringResource(id = R.string.game_menu_quit),
            )
        val disk = stringResource(id = R.string.game_menu_change_disk_button)
        entries.retainAll { it.label in keep || it.sublabel == disk }
    }

    val firstTile = remember { FocusRequester() }
    val hasGamepad = LocalMenuHasGamepad.current
    LaunchedEffect(hasGamepad) {
        // With a gamepad the first tile starts selected; with touch nothing is outlined.
        if (hasGamepad) runCatching { firstTile.requestFocus() }
    }

    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val sorted = entries.sortedBy { it.group.ordinal }
    val requesters = remember(sorted.size) { List(sorted.size) { FocusRequester() } }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val glide = remember(MenuColors.pixel) { if (MenuColors.pixel) MenuGlide(scope) else null }
    LazyVerticalGrid(
        state = gridState,
        modifier = Modifier.fillMaxWidth().then(if (glide != null) Modifier.menuGlide(glide, gridState) else Modifier),
        columns = GridCells.Adaptive(minSize = 128.dp),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // One flat grid, no headings; tiles of the same kind sit together, square, with a colour strip.
        sorted.forEachIndexed { index, entry ->
            item(key = entry.label) {
                MenuTile(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(96.dp)
                            .then(if (index == 0) Modifier.focusRequester(firstTile) else Modifier)
                            .focusRequester(requesters[index])
                            .menuGridNavigation(index, sorted.size, gridState, requesters, scope),
                    onClick = entry.onClick,
                    accent = entry.group.color,
                    glide = glide,
                    index = index,
                ) { focused ->
                    MenuTileLabel(
                        icon = entry.icon,
                        label = entry.label,
                        focused = focused,
                        sublabel = entry.sublabel,
                        active = entry.active,
                    )
                }
            }
        }
    }
}

@Composable
private fun coreOptionEntries(gameMenuRequest: GameMenuActivity.GameMenuRequest): List<MenuEntry> {
    val context = LocalContext.current
    val prefs = remember { com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(context) }
    val systemId = gameMenuRequest.game.systemId
    val on = stringResource(R.string.game_menu_on)
    val off = stringResource(R.string.game_menu_off)
    val result = mutableListOf<MenuEntry>()

    val isBoktai = remember(gameMenuRequest.game.id) { Boktai.isBoktai(context, gameMenuRequest.game) }

    // DS and 3DS: the core's screen layout is driven by our own Screens tile (single screen, swap).
    val dsLayoutKey =
        if (systemId == com.swordfish.lemuroid.lib.library.SystemID.NDS.dbname ||
            systemId == com.swordfish.lemuroid.lib.library.SystemID.NINTENDO_3DS.dbname
        ) {
            com.swordfish.lemuroid.app.shared.game.DsSingleScreen.layoutKey(gameMenuRequest.coreConfig.coreID)
        } else {
            null
        }
    if (dsLayoutKey != null) {
        val ds = com.swordfish.lemuroid.app.shared.game.DsSingleScreen
        var layout by remember { mutableStateOf(ds.chosenLayout(context, gameMenuRequest.coreConfig)) }
        val label = stringResource(R.string.game_menu_ds_screens)
        result +=
            MenuEntry(
                label = label,
                sublabel =
                    stringResource(
                        when (layout) {
                            com.swordfish.lemuroid.app.shared.game.DsSingleScreen.Layout.BOTH -> R.string.game_menu_ds_screens_both
                            com.swordfish.lemuroid.app.shared.game.DsSingleScreen.Layout.SINGLE -> R.string.game_menu_ds_screens_single
                            com.swordfish.lemuroid.app.shared.game.DsSingleScreen.Layout.SIDE_BY_SIDE -> R.string.game_menu_ds_screens_side
                        },
                    ),
                // A choice, not on/off: always in the selection colour (owner, 2026-11-26).
                active = true,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.SPLIT, { tint ->
                    Icon(Icons.Outlined.Splitscreen, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
                }),
                group = MenuGroup.PICTURE,
                onClick = {
                    val all = com.swordfish.lemuroid.app.shared.game.DsSingleScreen.Layout.values()
                    layout = all[(layout.ordinal + 1) % all.size]
                    ds.choose(context, gameMenuRequest.coreConfig, layout)
                },
            )
    }

    for (option in gameMenuRequest.coreOptions + gameMenuRequest.advancedCoreOptions) {
        if (option.getKey() == dsLayoutKey) continue
        // Only the essentials the owner picked get a tile (with a plain name); the rest are gone
        // from the menu and keep their defaults.
        val plainName = MENU_CORE_OPTIONS[option.getKey()] ?: continue
        // The GBA sun sensor only matters for the Boktai games.
        if (option.getKey() == SOLAR_SENSOR_KEY && !isBoktai) continue
        val values = option.getEntriesValues()
        if (values.isEmpty()) continue
        // A few options are remembered for this game only (Reduce slowdown); the rest per system.
        val perGame = option.getKey() in com.swordfish.lemuroid.lib.core.CoreVariablesManager.PER_GAME_KEYS
        val key =
            if (perGame) {
                com.swordfish.lemuroid.lib.core.CoreVariablesManager.computeGameKey(option.getKey(), systemId, gameMenuRequest.game.settingsKey())
            } else {
                com.swordfish.lemuroid.lib.core.CoreVariablesManager.computeSharedPreferenceKey(option.getKey(), systemId)
            }
        val isSwitch = values.toSet() == com.swordfish.lemuroid.app.shared.coreoptions.CoreOptionsPreferenceHelper.BOOLEAN_SET
        val names = option.getEntries(context)
        var current by remember(key) {
            // A per-game switch is kept as text (the game reads it as text); an older build kept a
            // boolean there, which crashed the menu (Vulkan, owner 2026-12-24).
            val saved =
                if (perGame) {
                    when (val raw = prefs.all[key]) {
                        is Boolean -> if (raw) "enabled" else "disabled"
                        is String -> raw
                        // Nothing saved for this game: what the core is using now.
                        else -> option.getCurrentValue()
                    }
                } else {
                    option.getCurrentValue()
                }
            mutableStateOf(saved?.takeIf { it in values } ?: values.first())
        }
        val label = stringResource(plainName)
        result +=
            MenuEntry(
                label = label,
                sublabel = if (isSwitch) (if (current == "enabled") on else off) else plainValue(current, names.getOrNull(values.indexOf(current)), on, off),
                // Choices are always coloured, except a value that means off (e.g. Reduce slowdown "Off",
                // whatever the core calls it: "disabled", or bsnes' "100") (owner, 2026-11-27).
                active =
                    if (isSwitch) {
                        current == "enabled"
                    } else {
                        val shownName = names.getOrNull(values.indexOf(current))
                        plainValue(current, shownName, on, off) != off && !shownName.equals(off, ignoreCase = true) &&
                            !shownName.equals("off", ignoreCase = true)
                    },
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.SLIDERS, { tint ->
                    Icon(Icons.Outlined.Tune, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
                }),
                group = MENU_OPTION_GROUPS[option.getKey()] ?: MenuGroup.PICTURE,
                onClick = {
                    val next = values[(values.indexOf(current) + 1) % values.size]
                    current = next
                    // Same storage as the old Settings page: switches as booleans, lists as values.
                    if (isSwitch && !perGame) {
                        prefs.edit().putBoolean(key, next == "enabled").apply()
                    } else {
                        prefs.edit().putString(key, next).apply()
                    }
                },
            )
    }

    // Controller type per player, when the system has more than one: player 1 always, players
    // 2-4 only while that many gamepads are connected.
    val pads = remember { connectedGamepads() }
    for (port in 0 until maxOf(1, minOf(pads, 4))) {
        val configs = gameMenuRequest.coreConfig.controllerConfigs[port] ?: continue
        if (configs.size < 2) continue
        val key =
            com.swordfish.lemuroid.app.shared.settings.ControllerConfigsManager.getSharedPreferencesId(
                systemId,
                gameMenuRequest.coreConfig.coreID,
                port,
            )
        val names = configs.map { stringResource(it.displayName) }
        var current by remember(key) {
            mutableStateOf(prefs.getString(key, null)?.takeIf { n -> configs.any { it.name == n } } ?: configs.first().name)
        }
        val label = context.getString(R.string.core_settings_controller, (port + 1).toString())
        result +=
            MenuEntry(
                label = label,
                sublabel = names.getOrNull(configs.indexOfFirst { it.name == current }),
                active = true,
                icon = pixelOr(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.GAMEPAD, { tint ->
                    Icon(Icons.Outlined.SportsEsports, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
                }),
                group = MenuGroup.CONTROLS,
                onClick = {
                    val i = configs.indexOfFirst { it.name == current }
                    val next = configs[(i + 1) % configs.size].name
                    current = next
                    prefs.edit().putString(key, next).apply()
                },
            )
    }
    return result
}

/** Core options shown as game menu tiles (owner's pick, 2026-11-19) and their plain names. */
private val MENU_CORE_OPTIONS =
    mapOf(
        // Crop edges (overscan)
        "fceumm_overscan_h" to R.string.menu_option_crop_sides,
        "fceumm_overscan_v" to R.string.menu_option_crop_top_bottom,
        "stella_crop_hoverscan" to R.string.menu_option_crop_edges,
        "genesis_plus_gx_overscan" to R.string.menu_option_show_edges,
        // No sprite flicker
        "fceumm_nospritelimit" to R.string.menu_option_no_flicker,
        "genesis_plus_gx_no_sprite_limit" to R.string.menu_option_no_flicker,
        // Game Boy colours
        "gambatte_gb_colorization" to R.string.menu_option_colorize,
        "gambatte_gb_internal_palette" to R.string.menu_option_palette,
        // Screen layout (DS has its own Screens tile)
        "citra_layout_option" to R.string.game_menu_ds_screens,
        // Rotate screen
        "handy_rot" to R.string.menu_option_rotate,
        "wswan_rotate_display" to R.string.menu_option_rotate,
        // Frameskip
        "pcsx_rearmed_frameskip" to R.string.menu_option_frameskip,
        "pcsx_rearmed_drc" to R.string.menu_option_speed_boost,
        "snes9x_overclock_cycles" to R.string.menu_option_reduce_slowdown,
        "bsnes_cpu_overclock" to R.string.menu_option_reduce_slowdown,
        "ppsspp_frameskip" to R.string.menu_option_frameskip,
        "ppsspp_auto_frameskip" to R.string.menu_option_auto_frameskip,
        "fbneo-frameskip" to R.string.menu_option_frameskip,
        "desmume_frameskip" to R.string.menu_option_frameskip,
        "mgba_frameskip" to R.string.menu_option_frameskip,
        // Only for the Boktai games (see Boktai)
        SOLAR_SENSOR_KEY to R.string.menu_option_sun_sensor,
        // N64 memory / rumble pak, PSP and 3DS rendering resolution
        "mupen64plus-pak1" to R.string.menu_option_pak,
        "ppsspp_internal_resolution" to R.string.menu_option_resolution,
        "citra_resolution_factor" to R.string.menu_option_resolution,
        // Azahar: OpenGL or Vulkan, read when the game starts (owner, 2026-12-09)
        "citra_graphics_api" to R.string.menu_option_graphics,
        // ARMSX2 (PS2 test): Vulkan or OpenGL, and the rendering resolution
        "armsx2_renderer" to R.string.menu_option_graphics,
        "armsx2_upscale" to R.string.menu_option_resolution,
        // Dolphin (GameCube test): Lemuroid Plus's graphics choice, and the rendering resolution
        com.swordfish.lemuroid.lib.library.GameSystem.LP_GRAPHICS_KEY to R.string.menu_option_graphics,
        com.swordfish.lemuroid.lib.library.GameSystem.LP_DRIVER_KEY to R.string.menu_option_gpu_driver,
        com.swordfish.lemuroid.lib.library.GameSystem.LP_VULKAN_KEY to R.string.menu_option_vulkan,
        com.swordfish.lemuroid.lib.library.GameSystem.LP_WIDESCREEN_KEY to R.string.menu_option_widescreen,
        com.swordfish.lemuroid.lib.core.CorePresets.KEY to R.string.menu_option_preset,
        "dolphin_efb_scale" to R.string.menu_option_resolution,
    )

/** Group of each core option tile (anything not listed is Picture). */
private val MENU_OPTION_GROUPS =
    mapOf(
        "pcsx_rearmed_frameskip" to MenuGroup.PERFORMANCE,
        "pcsx_rearmed_drc" to MenuGroup.PERFORMANCE,
        "citra_graphics_api" to MenuGroup.PERFORMANCE,
        "armsx2_renderer" to MenuGroup.PERFORMANCE,
        "armsx2_ee_cycle_skip" to MenuGroup.PERFORMANCE,
        com.swordfish.lemuroid.lib.library.GameSystem.LP_GRAPHICS_KEY to MenuGroup.PERFORMANCE,
        com.swordfish.lemuroid.lib.library.GameSystem.LP_DRIVER_KEY to MenuGroup.PERFORMANCE,
        com.swordfish.lemuroid.lib.library.GameSystem.LP_VULKAN_KEY to MenuGroup.PERFORMANCE,
        com.swordfish.lemuroid.lib.library.GameSystem.LP_WIDESCREEN_KEY to MenuGroup.PICTURE,
        com.swordfish.lemuroid.lib.core.CorePresets.KEY to MenuGroup.PERFORMANCE,
        "snes9x_overclock_cycles" to MenuGroup.PERFORMANCE,
        "bsnes_cpu_overclock" to MenuGroup.PERFORMANCE,
        "ppsspp_frameskip" to MenuGroup.PERFORMANCE,
        "ppsspp_auto_frameskip" to MenuGroup.PERFORMANCE,
        "fbneo-frameskip" to MenuGroup.PERFORMANCE,
        "desmume_frameskip" to MenuGroup.PERFORMANCE,
        "mgba_frameskip" to MenuGroup.PERFORMANCE,
        "mgba_solar_sensor_level" to MenuGroup.CONTROLS,
        "mupen64plus-pak1" to MenuGroup.CONTROLS,
    )

private const val SOLAR_SENSOR_KEY = "mgba_solar_sensor_level"

/** Value words for the tiles: plain Off / On where the core says disabled / enabled and the like. */
private fun plainValue(
    value: String,
    shown: String?,
    on: String,
    off: String,
): String? =
    when (value.lowercase()) {
        "disabled", "off", "false", "none" -> off
        "enabled", "on", "true" -> on
        else -> shown?.replace("/", " and ")?.replace("-", " ")?.replaceFirstChar { it.uppercase() }
    }

/** Gamepads plugged in or built in (RPC), not the touch screen. */
private fun connectedGamepads(): Int =
    android.view.InputDevice.getDeviceIds().count { id ->
        val device = android.view.InputDevice.getDevice(id) ?: return@count false
        !device.isVirtual &&
            (device.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD
    }
