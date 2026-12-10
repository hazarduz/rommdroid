package com.rommdroid.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rommdroid.RomMDroidApp
import com.rommdroid.data.CoreManager
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.LibraryState
import com.rommdroid.data.SettingsState
import com.rommdroid.game.GameActivity
import com.rommdroid.data.BiosChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed interface LaunchState {
    data object Idle : LaunchState
    data class Working(val game: Game, val step: String, val progress: Float?) : LaunchState
    data class Failed(val game: Game, val message: String) : LaunchState
    /** A question before launching: [confirm] carries on, dismissing cancels. */
    data class Confirm(val game: Game, val title: String, val message: String, val confirmLabel: String, val confirm: () -> Unit) : LaunchState
}

class AppViewModel : ViewModel() {
    private val app = RomMDroidApp.instance
    val repo = app.repo
    val settings = app.settings
    val cores = app.cores

    val library: StateFlow<LibraryState> = repo.state
    val settingsState: StateFlow<SettingsState> = settings.state
    val coreStates: StateFlow<Map<String, CoreManager.CoreState>> = cores.states
    val updates = app.updates
    val updateState = updates.state
    val dismissedUpdate = kotlinx.coroutines.flow.MutableStateFlow(updates.dismissedVersion)
    val autoUpdateCheck = kotlinx.coroutines.flow.MutableStateFlow(updates.autoCheck)

    /** "Later" on the launch prompt: don't ask again until the app is next launched. */
    val updatePromptDismissed = kotlinx.coroutines.flow.MutableStateFlow(false)

    val ra = app.ra
    val raState = ra.state
    val lists = app.lists
    val listsState = lists.state

    init {
        viewModelScope.launch { updates.checkOnLaunch() }
        // Sync RetroAchievements at launch and whenever the set of games changes.
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        viewModelScope.launch {
            library.map { lib -> lib.local.map { it.key + ":" + it.raId } + lib.romm.size.toString() }
                .distinctUntilChanged()
                .debounce(1500)
                .collect { ra.sync(library.value.all) }
        }
    }

    suspend fun raSignIn(user: String, key: String) = ra.signIn(user, key).also { if (it.isSuccess) ra.sync(library.value.all) }
    fun raSync() = ra.sync(library.value.all)

    fun updateLater() { updatePromptDismissed.value = true }

    fun checkForUpdates() = viewModelScope.launch { updates.check() }
    fun installUpdate(release: com.rommdroid.update.AppRelease) = viewModelScope.launch { updates.downloadAndInstall(release) }
    fun dismissUpdate(release: com.rommdroid.update.AppRelease) { updates.dismissedVersion = release.version; dismissedUpdate.value = release.version }
    fun setAutoUpdateCheck(v: Boolean) { updates.autoCheck = v; autoUpdateCheck.value = v; if (v) viewModelScope.launch { updates.check() } }

    /** After the user comes back from allowing installs, carry on with the update. */
    fun resumeUpdateIfAllowed() {
        val st = updates.state.value
        if (st is com.rommdroid.update.UpdateState.NeedsPermission && updates.canInstall()) installUpdate(st.release)
    }

    private val _launch = MutableStateFlow<LaunchState>(LaunchState.Idle)
    val launch: StateFlow<LaunchState> = _launch.asStateFlow()

    fun dismissLaunch() { _launch.value = LaunchState.Idle }

    fun refresh() { repo.refreshAll(); ra.sync(library.value.all) }

    fun updateSettings(block: (SettingsState) -> SettingsState) {
        val before = settings.value
        settings.update(block)
        val after = settings.value
        if (before.romFolders != after.romFolders) viewModelScope.launch { repo.scanLocal() }
        else if (before.rommMetadata != after.rommMetadata || before.matchLocal != after.matchLocal ||
            (before.wifiOnlyDownloads && !after.wifiOnlyDownloads)) repo.refreshMetadata()
        if (before.rommUrl != after.rommUrl || before.rommUser != after.rommUser || before.rommPassword != after.rommPassword) {
            viewModelScope.launch { repo.syncRomm() }
        }
    }

    val retroArch = com.rommdroid.game.RetroArchLauncher(app, repo.files)
    /** Set when a game was handed to RetroArch, so achievements refresh when the player comes back. */
    var returnedFromRetroArch = false

    /** Opens games on the second screen when the user chose that and one is connected. */
    private fun gameScreenOptions() = com.rommdroid.game.Displays.launchOptions(
        com.rommdroid.game.Displays.gameDisplayId(app, settings.value.playOnSecondScreen),
    )

    private val raPrefs = app.getSharedPreferences("retroarch", android.content.Context.MODE_PRIVATE)

    fun play(activity: Activity, game: Game, forceExternal: Boolean = false, forceRetroArch: Boolean = false, checked: Boolean = false) {
        if (_launch.value is LaunchState.Working) return
        val platform = game.platform
        val core = platform?.core
        val viaRetroArch = !forceExternal && core != null && (forceRetroArch || (settings.value.useRetroArch && retroArch.isInstalled()))
        if (viaRetroArch && !checked) {
            val coreName = retroArch.coreDisplayName(core!!)
            val playStore = retroArch.isPlayStoreBuild()
            if (playStore || !raPrefs.getBoolean("core_ok_$core", false)) {
                val coreStep = "RetroArch needs the $coreName core for ${platform.name}: in RetroArch open Main Menu → Load Core → Download a Core → $coreName. " +
                    "Without it RetroArch just shows a black screen."
                _launch.value = LaunchState.Confirm(
                    game,
                    title = if (playStore) "Google Play RetroArch" else "Before you play",
                    message = if (playStore) "You have the Google Play version of RetroArch, which often can't start games from other apps (black screen). " +
                        "RetroArch from retroarch.com, F-Droid or the Galaxy Store works.\n\n$coreStep" else coreStep,
                    confirmLabel = if (playStore) "Play anyway" else "Play",
                ) {
                    raPrefs.edit().putBoolean("core_ok_$core", true).apply()
                    _launch.value = LaunchState.Idle
                    play(activity, game, forceExternal, forceRetroArch, checked = true)
                }
                return
            }
        }
        viewModelScope.launch {
            try {
                val platform = game.platform ?: error("Unknown platform")
                // 1. Fetch from RomM if needed (again, if an earlier copy was unpacked wrongly)
                if (repo.files.looksDamaged(game)) repo.deleteDownload(game)
                if (game.source == GameSource.ROMM && !repo.files.isDownloaded(game)) {
                    _launch.value = LaunchState.Working(game, "Downloading from RomM", 0f)
                    val job = launch {
                        repo.state.collect { s -> s.downloads[game.key]?.let { p -> _launch.value = LaunchState.Working(game, "Downloading from RomM", p.takeIf { it >= 0 }) } }
                    }
                    val result = suspendCancellableCoroutine { cont -> repo.download(game) { cont.resume(it) } }
                    job.cancel()
                    result.getOrThrow()
                }
                val useBuiltIn = !forceExternal && !viaRetroArch && settings.value.useBuiltIn(platform)
                if (viaRetroArch) {
                    _launch.value = LaunchState.Working(game, "Starting RetroArch", null)
                    retroArch.launch(game, gameScreenOptions())
                    repo.markPlayed(game)
                    returnedFromRetroArch = true
                    _launch.value = LaunchState.Idle
                } else if (useBuiltIn) {
                    val core = platform.core!!
                    if (!cores.isReady(core)) {
                        _launch.value = LaunchState.Working(game, "Fetching ${platform.shortName} emulator core", 0f)
                        val job = launch {
                            cores.states.collect { m -> (m[core] as? CoreManager.CoreState.Downloading)?.let { _launch.value = LaunchState.Working(game, "Fetching ${platform.shortName} emulator core", it.progress) } }
                        }
                        try { cores.ensure(core) } finally { job.cancel() }
                    }
                    // BIOS files this system needs, straight from the RomM server.
                    if (repo.firmwareFor(platform).any { !repo.isInstalled(it) }) {
                        _launch.value = LaunchState.Working(game, "Fetching ${platform.shortName} BIOS from RomM", null)
                        repo.ensureFirmware(platform)
                    }
                    // The BIOS picked on the game or system page, if any.
                    BiosChoice.effective(settings.value, game)?.let { _launch.value = LaunchState.Working(game, "Setting up BIOS $it", null) }
                    val system = repo.prepareBios(game, settings.value)
                    _launch.value = LaunchState.Working(game, "Preparing game", null)
                    val file = repo.files.playableFile(game)
                    repo.markPlayed(game)
                    _launch.value = LaunchState.Idle
                    activity.startActivity(GameActivity.intent(activity, game, file.absolutePath, cores.file(core).absolutePath, system?.absolutePath), gameScreenOptions())
                } else {
                    _launch.value = LaunchState.Working(game, "Opening external emulator", null)
                    val uri: Uri = if (game.source == GameSource.LOCAL) {
                        Uri.parse(game.localUri)
                    } else {
                        val f = repo.files.playableFile(game)
                        FileProvider.getUriForFile(activity, activity.packageName + ".files", f)
                    }
                    // The system's own emulator app (Dolphin, NetherSX2, aPS3e…), else Android's "Open with".
                    try {
                        com.rommdroid.game.ExternalEmulators.launch(activity, platform, uri, gameScreenOptions())
                    } catch (e: ActivityNotFoundException) {
                        error("No emulator app is installed that can open this file.")
                    }
                    repo.markPlayed(game)
                    _launch.value = LaunchState.Idle
                }
            } catch (e: Exception) {
                _launch.value = LaunchState.Failed(game, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun downloadCore(core: String) = viewModelScope.launch { runCatching { cores.ensure(core) } }
    fun deleteCore(core: String) = cores.delete(core)

    suspend fun testRomm(url: String, user: String, pass: String) = repo.testRomm(url, user, pass)

    suspend fun awaitLibrary() = library.first()
}
