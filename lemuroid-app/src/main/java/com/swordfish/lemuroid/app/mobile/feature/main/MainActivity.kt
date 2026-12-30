package com.swordfish.lemuroid.app.mobile.feature.main

import com.swordfish.lemuroid.app.mobile.feature.buttonmapping.ShortcutsEditor
import kotlinx.coroutines.flow.first
import com.swordfish.lemuroid.app.shared.input.InputKey
import com.swordfish.lemuroid.app.mobile.feature.buttonmapping.ButtonMappingSettingsScreen
import com.swordfish.lemuroid.app.shared.game.GameShortcutsSetting
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.swordfish.lemuroid.app.shared.tiles.SystemTileColors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fredporciuncula.flow.preferences.FlowSharedPreferences
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.activity.ActivityScreen
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import com.swordfish.lemuroid.app.mobile.feature.activity.ActivityViewModel
import com.swordfish.lemuroid.app.mobile.feature.apps.AppsScreen
import com.swordfish.lemuroid.app.mobile.feature.apps.HiddenAppsScreen
import com.swordfish.lemuroid.app.mobile.feature.favorites.FavoritesScreen
import com.swordfish.lemuroid.app.mobile.feature.favorites.FavoritesViewModel
import com.swordfish.lemuroid.app.mobile.feature.games.GamesScreen
import com.swordfish.lemuroid.app.mobile.feature.games.GamesViewModel
import com.swordfish.lemuroid.app.mobile.feature.home.HomeScreen
import com.swordfish.lemuroid.app.mobile.feature.home.HomeViewModel
import com.swordfish.lemuroid.app.mobile.feature.search.SearchScreen
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CenterCardHost
import com.swordfish.lemuroid.app.mobile.feature.search.SearchViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.advanced.AdvancedSettingsScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.advanced.AdvancedSettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.bios.BiosScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.bios.BiosSettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.coreselection.CoresSelectionScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.coreselection.CoresSelectionViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.general.SettingsScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.general.SettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.inputdevices.InputDevicesSettingsScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.inputdevices.InputDevicesSettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.shortcuts.ShortcutsGenerator
import com.swordfish.lemuroid.app.mobile.feature.systems.ALL_SYSTEMS_ID
import com.swordfish.lemuroid.app.mobile.feature.systems.MetaSystemsScreen
import com.swordfish.lemuroid.app.mobile.feature.systems.MetaSystemsViewModel
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.AppTheme
import com.swordfish.lemuroid.app.shared.GameInteractor
import com.swordfish.lemuroid.app.shared.game.BaseGameActivity
import com.swordfish.lemuroid.app.shared.game.GameLauncher
import com.swordfish.lemuroid.app.shared.input.InputDeviceManager
import com.swordfish.lemuroid.app.shared.launcher.HomeLauncher
import com.swordfish.lemuroid.app.shared.main.BusyActivity
import com.swordfish.lemuroid.app.shared.main.GameLaunchTaskHandler
import com.swordfish.lemuroid.app.shared.settings.SettingsInteractor
import com.swordfish.lemuroid.app.shared.settings.SettingsSnapshot
import com.swordfish.lemuroid.app.shared.sounds.NavigationSounds
import com.swordfish.lemuroid.app.shared.storage.PublicStorageAccess
import com.swordfish.lemuroid.common.coroutines.safeLaunch
import com.swordfish.lemuroid.ext.feature.review.ReviewManager
import com.swordfish.lemuroid.lib.android.RetrogradeComponentActivity
import com.swordfish.lemuroid.lib.bios.BiosManager
import com.swordfish.lemuroid.lib.core.CoresSelection
import com.swordfish.lemuroid.lib.injection.PerActivity
import com.swordfish.lemuroid.lib.library.MetaSystemID
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import com.swordfish.lemuroid.lib.savesync.SaveSyncManager
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import dagger.Provides
import de.charlex.compose.material3.HtmlText
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import javax.inject.Inject

@OptIn(DelicateCoroutinesApi::class)
class MainActivity : RetrogradeComponentActivity(), BusyActivity {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Pixel frontend: L1 / R1 move between the tabs, wherever the focus is (owner, 2026-12-21).
        val shoulder =
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_L1 -> -1
                KeyEvent.KEYCODE_BUTTON_R1 -> 1
                else -> 0
            }
        val onShoulder = PixelShoulders.onShoulder
        if (shoulder != 0 && onShoulder != null) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) onShoulder(shoulder)
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode in CURSOR_KEYS) {
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelListCursor.restoreIfLost()
        }
        val handled = super.dispatchKeyEvent(event)
        NavigationSounds.onKeyEvent(this, event, handled)
        return handled
    }

    @Inject
    lateinit var gameLaunchTaskHandler: GameLaunchTaskHandler

    @Inject
    lateinit var saveSyncManager: SaveSyncManager

    @Inject
    lateinit var retrogradeDb: RetrogradeDatabase

    @Inject
    lateinit var gameInteractor: GameInteractor

    @Inject
    lateinit var biosManager: BiosManager

    @Inject
    lateinit var lemuroidLibrary: com.swordfish.lemuroid.lib.library.LemuroidLibrary

    @Inject
    lateinit var coresSelection: CoresSelection

    @Inject
    lateinit var settingsInteractor: SettingsInteractor

    @Inject
    lateinit var inputDeviceManager: InputDeviceManager

    private val reviewManager = ReviewManager()

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(applicationContext, saveSyncManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        SystemTileColors.refresh(SharedPreferencesHelper.getSharedPreferences(applicationContext))

        GlobalScope.safeLaunch {
            reviewManager.initialize(applicationContext)
        }

        // When used as the home screen, Back on the main screen has nowhere to go: stay here
        // instead of closing (screens inside the app still handle Back first).
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (HomeLauncher.isHomeIntent(intent) || HomeLauncher.isDefaultHome(this@MainActivity)) return
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            },
        )

        NavigationSounds.preload(applicationContext)

        com.swordfish.lemuroid.app.shared.KidsMode.isOn(applicationContext)
        setContent {
            val navController = rememberNavController()
            // Kids mode (owner, 2026-12-20): only the kids' carousel until a grown-up unlocks.
            val kids = com.swordfish.lemuroid.app.shared.KidsMode.state.collectAsState().value
            OnTV {
                if (kids) {
                    // Always Pixel (owner, 2026-12-29): see PixelStyleSetting.
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.LibraryTheme {
                        com.swordfish.lemuroid.app.mobile.feature.kids.KidsHomeScreen(
                            retrogradeDb = retrogradeDb,
                            onPlay = { gameInteractor.onGamePlay(it) },
                        )
                    }
                } else {
                    MainScreen(navController)
                }
                CenterCardHost()
            }
        }

        if (savedInstanceState == null) {
            PublicStorageAccess.requestIfNeeded(this)
        }
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.delay(1_500)
            ActivityViewModel.prepare(applicationContext, retrogradeDb)
        }
        // Only while the library is on screen: a game starting stops it.
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                com.swordfish.lemuroid.app.shared.library.AutoScan.run(applicationContext, lemuroidLibrary, retrogradeDb)
            }
        }
    }

    private val watchCursor =
        Modifier.onFocusChanged { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelListCursor.present = it.hasFocus }

    private val tv by lazy { com.swordfish.lemuroid.app.tv.shared.TVHelper.isTV(this) }

    /**
     * On a TV everything is a quarter larger, to read from the sofa, and stays clear of the edges, which
     * some TVs cut off (owner's mock, 2026-12-29). Elsewhere nothing changes.
     */
    @Composable
    private fun OnTV(content: @Composable () -> Unit) {
        if (!tv) {
            Box(modifier = Modifier.fillMaxSize().then(watchCursor)) { content() }
            return
        }
        val density = androidx.compose.ui.platform.LocalDensity.current
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(watchCursor)
                    .background(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack)
                    .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides
                    androidx.compose.ui.unit.Density(density.density * TV_SCALE, density.fontScale),
                content = content,
            )
        }
    }

    override fun onStop() {
        super.onStop()
        // Keep the copy of the settings in Lemuroid/settings up to date.
        val context = applicationContext
        GlobalScope.safeLaunch { SettingsSnapshot.save(context) }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        hideStatusBar()
        // Unlocked: the list shows its cursor again at once, not only from the next press.
        window.decorView.post { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelListCursor.restoreIfLost() }
    }

    /** The status bar stays out of the way, as in games; swiping down from the top shows it briefly. */
    private fun hideStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onResume() {
        super.onResume()
        // Screenshots taken in the game (another process) show up when the library comes back.
        com.swordfish.lemuroid.app.shared.screenshots.ScreenshotManager.refresh()
        // A game that crashed inside its emulator only kills the game process: the app itself keeps
        // running, so check for it each time the library comes back (2026-12-09).
        com.swordfish.lemuroid.app.shared.CrashLog.recordPreviousExits(applicationContext)
        SystemTileColors.refresh(SharedPreferencesHelper.getSharedPreferences(applicationContext))
        // First launch after a reinstall: bring back the settings kept in Lemuroid/settings as soon
        // as "All files access" is allowed, then reload so they take effect.
        if (SettingsSnapshot.restoreIfNeeded(applicationContext)) {
            recreate()
            return
        }
        // Games started in their own task (home screen mode) don't report back when they end.
        if (GameLauncher.pendingBackgroundWork) {
            GameLauncher.pendingBackgroundWork = false
            gameLaunchTaskHandler.rescheduleBackgroundWork(applicationContext)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MainScreen(navController: NavHostController) {
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.LibraryTheme {
            val navBackStackEntry = navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry.value?.destination
            val currentRoute =
                currentDestination?.route
                    ?.let { MainRoute.findByRoute(it) }
                    ?: MainRoute.HOME

            val infoDialogDisplayed =
                remember {
                    mutableStateOf(false)
                }

            LaunchedEffect(currentRoute) {
                mainViewModel.changeRoute(currentRoute)
            }

            val selectedGameState =
                remember {
                    mutableStateOf<Game?>(null)
                }

            val onGameLongClick = { game: Game ->
                selectedGameState.value = game
            }

            val onGameClick = { game: Game ->
                gameInteractor.onGamePlay(game)
            }

            val onGameFavoriteToggle = { game: Game, isFavorite: Boolean ->
                gameInteractor.onFavoriteToggle(game, isFavorite)
            }

            val onHelpPressed = {
                infoDialogDisplayed.value = true
            }

            val mainUIState =
                mainViewModel.state
                    .collectAsState(MainViewModel.UiState())
                    .value

            // Vertical layout: one bar on the left for the main pages. The top bar stays on Search (it
            // holds the search box) and on the inner pages (title and back button).
            // Pixel frontend (owner, 2026-12-21): pixel tabs on top and button hints below, on every
            // screen shape, so no vertical bar and no Material bars.
            val pixel = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()
            // Another theme on a TV: Lemuroid's own TV screens, made for a remote.
            LaunchedEffect(pixel) {
                if (tv && !pixel) {
                    startActivity(Intent(this@MainActivity, com.swordfish.lemuroid.app.tv.main.MainTVActivity::class.java))
                    finish()
                }
            }
            val railVisible = !pixel && rememberVerticalBar() && currentRoute.showBottomNavigation
            // 4:3 screens (RPC): no top bar on the main pages either way; Settings sits in the bar.
            val fourThree = remember { GameShortcutsSetting.defaultNested(applicationContext) }
            val noTopBar = !pixel && (railVisible || fourThree) && currentRoute.showBottomNavigation

            Scaffold(
                topBar = {
                    if (pixel && (currentRoute.showBottomNavigation || currentRoute.root == MainRoute.SETTINGS)) {
                        // Settings is a Pixel tab too; its inner pages keep the tabs (owner, 2026-12-23).
                        androidx.compose.foundation.layout.Column {
                            PixelTabBar(
                                currentRoute = currentRoute,
                                navController = navController,
                                operationInProgress = mainUIState.operationInProgress == true,
                            )
                            if (currentRoute.root == MainRoute.SETTINGS) PixelPageHeader(currentRoute)
                        }
                    } else if (!noTopBar || currentRoute == MainRoute.SEARCH) {
                        MainTopBar(
                            currentRoute = currentRoute,
                            navController = navController,
                            onHelpPressed = onHelpPressed,
                            mainUIState = mainUIState,
                            onUpdateQueryString = { mainViewModel.changeQueryString(it) },
                        )
                    }
                },
                bottomBar = {
                    if (pixel) {
                        if (currentRoute.showBottomNavigation || currentRoute.root == MainRoute.SETTINGS) PixelHints(currentRoute)
                    } else if (!railVisible) {
                        MainNavigationBar(currentRoute, navController)
                    }
                },
            ) { padding ->
                Row(
                    modifier =
                        if (noTopBar && currentRoute != MainRoute.SEARCH) {
                            Modifier.fillMaxSize().windowInsetsPadding(topSafeInsets())
                        } else {
                            Modifier.fillMaxSize()
                        },
                ) {
                    if (railVisible) {
                        MainNavigationRail(
                            currentRoute = currentRoute,
                            navController = navController,
                            onHelpPressed = onHelpPressed,
                            operationsInProgress = mainUIState.operationInProgress,
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                NavHost(
                    modifier = Modifier.fillMaxSize(),
                    navController = navController,
                    startDestination = MainRoute.HOME.route,
                    enterTransition = {
                        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelPages.enter(
                            pixel,
                            initialState.destination.route,
                            targetState.destination.route,
                        )
                    },
                    exitTransition = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelPages.exit(pixel) },
                ) {
                    composable(MainRoute.HOME) {
                        HomeScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory =
                                        HomeViewModel.Factory(
                                            applicationContext,
                                            retrogradeDb,
                                            coresSelection,
                                        ),
                                ),
                            onGameClick = onGameClick,
                            onGameLongClick = onGameLongClick,
                            onGameFavoriteToggle = onGameFavoriteToggle,
                            onOpenCoreSelection = { navController.navigateToRoute(MainRoute.SETTINGS_CORES_SELECTION) },
                        )
                    }
                    composable(MainRoute.FAVORITES) {
                        FavoritesScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory = FavoritesViewModel.Factory(retrogradeDb),
                                ),
                            onGameClick = onGameClick,
                            onGameLongClick = onGameLongClick,
                            onGameFavoriteToggle = onGameFavoriteToggle,
                        )
                    }
                    composable(MainRoute.ACTIVITY) {
                        ActivityScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory = ActivityViewModel.Factory(applicationContext, retrogradeDb),
                                ),
                        )
                    }
                    composable(MainRoute.APPS) {
                        AppsScreen(modifier = Modifier.padding(padding))
                    }
                    composable(MainRoute.SEARCH) {
                        SearchScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory = SearchViewModel.Factory(retrogradeDb),
                                ),
                            searchQuery = mainUIState.searchQuery,
                            onGameClick = onGameClick,
                            onGameLongClick = onGameLongClick,
                            onGameFavoriteToggle = onGameFavoriteToggle,
                            onResetSearchQuery = { mainViewModel.changeQueryString("") },
                            onQueryChange = { mainViewModel.changeQueryString(it) },
                        )
                    }
                    composable(MainRoute.SYSTEMS) {
                        MetaSystemsScreen(
                            modifier = Modifier.padding(padding),
                            navController = navController,
                            viewModel =
                                viewModel(
                                    factory =
                                        MetaSystemsViewModel.Factory(
                                            retrogradeDb,
                                            applicationContext,
                                        ),
                                ),
                        )
                    }
                    composable(MainRoute.SYSTEM_GAMES) { entry ->
                        val metaSystemId = entry.arguments?.getString("metaSystemId")
                        GamesScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory =
                                        GamesViewModel.Factory(
                                            retrogradeDb,
                                            metaSystemId?.takeIf { it != ALL_SYSTEMS_ID }?.let { MetaSystemID.valueOf(it) },
                                        ),
                                ),
                            onGameClick = onGameClick,
                            onGameLongClick = onGameLongClick,
                            onGameFavoriteToggle = onGameFavoriteToggle,
                        )
                    }
                    composable(MainRoute.SETTINGS) {
                        SettingsScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory =
                                        SettingsViewModel.Factory(
                                            applicationContext,
                                            settingsInteractor,
                                            saveSyncManager,
                                            FlowSharedPreferences(
                                                SharedPreferencesHelper.getLegacySharedPreferences(
                                                    applicationContext,
                                                ),
                                            ),
                                        ),
                                ),
                            navController = navController,
                            retrogradeDb = retrogradeDb,
                            onHelp = onHelpPressed,
                        )
                    }
                    composable(MainRoute.SETTINGS_ADVANCED) {
                        AdvancedSettingsScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory =
                                        AdvancedSettingsViewModel.Factory(
                                            applicationContext,
                                            settingsInteractor,
                                        ),
                                ),
                            navController = navController,
                        )
                    }
                    composable(MainRoute.SETTINGS_BIOS) {
                        BiosScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory = BiosSettingsViewModel.Factory(biosManager),
                                ),
                        )
                    }
                    composable(MainRoute.SETTINGS_CORES_SELECTION) {
                        CoresSelectionScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory =
                                        CoresSelectionViewModel.Factory(
                                            applicationContext,
                                            coresSelection,
                                        ),
                                ),
                        )
                    }
                    composable(MainRoute.SETTINGS_SHORTCUTS) {
                        ShortcutsEditor(
                            modifier = Modifier.padding(padding),
                            translate = { event ->
                                inputDeviceManager.getInputBindingsObservable().first()(event.device)[InputKey(event.keyCode)]?.keyCode
                                    ?: event.keyCode
                            },
                            onDone = { navController.popBackStack() },
                        )
                    }
                    composable(MainRoute.SETTINGS_BUTTON_MAPPING) {
                        ButtonMappingSettingsScreen(
                            modifier = Modifier.padding(padding),
                            translate = { event ->
                                inputDeviceManager.getInputBindingsObservable().first()(event.device)[InputKey(event.keyCode)]?.keyCode
                                    ?: event.keyCode
                            },
                        )
                    }
                    composable(MainRoute.SETTINGS_INPUT_DEVICES) {
                        InputDevicesSettingsScreen(
                            modifier = Modifier.padding(padding),
                            viewModel =
                                viewModel(
                                    factory =
                                        InputDevicesSettingsViewModel.Factory(
                                            applicationContext,
                                            inputDeviceManager,
                                        ),
                                ),
                        )
                    }
                    composable(MainRoute.SETTINGS_HIDDEN_APPS) {
                        HiddenAppsScreen(modifier = Modifier.padding(padding))
                    }
                    composable(MainRoute.SETTINGS_KIDS_APPS) {
                        HiddenAppsScreen(modifier = Modifier.padding(padding), kids = true)
                    }
                }
                    }
                }
            }

            MainGameContextActions(
                selectedGameState = selectedGameState,
                shortcutSupported = gameInteractor.supportShortcuts(),
                onGamePlay = { gameInteractor.onGamePlay(it, forceResume = true) },
                onGameRestart = { gameInteractor.onGameRestart(it) },
                onFavoriteToggle = { game: Game, isFavorite: Boolean ->
                    gameInteractor.onFavoriteToggle(game, isFavorite)
                },
                onCreateShortcut = { gameInteractor.onCreateShortcut(it) },
            )

            if (infoDialogDisplayed.value) {
                val message =
                    remember {
                        val systemFolders =
                            SystemID.values()
                                .joinToString(", ") { "<i>${it.dbname}</i>" }

                        getString(R.string.lemuroid_help_content)
                            .replace("\$SYSTEMS", systemFolders)
                    }

                AlertDialog(
                    text = {
                        com.swordfish.lemuroid.app.mobile.shared.compose.ui.KeepStatusBarHidden()
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            HtmlText(text = message)
                        }
                    },
                    onDismissRequest = { infoDialogDisplayed.value = false },
                    confirmButton = { },
                )
            }
        }
    }

    override fun activity(): Activity = this

    override fun isBusy(): Boolean = mainViewModel.state.value.operationInProgress ?: false

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            BaseGameActivity.REQUEST_PLAY_GAME -> {
                GlobalScope.safeLaunch {
                    gameLaunchTaskHandler.handleGameFinish(
                        true,
                        this@MainActivity,
                        resultCode,
                        data,
                    )
                    // The recent games on the TV's own home screen.
                    if (tv) com.swordfish.lemuroid.app.tv.channel.ChannelUpdateWork.enqueue(applicationContext)
                }
            }
        }
    }

    companion object {
        private const val TV_SCALE = 1.25f

        // Keys that need the cursor somewhere: moving, opening, favourite, options.
        private val CURSOR_KEYS =
            setOf(
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_BUTTON_A,
                KeyEvent.KEYCODE_BUTTON_X,
                KeyEvent.KEYCODE_BUTTON_Y,
            )
    }

    @dagger.Module
    abstract class Module {
        @dagger.Module
        companion object {
            @Provides
            @PerActivity
            @JvmStatic
            fun settingsInteractor(
                activity: MainActivity,
                directoriesManager: DirectoriesManager,
            ) = SettingsInteractor(activity, directoriesManager)

            @Provides
            @PerActivity
            @JvmStatic
            fun gameInteractor(
                activity: MainActivity,
                retrogradeDb: RetrogradeDatabase,
                shortcutsGenerator: ShortcutsGenerator,
                gameLauncher: GameLauncher,
            ) = GameInteractor(activity, retrogradeDb, false, shortcutsGenerator, gameLauncher)
        }
    }
}
