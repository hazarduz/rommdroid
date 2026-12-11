package com.rommdroid

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rommdroid.data.Platforms
import com.rommdroid.ui.route
import com.rommdroid.ui.AppViewModel
import com.rommdroid.ui.LaunchDialog
import com.rommdroid.ui.components.EmptyState
import com.rommdroid.ui.components.retroBackdrop
import com.rommdroid.ui.screens.GameDetailScreen
import com.rommdroid.ui.screens.HomeScreen
import com.rommdroid.ui.screens.OnboardingScreen
import com.rommdroid.ui.screens.PlatformScreen
import com.rommdroid.ui.screens.SearchScreen
import com.rommdroid.ui.screens.SettingsScreen
import com.rommdroid.ui.screens.SystemsScreen
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.RomMDroidTheme
import com.rommdroid.ui.theme.Retro
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import java.io.File

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("systems", "Systems", Icons.Filled.Apps),
    Tab("search", "Search", Icons.Filled.Search),
    Tab("downloads", "Downloads", Icons.Filled.Download),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private val shoulder = MutableSharedFlow<Int>(extraBufferCapacity = 4)

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.updateSettings { s -> s.copy(romFolders = (s.romFolders + uri.toString()).distinct()) }
        }
    }

    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Android 13+: ask once, so download progress can show in the notification shade. */
    @androidx.compose.runtime.Composable
    private fun BiosPickerFor(p: com.rommdroid.data.Platform, game: com.rommdroid.data.Game?, settings: com.rommdroid.data.SettingsState, lib: com.rommdroid.data.LibraryState) {
        if (!com.rommdroid.data.BiosChoice.supports(p)) return
        val options = remember(p.id, lib.firmware, lib.biosVersion, biosVersion.value) { vm.repo.biosOptions(p) }
        com.rommdroid.ui.BiosPicker(p, game, settings, options, { key, value ->
            vm.updateSettings { s -> s.copy(biosChoices = if (value == null) s.biosChoices - key else s.biosChoices + (key to value)) }
        })
    }

    private fun askForNotifications() {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("rommdroid", MODE_PRIVATE)
        if (prefs.getBoolean("asked_notifications", false)) return
        prefs.edit().putBoolean("asked_notifications", true).apply()
        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    private val biosVersion = mutableStateOf(0)
    private val pickBios = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val sys = vm.repo.files.systemDir
        uris.forEach { uri ->
            runCatching {
                val name = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: return@runCatching
                contentResolver.openInputStream(uri)?.use { input -> File(sys, name).outputStream().use { input.copyTo(it) } }
            }
        }
        biosVersion.value++
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        (getSystemService(DISPLAY_SERVICE) as android.hardware.display.DisplayManager).registerDisplayListener(displayListener, null)
        lifecycleScope.launch { vm.settingsState.collect { refreshCompanion() } }
        // A game (possibly moved onto the other screen) has that screen; give it back afterwards.
        lifecycleScope.launch { com.rommdroid.game.GameSession.active.collect { refreshCompanion() } }
        setContent {
            RomMDroidTheme {
              val ra by vm.raState.collectAsStateWithLifecycle()
              val lists by vm.listsState.collectAsStateWithLifecycle()
              androidx.compose.runtime.CompositionLocalProvider(
                  com.rommdroid.ui.components.LocalArtwork provides vm.repo.artwork,
                  com.rommdroid.ui.LocalRa provides ra,
                  com.rommdroid.ui.LocalLists provides lists,
              ) {
                val nav = rememberNavController()
                val lib by vm.library.collectAsStateWithLifecycle()
                val settings by vm.settingsState.collectAsStateWithLifecycle()
                val cores by vm.coreStates.collectAsStateWithLifecycle()
                val launch by vm.launch.collectAsStateWithLifecycle()
                val update by vm.updateState.collectAsStateWithLifecycle()
                val dismissedUpdate by vm.dismissedUpdate.collectAsStateWithLifecycle()
                val autoUpdate by vm.autoUpdateCheck.collectAsStateWithLifecycle()
                val updateLater by vm.updatePromptDismissed.collectAsStateWithLifecycle()
                val wide = calculateWindowSizeClass(this).widthSizeClass != WindowWidthSizeClass.Compact
                val backStack by nav.currentBackStackEntryAsState()
                val route = backStack?.destination?.route
                val showNav = route in tabs.map { it.route }
                // The second screen follows the page open here.
                LaunchedEffect(backStack, lib) {
                    val args = backStack?.arguments
                    companionView.value = when (route) {
                        "game/{key}" -> lib.find(Uri.decode(args?.getString("key") ?: ""))?.let { com.rommdroid.ui.CompanionView.OfGame(it) }
                        "platform/{id}" -> Platforms.byId(args?.getString("id") ?: "")?.let { com.rommdroid.ui.CompanionView.OfPlatform(it) }
                        else -> null
                    } ?: com.rommdroid.ui.CompanionView.Home
                }

                LaunchedEffect(Unit) {
                    shoulder.collect { dir ->
                        val i = tabs.indexOfFirst { it.route == nav.currentDestination?.route }
                        if (i >= 0) nav.goTab(tabs[(i + dir + tabs.size) % tabs.size].route)
                    }
                }

                val start = if (settings.onboarded) "home" else "onboarding"
                Scaffold(
                    containerColor = Retro.Night,
                    bottomBar = { if (showNav && !wide) BottomNav(route) { nav.goTab(it) } },
                ) { pad ->
                    // The Scaffold's padding already covers the status and navigation bars; mark those
                    // insets as used so safeDrawingPadding below doesn't add them a second time.
                    Row(Modifier.fillMaxSize().retroBackdrop().padding(pad).consumeWindowInsets(pad)) {
                        if (showNav && wide) SideNav(route) { nav.goTab(it) }
                        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                            NavHost(nav, startDestination = start) {
                                composable("onboarding") {
                                    OnboardingScreen(settings, lib.connection, vm::updateSettings, vm::testRomm, { pickFolder.launch(null) }) {
                                        nav.navigate("home") { popUpTo("onboarding") { inclusive = true } }
                                    }
                                }
                                composable("home") {
                                    HomeScreen(
                                        lib,
                                        onPlatform = { nav.navigate("platform/${it.id}") },
                                        onGame = { nav.navigate("game/${Uri.encode(it.key)}") },
                                        onPlay = { vm.play(this@MainActivity, it) },
                                        onSettings = { nav.goTab("settings") },
                                        onRefresh = vm::refresh,
                                        onAllSystems = { nav.goTab("systems") },
                                        onOnDevice = { nav.navigate("ondevice") },
                                        raCard = { if (ra.signedIn) com.rommdroid.ui.RaProfileCard(ra) { nav.goTab("settings") } },
                                        lists = lists,
                                        onList = { nav.navigate(it.route()) },
                                        layout = settings.homeLayout,
                                        hidden = settings.homeHiddenSections,
                                        collapsed = settings.homeCollapsedSections,
                                        onToggleSection = { sec -> vm.updateSettings { s -> s.copy(homeCollapsed = if (sec.name in s.homeCollapsed) s.homeCollapsed - sec.name else s.homeCollapsed + sec.name) } },
                                        onMoveSection = { sec, by -> vm.updateSettings { it.moveHomeSection(sec, by) } },
                                        onRemoveSection = { sec -> vm.updateSettings { it.copy(homeHidden = it.homeHidden + sec.name) } },
                                        banner = {
                                            if (updateLater) com.rommdroid.ui.UpdateBanner(update, dismissedUpdate, vm::installUpdate, { startActivity(vm.updates.permissionIntent()) }, vm::dismissUpdate)
                                        },
                                    )
                                }
                                com.rommdroid.data.GameList.entries.forEach { list ->
                                    composable(list.route()) {
                                        com.rommdroid.ui.ListScreen(
                                            list, lists, lib, onBack = { nav.popBackStack() },
                                            onGame = { nav.navigate("game/${Uri.encode(it.key)}") },
                                            onAdd = { nav.navigate(list.route() + "/add") },
                                            onRemove = { vm.lists.remove(list, listOf(it)) },
                                        )
                                    }
                                    composable(list.route() + "/add") {
                                        com.rommdroid.ui.AddGamesScreen(list, lists, lib, onBack = { nav.popBackStack() }) { picked ->
                                            vm.lists.add(list, picked)
                                            nav.popBackStack()
                                        }
                                    }
                                }
                                composable("arrangehome") {
                                    com.rommdroid.ui.ArrangeHomeScreen(settings, vm::updateSettings) { nav.popBackStack() }
                                }
                                composable("ondevice") {
                                    com.rommdroid.ui.screens.OnDeviceScreen(lib, onBack = { nav.popBackStack() }) { nav.navigate("game/${Uri.encode(it.key)}") }
                                }
                                composable("systems") { SystemsScreen(lib) { nav.navigate("platform/${it.id}") } }
                                composable("downloads") {
                                    com.rommdroid.ui.DownloadsScreen(lib,
                                        onGame = { nav.navigate("game/${Uri.encode(it.key)}") },
                                        onCancel = vm.repo::cancelDownload,
                                        onResume = { askForNotifications(); vm.repo.download(it) },
                                        onRemove = vm.repo::deleteDownload)
                                }
                                composable("search") { SearchScreen(lib) { nav.navigate("game/${Uri.encode(it.key)}") } }
                                composable("settings") {
                                    val sys = vm.repo.files.systemDir
                                    // BIOS files: the top of the BIOS folder plus the 3DS keys (not the emulators' own data folders).
                                    val localBios = remember(biosVersion.value, lib.biosVersion) {
                                        (sys.listFiles().orEmpty().filter { it.isFile } + File(sys, "citra/sysdata").listFiles().orEmpty().filter { it.isFile })
                                            .filter { !it.name.endsWith(".part") && !it.name.startsWith(".") }
                                            .map { com.rommdroid.ui.LocalBios(it.relativeTo(sys).path, it.length()) }
                                    }
                                    val bios = localBios.map { it.path }.sorted()
                                    val patchNotes = remember { com.rommdroid.update.PatchNotes.load(this@MainActivity) }
                                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                                    SettingsScreen(
                                        settings, lib, cores, vm.cores.abi, bios,
                                        onUpdate = vm::updateSettings, onTestRomm = vm::testRomm,
                                        onAddFolder = { pickFolder.launch(null) }, onImportBios = { pickBios.launch(arrayOf("*/*")) },
                                        onDownloadCore = { vm.downloadCore(it) }, onDeleteCore = vm::deleteCore,
                                        onSyncNow = vm::refresh, onClearArtwork = vm.repo::clearArtwork,
                                        homeLayout = { com.rommdroid.ui.HomeLayoutSettings(settings) { nav.navigate("arrangehome") } },
                                        rommBios = {
                                            com.rommdroid.ui.BiosFilesSection(
                                                lib, settings, localBios, vm.repo::platformOf, vm.repo::isInstalled,
                                                onDownload = { vm.repo.downloadFirmwareInBackground(it) },
                                                onExport = { scope.launch { vm.repo.exportFirmware() } },
                                                onImport = { pickBios.launch(arrayOf("*/*")) },
                                                onUpdate = vm::updateSettings,
                                            )
                                        },
                                        screens = {
                                            val second = remember(settings) { com.rommdroid.game.Displays.second(this@MainActivity)?.let { com.rommdroid.game.Displays.info(it) } }
                                            com.rommdroid.ui.ScreensSettings(settings, second, vm::updateSettings)
                                        },
                                        retroArch = {
                                            com.rommdroid.ui.RetroArchSettings(settings, vm.retroArch.isInstalled(), playStoreBuild = vm.retroArch.isPlayStoreBuild(), onUpdate = { change ->
                                                vm.updateSettings(change)
                                                if (vm.settings.value.useRetroArch && android.os.Build.VERSION.SDK_INT < 29) {
                                                    storagePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                                }
                                            }) {
                                                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.retroarch.com/?page=platforms")))
                                            }
                                        },
                                        retroAchievements = {
                                            com.rommdroid.ui.RaSettings(ra, vm::raSignIn, vm.ra::signOut, vm::raSync)
                                        },
                                        updates = {
                                            com.rommdroid.ui.UpdateSettings(
                                                update, vm.updates.currentVersion, vm.updates.repo, autoUpdate, vm::setAutoUpdateCheck,
                                                { vm.checkForUpdates() }, vm::installUpdate, { startActivity(vm.updates.permissionIntent()) },
                                                patchNotes = patchNotes,
                                            )
                                        },
                                    )
                                }
                                composable("platform/{id}") { e ->
                                    val p = Platforms.byId(e.arguments?.getString("id") ?: "")
                                    if (p == null) EmptyState("Unknown system", "") else
                                        PlatformScreen(p, lib, settings, p.core?.let { cores[it] }, onBack = { nav.popBackStack() },
                                            onGame = { nav.navigate("game/${Uri.encode(it.key)}") },
                                            bios = { BiosPickerFor(p, null, settings, lib) })
                                }
                                composable("game/{key}") { e ->
                                    val key = Uri.decode(e.arguments?.getString("key") ?: "")
                                    val game = lib.find(key)
                                        ?: (lists.favourites + lists.toPlay).firstOrNull { it.game.key == key }?.game
                                    if (game == null) EmptyState("Game not found", "It may have been removed from its source.")
                                    else GameDetailScreen(
                                        game, lib, settings,
                                        onBack = { nav.popBackStack() },
                                        onPlay = { if (game.key !in lib.downloaded) askForNotifications(); vm.play(this@MainActivity, game) },
                                        onPlayExternal = { vm.play(this@MainActivity, game, forceExternal = true) },
                                        onPlayRetroArch = if (game.platform?.core != null && vm.retroArch.isInstalled()) {
                                            { vm.play(this@MainActivity, game, forceRetroArch = true) }
                                        } else null,
                                        onDownload = { askForNotifications(); vm.repo.download(game) },
                                        onCancelDownload = { vm.repo.cancelDownload(game) },
                                        onDelete = { vm.repo.deleteDownload(game) },
                                        listButtons = { com.rommdroid.ui.ListButtons(game, lists, { vm.lists.toggle(it, game) }) },
                                        bios = { game.platform?.let { BiosPickerFor(it, game, settings, lib) } },
                                        companion = companionShown.value,
                                        achievements = {
                                            val flow = remember(game.key, ra.signedIn, ra.gameId(game)) { vm.ra.gameState(game) }
                                            com.rommdroid.ui.AchievementsSection(flow) { nav.goTab("settings") }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                LaunchDialog(launch, vm::dismissLaunch)
                if (!updateLater && launch is com.rommdroid.ui.LaunchState.Idle) {
                    com.rommdroid.ui.UpdateDialog(update, vm::installUpdate, { startActivity(vm.updates.permissionIntent()) }, vm::updateLater)
                }
              }
            }
        }
    }

    // ---------- Second screen (AYN Thor bottom screen, external display) ----------

    private val companionView = androidx.compose.runtime.mutableStateOf<com.rommdroid.ui.CompanionView>(com.rommdroid.ui.CompanionView.Home)
    private val companionShown = androidx.compose.runtime.mutableStateOf(false)
    private var companion: com.rommdroid.ui.CompanionPresentation? = null
    private var started = false
    private val displayListener = object : android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshCompanion()
        override fun onDisplayRemoved(displayId: Int) = refreshCompanion()
        override fun onDisplayChanged(displayId: Int) = refreshCompanion()
    }

    private fun refreshCompanion() {
        val want = started && vm.settingsState.value.companionScreen && !com.rommdroid.game.GameSession.active.value
        val display = if (want) com.rommdroid.game.Displays.others(this, @Suppress("DEPRECATION") windowManager.defaultDisplay.displayId).firstOrNull() else null
        val current = companion
        if (current != null && (display == null || current.display.displayId != display.displayId)) {
            runCatching { current.dismiss() }
            companion = null
        }
        if (display != null && companion == null) {
            companion = com.rommdroid.ui.CompanionPresentation(this, display) { CompanionContent() }.also { p ->
                runCatching { p.show() }.onFailure { companion = null }
            }
        }
        companionShown.value = companion != null
    }

    @androidx.compose.runtime.Composable
    private fun CompanionContent() {
        val lib by vm.library.collectAsStateWithLifecycle()
        val settings by vm.settingsState.collectAsStateWithLifecycle()
        val ra by vm.raState.collectAsStateWithLifecycle()
        androidx.compose.runtime.CompositionLocalProvider(
            com.rommdroid.ui.components.LocalArtwork provides vm.repo.artwork,
            com.rommdroid.ui.LocalRa provides ra,
        ) {
            com.rommdroid.ui.CompanionScreen(companionView.value, com.rommdroid.ui.CompanionData(
                lib, settings,
                firmwareFor = vm.repo::firmwareFor, isInstalled = vm.repo::isInstalled,
                runsIn = { p ->
                    if (settings.useBuiltIn(p)) "RomMDroid (${p.core} core)"
                    else com.rommdroid.game.ExternalEmulators.describe(this@MainActivity, p)
                },
                achievements = { game ->
                    val flow = remember(game.key, ra.signedIn, ra.gameId(game)) { vm.ra.gameState(game) }
                    com.rommdroid.ui.AchievementsSection(flow) {}
                },
            ))
        }
    }

    override fun onStart() {
        super.onStart()
        started = true
        refreshCompanion()
    }

    override fun onStop() {
        started = false
        refreshCompanion()
        super.onStop()
    }

    override fun onDestroy() {
        (getSystemService(DISPLAY_SERVICE) as android.hardware.display.DisplayManager).unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        vm.resumeUpdateIfAllowed()
        // Back from RetroArch: pick up any achievements unlocked there.
        if (vm.returnedFromRetroArch) { vm.returnedFromRetroArch = false; vm.raSync() }
    }

    /** L1 / R1 on a controller switch between the main tabs. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1 -> { shoulder.tryEmit(-1); return true }
            KeyEvent.KEYCODE_BUTTON_R1 -> { shoulder.tryEmit(1); return true }
        }
        return super.onKeyDown(keyCode, event)
    }
}

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo("home") { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
internal fun BottomNav(route: String?, onSelect: (String) -> Unit) {
    NavigationBar(containerColor = Retro.Panel) {
        tabs.forEach { t ->
            NavigationBarItem(
                selected = route == t.route, onClick = { onSelect(t.route) },
                icon = { Icon(t.icon, t.label) },
                label = { Text(t.label.uppercase(), fontFamily = LabelFont, fontSize = 9.sp, maxLines = 1, softWrap = false) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Retro.Night, indicatorColor = Retro.Mint, selectedTextColor = Retro.Mint, unselectedIconColor = Retro.InkDim, unselectedTextColor = Retro.InkDim),
            )
        }
    }
}

@Composable
internal fun SideNav(route: String?, onSelect: (String) -> Unit) {
    NavigationRail(containerColor = Retro.Panel.copy(alpha = 0.9f), header = { com.rommdroid.ui.screens.LogoMark() }) {
        tabs.forEach { t ->
            NavigationRailItem(
                selected = route == t.route, onClick = { onSelect(t.route) },
                icon = { Icon(t.icon, t.label) },
                label = { Text(t.label.uppercase(), fontFamily = LabelFont, fontSize = 9.sp, maxLines = 1, softWrap = false) },
                colors = NavigationRailItemDefaults.colors(selectedIconColor = Retro.Night, indicatorColor = Retro.Mint, selectedTextColor = Retro.Mint, unselectedIconColor = Retro.InkDim, unselectedTextColor = Color(0xFF9A98B3)),
            )
        }
    }
}
