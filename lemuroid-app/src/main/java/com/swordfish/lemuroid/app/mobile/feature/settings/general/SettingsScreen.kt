package com.swordfish.lemuroid.app.mobile.feature.settings.general

import com.swordfish.lemuroid.app.mobile.feature.games.HomeTileSize
import com.swordfish.lemuroid.app.mobile.feature.games.HomeTileSizeStore
import com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode
import com.swordfish.lemuroid.app.mobile.feature.games.GamesViewModeStore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import android.app.Activity
import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.apps.AppsTabSettings
import com.swordfish.lemuroid.app.mobile.feature.main.MainRoute
import com.swordfish.lemuroid.app.mobile.feature.main.VERTICAL_BAR_KEY
import com.swordfish.lemuroid.app.mobile.feature.main.navigateToRoute
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.MediaViewSetting
import com.swordfish.lemuroid.app.shared.screenshots.ScreenshotManager
import com.swordfish.lemuroid.app.shared.game.GameShortcutsSetting
import com.swordfish.lemuroid.app.shared.game.GameShellSkin
import com.swordfish.lemuroid.app.shared.launcher.HomeLauncher
import com.swordfish.lemuroid.app.shared.library.LibraryIndexScheduler
import com.swordfish.lemuroid.app.shared.sounds.NavigationSounds
import com.swordfish.lemuroid.app.shared.tiles.SystemTileColors
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidCardSettingsGroup
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidSettingsList
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidSettingsMenuLink
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidSettingsPage
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidSettingsSwitch
import com.swordfish.lemuroid.app.utils.android.settings.booleanPreferenceState
import com.swordfish.lemuroid.app.utils.android.settings.indexPreferenceState
import com.swordfish.lemuroid.app.utils.android.stringListResource
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel,
    navController: NavController,
    retrogradeDb: RetrogradeDatabase,
    // Lemuroid Plus: Help as a row (4:3 screens have no top bar with its "i" button).
    onHelp: () -> Unit = {},
) {
    val state =
        viewModel.uiState
            .collectAsState(SettingsViewModel.State())
            .value

    val scanInProgress =
        viewModel.directoryScanInProgress
            .collectAsState(false)
            .value

    val indexingInProgress =
        viewModel.indexingInProgress
            .collectAsState(false)
            .value

    LemuroidSettingsPage(modifier = modifier) {
        RomsSettings(
            state = state,
            onChangeFolder = { viewModel.changeLocalStorageFolder() },
            onChangeSecondFolder = { viewModel.changeSecondStorageFolder() },
            onRemoveSecondFolder = { viewModel.removeSecondStorageFolder() },
            indexingInProgress = indexingInProgress,
            scanInProgress = scanInProgress,
        )
        InGameLookSettings()
        // What's below the first screen follows once the page is in, one card per frame: building all
        // of it at once held up opening the tab. Coming back to the page everything is there at once,
        // so it opens where you left it.
        var complete by rememberSaveable { mutableStateOf(false) }
        var cards by remember { mutableIntStateOf(if (complete) ALL_CARDS else 2) }
        LaunchedEffect(Unit) {
            if (complete) return@LaunchedEffect
            delay(220)
            while (cards < ALL_CARDS) {
                withFrameNanos { }
                cards++
            }
            complete = true
        }
        if (cards > 2) LibraryLookSettings()
        if (cards > 3) InputSettings(navController = navController)
        if (cards > 4) HomeScreenSettings(navController = navController)
        if (cards > 5) {
            LemuroidCardSettingsGroup(
                title = { GroupTitle(R.string.settings_group_system) },
                accent = SettingsGroupColors.SYSTEM,
                icon = Icons.Outlined.Build,
            ) {
                MiscRows(indexingInProgress = indexingInProgress, navController = navController)
                LemuroidSettingsMenuLink(
                    title = { Text(text = stringResource(id = R.string.settings_title_help)) },
                    subtitle = { Text(text = stringResource(id = R.string.settings_description_help)) },
                    onClick = onHelp,
                )
            }
        }
        // A card of its own (owner, 2026-12-30), last on the page.
        if (cards > 6) {
            BackupSettings(
                retrogradeDb,
                title = { GroupTitle(R.string.settings_category_backup) },
                accent = SettingsGroupColors.BACKUP,
                icon = Icons.Outlined.Archive,
            )
        }
    }
}

private const val ALL_CARDS = 7

/** Lemuroid Plus: use the app as the device's home screen (launcher). */
@Composable
private fun HomeScreenSettings(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isHome by remember { mutableStateOf(HomeLauncher.isDefaultHome(context)) }

    // Android shows its own screen to pick the home app; refresh when coming back from it.
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) isHome = HomeLauncher.isDefaultHome(context)
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LemuroidCardSettingsGroup(
        title = { GroupTitle(R.string.settings_category_home_screen) },
        accent = SettingsGroupColors.HOME,
        icon = Icons.Outlined.Home,
    ) {
        AppIconPicker()
        // Kids mode (owner, 2026-12-20): turning it on shows the kids' carousel at once.
        val kids = booleanPreferenceState(com.swordfish.lemuroid.app.shared.KidsMode.KEY, false)
        LemuroidSettingsSwitch(
            state = kids,
            title = { Text(text = stringResource(id = R.string.settings_title_kids_mode)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_kids_mode)) },
        )
        LaunchedEffect(kids.value) { if (kids.value) com.swordfish.lemuroid.app.shared.KidsMode.set(context, true) }
        LemuroidSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.settings_title_use_as_home_screen)) },
            subtitle = {
                Text(
                    text =
                        stringResource(
                            id =
                                if (isHome) {
                                    R.string.settings_description_home_screen_on
                                } else {
                                    R.string.settings_description_home_screen_off
                                },
                        ),
                )
            },
            onClick = { (context as? Activity)?.let { HomeLauncher.openHomeScreenChooser(it) } },
        )
        // The Apps tab settings unlock only once Lemuroid Plus is the home screen.
        if (isHome) {
            // The apps the kids' Apps tab may show: only used while Lemuroid Plus is the home screen.
            LemuroidSettingsMenuLink(
                title = { Text(text = stringResource(id = R.string.settings_title_kids_apps)) },
                subtitle = { Text(text = stringResource(id = R.string.settings_description_kids_apps)) },
                onClick = { navController.navigateToRoute(MainRoute.SETTINGS_KIDS_APPS) },
            )
            val appsTab = booleanPreferenceState(AppsTabSettings.SHOW_KEY, AppsTabSettings.isSwitchOn(context))
            LemuroidSettingsSwitch(
                state = appsTab,
                title = { Text(text = stringResource(id = R.string.settings_title_apps_tab)) },
                subtitle = { Text(text = stringResource(id = R.string.settings_description_apps_tab)) },
            )
            if (appsTab.value) {
                // App icons follow Library look > Icons now (owner, 2026-12-21).
                LemuroidSettingsMenuLink(
                    title = { Text(text = stringResource(id = R.string.settings_title_hidden_apps)) },
                    subtitle = { Text(text = stringResource(id = R.string.settings_description_hidden_apps)) },
                    onClick = { navController.navigateToRoute(MainRoute.SETTINGS_HIDDEN_APPS) },
                )
            }
        }
    }
}

@Composable
private fun MiscRows(
    indexingInProgress: Boolean,
    navController: NavController,
) {
    LemuroidSettingsMenuLink(
        title = { Text(text = stringResource(id = R.string.settings_title_open_cores_selection)) },
        subtitle = {
            Text(text = stringResource(id = R.string.settings_description_open_cores_selection))
        },
        onClick = { navController.navigateToRoute(MainRoute.SETTINGS_CORES_SELECTION) },
    )
    LemuroidSettingsMenuLink(
        title = { Text(text = stringResource(id = R.string.settings_title_display_bios_info)) },
        subtitle = {
            Text(text = stringResource(id = R.string.settings_description_display_bios_info))
        },
        enabled = !indexingInProgress,
        onClick = { navController.navigateToRoute(MainRoute.SETTINGS_BIOS) },
    )
    LemuroidSettingsMenuLink(
        title = { Text(text = stringResource(id = R.string.settings_title_advanced_settings)) },
        subtitle = {
            Text(text = stringResource(id = R.string.settings_description_advanced_settings))
        },
        onClick = { navController.navigateToRoute(MainRoute.SETTINGS_ADVANCED) },
    )
}

@Composable
private fun InputSettings(navController: NavController) {
    LemuroidCardSettingsGroup(
        title = { GroupTitle(R.string.settings_group_controls) },
        accent = SettingsGroupColors.CONTROLS,
        icon = Icons.Outlined.TouchApp,
    ) {
        LemuroidSettingsList(
            state =
                indexPreferenceState(
                    R.string.pref_key_haptic_feedback_mode,
                    "press",
                    stringListResource(R.array.pref_key_haptic_feedback_mode_values),
                ),
            title = {
                Text(text = stringResource(id = R.string.settings_title_enable_touch_feedback))
            },
            items = stringListResource(R.array.pref_key_haptic_feedback_mode_display_names),
        )
        LemuroidSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.settings_title_gamepad_settings)) },
            subtitle = {
                Text(text = stringResource(id = R.string.settings_description_gamepad_settings))
            },
            onClick = { navController.navigateToRoute(MainRoute.SETTINGS_INPUT_DEVICES) },
        )
        // Lemuroid Plus: shortcuts, only with a controller connected. Button mapping itself lives in
        // the game menu only ("Map buttons", with Save for system / for this game); the Settings
        // list of systems was dropped (owner, 2026-12-25).
        if (com.swordfish.lemuroid.app.mobile.feature.buttonmapping.rememberHasGamepad()) {
            // Shortcuts switch: on shows "Set shortcuts"; off turns them off in games and hides them.
            val shortcutsOn = booleanPreferenceState(com.swordfish.lemuroid.app.shared.input.ButtonMapping.SHORTCUTS_ENABLED_KEY, true)
            LemuroidSettingsSwitch(
                state = shortcutsOn,
                title = { Text(text = stringResource(id = R.string.settings_title_shortcuts)) },
                subtitle = { Text(text = stringResource(id = R.string.settings_description_shortcuts)) },
            )
            if (shortcutsOn.value) {
                LemuroidSettingsMenuLink(
                    title = { Text(text = stringResource(id = R.string.settings_title_set_shortcuts)) },
                    subtitle = {
                        // Read from a file, so not while drawing the page.
                        val context = LocalContext.current
                        val summary by produceState(" ") { value = withContext(Dispatchers.IO) { shortcutsSummary(context) } }
                        Text(text = summary)
                    },
                    onClick = { navController.navigateToRoute(MainRoute.SETTINGS_SHORTCUTS) },
                )
            }
        }
        // Tap the game picture to pause (owner, 2026-12-21); off by default. A touch feature, so it
        // shows with or without a controller.
        LemuroidSettingsSwitch(
            state = booleanPreferenceState(com.swordfish.lemuroid.app.shared.game.TapToPause.KEY, false),
            title = { Text(text = stringResource(id = R.string.settings_title_tap_to_pause)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_tap_to_pause)) },
        )
    }
}

@Composable
private fun InGameLookSettings() {
    LemuroidCardSettingsGroup(
        title = { GroupTitle(R.string.settings_group_in_game_look) },
        accent = SettingsGroupColors.IN_GAME,
        icon = Icons.Outlined.SportsEsports,
    ) {
        val nestedShortcuts = booleanPreferenceState(GameShortcutsSetting.KEY, GameShortcutsSetting.defaultNested(LocalContext.current))
        val pillShortcuts = booleanPreferenceState(GameShortcutsSetting.PILL_KEY, false)
        ShortcutsPicker(
            style = if (pillShortcuts.value) 2 else if (nestedShortcuts.value) 1 else 0,
            onPick = {
                pillShortcuts.value = it == 2
                if (it != 2) nestedShortcuts.value = it == 1
            },
        )
        val shellSkins = booleanPreferenceState(GameShellSkin.SETTING_KEY, false)
        LemuroidSettingsSwitch(
            state = shellSkins,
            title = { Text(text = stringResource(id = R.string.settings_title_shell_skins)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_shell_skins)) },
        )
        ShellSkinsPreview(enabled = shellSkins.value)
        // Pixel only: in-game icons as pixel drawings or the regular ones (moved here from Library
        // look, owner, 2026-12-22).
        // The shared state, so it follows the Theme choice further down at once.
        val pixelOn = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()
        if (pixelOn) PixelGameIconsPicker()
        // The vertical bar moved to Library look > Lemuroid theme (owner, 2026-12-21).
    }
}

@Composable
private fun LibraryLookSettings() {
    LemuroidCardSettingsGroup(
        title = { GroupTitle(R.string.settings_group_library_look) },
        accent = SettingsGroupColors.LIBRARY,
        icon = Icons.Outlined.GridView,
    ) {
        // Theme (Lemuroid / Pixel) and that theme's options, with a live preview (owner, 2026-12-21).
        val pastel = booleanPreferenceState(SystemTileColors.PASTEL_PREF_KEY, false)
        val context = LocalContext.current
        val cartridges = booleanPreferenceState(MediaViewSetting.KEY, false)
        val screenshots = booleanPreferenceState(ScreenshotManager.STYLE_KEY, false)
        val textStyle = booleanPreferenceState(com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextStyleSetting.KEY, false)
        val pixelStyle = booleanPreferenceState(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.KEY, com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.defaultFor(context))
        val pixelFont = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelFont()
        val layout by GamesViewModeStore.get(context).collectAsState()
        val letterSystems = booleanPreferenceState(SystemTileColors.LETTER_SYSTEMS_KEY, false)
        val letterApps = booleanPreferenceState(SystemTileColors.LETTER_APPS_KEY, false)
        val pixelOnly = com.swordfish.lemuroid.BuildConfig.PIXEL_ONLY
        LibraryLookPicker(
            pixel = pixelOnly || pixelStyle.value,
            onPixel = {
                // Switching theme keeps the other theme's choices for when you come back.
                pixelStyle.value = it
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.set(context, it)
            },
            style = if (textStyle.value) 3 else if (cartridges.value) 1 else if (screenshots.value) 2 else 0,
            pastel = pastel.value,
            layout = layout,
            onStyle = {
                // Tiles, Cartridges, Screenshots (owner, 2026-11-25) or Names (Text, 2026-12-18).
                cartridges.value = it == 1
                MediaViewSetting.set(context, it == 1)
                screenshots.value = it == 2
                textStyle.value = it == 3
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextStyleSetting.set(context, it == 3)
            },
            onPastel = {
                pastel.value = it
                SystemTileColors.pastelEnabled = it
            },
            onLayout = {
                GamesViewModeStore.set(context, it)
                GamesViewModeStore.set(context, it, GamesViewModeStore.HOME)
                GamesViewModeStore.set(context, it, GamesViewModeStore.FAVORITES)
                // Home and Favorites only have small and large tiles.
                HomeTileSizeStore.set(context, if (it == GamesViewMode.GRID_LARGE) HomeTileSize.LARGE else HomeTileSize.SMALL)
            },
            // One Icons choice for systems and apps (owner, 2026-12-21).
            letters = letterSystems.value,
            onLetters = {
                letterSystems.value = it
                SystemTileColors.letterSystems = it
                letterApps.value = it
                SystemTileColors.letterApps = it
            },
            pixelFont = pixelFont,
            onPixelFont = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFontSetting.set(context, it) },
            pixelOnly = pixelOnly,
            lemuroidExtras = {
                SelectionColorPicker()
                // Vertical bar: only on 4:3-ish screens like the Retroid Pocket Classic.
                if (GameShortcutsSetting.defaultNested(context)) {
                    LemuroidSettingsSwitch(
                        state = booleanPreferenceState(VERTICAL_BAR_KEY, false),
                        title = { Text(text = stringResource(id = R.string.settings_title_vertical_bar)) },
                        subtitle = { Text(text = stringResource(id = R.string.settings_description_vertical_bar)) },
                    )
                }
            },
        )
        // HD mode is hidden (owner, 2026-11-19): the in-game Filter shortcut covers the look.
        LemuroidSettingsSwitch(
            state = booleanPreferenceState(NavigationSounds.ENABLED_KEY, true),
            title = { Text(text = stringResource(id = R.string.settings_title_navigation_sounds)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_navigation_sounds)) },
        )
    }
}

/** "Select+Start · Select+R2 · …" for the Set shortcuts row. */
private fun shortcutsSummary(context: android.content.Context): String {
    val map = com.swordfish.lemuroid.app.shared.input.ButtonMapping.effectiveShortcuts(context, null, null)
    return com.swordfish.lemuroid.app.shared.input.ButtonMapping.Shortcut.values().joinToString(" · ") { type ->
        val keys = map[type].orEmpty().sortedBy { if (it == android.view.KeyEvent.KEYCODE_BUTTON_SELECT) 0 else 1 }
        if (keys.isEmpty()) "—" else keys.joinToString("+") { com.swordfish.lemuroid.app.shared.input.ButtonMapping.keyName(it) }
    }
}

/** Colours of the settings cards; they match the strips on the game menu tiles. */
private object SettingsGroupColors {
    val GAMES = Color(0xFFB4B2A9)
    val IN_GAME = Color(0xFF85B7EB)
    val LIBRARY = Color(0xFFED93B1)
    val CONTROLS = Color(0xFF5DCAA5)
    val HOME = Color(0xFFAFA9EC)
    val SYSTEM = Color(0xFFEF9F27)
    val BACKUP = com.swordfish.lemuroid.app.mobile.shared.compose.ui.BackupAccent
}

@Composable
private fun GroupTitle(id: Int) {
    Text(text = stringResource(id = id).uppercase())
}

/** Folder names already looked up, shown at once the next time. */
private val folderNames = java.util.concurrent.ConcurrentHashMap<String, String>()

/** A chosen folder's name. Asking Android for it can take a while, so it's done off the screen's thread. */
@Composable
private fun folderName(
    directory: String,
    empty: String,
    unavailable: String,
): String {
    if (directory.isBlank()) return empty
    val context = LocalContext.current
    val name by
        produceState(folderNames[directory] ?: " ", directory) {
            value = folderNames[directory] ?: " "
            val found =
                withContext(Dispatchers.IO) {
                    runCatching { DocumentFile.fromTreeUri(context, Uri.parse(directory))?.name }.getOrNull()
                }
            // Only a name that was found is kept: a folder can come back (an SD card put in again).
            if (found != null) folderNames[directory] = found else folderNames.remove(directory)
            value = found ?: unavailable
        }
    return name
}

/** Only there while a disc waits for its system (owner, 2026-12-31, B of mocks/which_system.py). */
@Composable
private fun DiscsToSort(enabled: Boolean) {
    val context = LocalContext.current
    val questions = remember { com.swordfish.lemuroid.lib.library.UnsureDiscs.questions(context) }.collectAsState().value.orEmpty()
    var asking by remember { mutableStateOf(false) }
    if (questions.isNotEmpty()) {
        LemuroidSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.settings_title_discs_to_sort)) },
            subtitle = { Text(text = pluralStringResource(R.plurals.settings_description_discs_to_sort, questions.size, questions.size)) },
            onClick = { asking = true },
            enabled = enabled,
        )
    }
    if (asking) {
        WhichSystemDialog(
            questions = remember { questions },
            onDone = { answered ->
                asking = false
                if (answered) LibraryIndexScheduler.scheduleLibrarySync(context)
            },
        )
    }
}

@Composable
private fun RomsSettings(
    state: SettingsViewModel.State,
    onChangeFolder: () -> Unit,
    onChangeSecondFolder: () -> Unit,
    onRemoveSecondFolder: () -> Unit,
    indexingInProgress: Boolean,
    scanInProgress: Boolean,
) {
    val context = LocalContext.current

    val currentDirectory = state.currentDirectory
    val emptyDirectory = stringResource(R.string.none)

    val unavailable = stringResource(R.string.second_directory_unavailable)
    val currentDirectoryName = folderName(currentDirectory, emptyDirectory, unavailable)

    val secondDirectoryName = folderName(state.secondDirectory, emptyDirectory, unavailable)

    LemuroidCardSettingsGroup(
        title = { GroupTitle(R.string.settings_group_games) },
        accent = SettingsGroupColors.GAMES,
        icon = Icons.Outlined.Folder,
    ) {
        LemuroidSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.directory)) },
            subtitle = { Text(text = currentDirectoryName) },
            onClick = { onChangeFolder() },
            enabled = !indexingInProgress,
        )
        LemuroidSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.second_directory)) },
            subtitle = { Text(text = secondDirectoryName) },
            onClick = { onChangeSecondFolder() },
            enabled = !indexingInProgress,
        )
        if (state.secondDirectory.isNotBlank()) {
            LemuroidSettingsMenuLink(
                title = { Text(text = stringResource(id = R.string.second_directory_remove)) },
                onClick = { onRemoveSecondFolder() },
                enabled = !indexingInProgress,
            )
        }
        if (scanInProgress) {
            LemuroidSettingsMenuLink(
                title = { Text(text = stringResource(id = R.string.stop)) },
                onClick = { LibraryIndexScheduler.cancelLibrarySync(context) },
            )
        } else {
            LemuroidSettingsMenuLink(
                title = { Text(text = stringResource(id = R.string.rescan)) },
                onClick = { LibraryIndexScheduler.scheduleLibrarySync(context) },
                enabled = !indexingInProgress,
            )
        }
        DiscsToSort(enabled = !indexingInProgress)
        LemuroidSettingsSwitch(
            state = booleanPreferenceState(R.string.pref_key_auto_scan, true),
            title = { Text(text = stringResource(id = R.string.settings_title_auto_scan)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_auto_scan)) },
        )
        LemuroidSettingsSwitch(
            state = booleanPreferenceState(R.string.pref_key_autosave, true),
            title = { Text(text = stringResource(id = R.string.settings_title_enable_autosave)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_enable_autosave)) },
        )
        // How often the timed Auto save runs (owner, 2026-12-24): 5, 10, 15 or 30 minutes.
        val intervals = com.swordfish.lemuroid.app.shared.game.AutoSaveIntervalSetting.VALUES
        LemuroidSettingsList(
            state =
                indexPreferenceState(
                    com.swordfish.lemuroid.app.shared.game.AutoSaveIntervalSetting.KEY,
                    com.swordfish.lemuroid.app.shared.game.AutoSaveIntervalSetting.DEFAULT,
                    intervals,
                ),
            title = { Text(text = stringResource(id = R.string.settings_title_auto_save_interval)) },
            items = intervals.map { stringResource(id = R.string.settings_auto_save_interval_minutes, it.toInt()) },
        )
    }
}
