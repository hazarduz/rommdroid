package com.rommdroid.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

data class LibraryState(
    val local: List<Game> = emptyList(),
    val romm: List<Game> = emptyList(),
    val rommPlatforms: List<RommPlatform> = emptyList(),
    val rommRecent: List<Game> = emptyList(),
    val recents: List<RecentEntry> = emptyList(),
    val scanning: Boolean = false,
    val syncing: Boolean = false,
    val connection: ConnectionState = ConnectionState.NotConfigured,
    val downloads: Map<String, Float> = emptyMap(),
    val downloaded: Set<String> = emptySet(),
    /** RomM games saved on this device, most recently downloaded first. */
    val downloadedGames: List<Game> = emptyList(),
    val downloadedBytes: Long = 0,
    /** Why the last download of a game stopped (shown on its page with a Resume button). */
    val downloadErrors: Map<String, String> = emptyMap(),
    /** How far a stopped download got (0..1), for "Resume download (45%)". */
    val partial: Map<String, Float> = emptyMap(),
    /** BIOS / firmware files on the RomM server. */
    val firmware: List<RommFirmware> = emptyList(),
    /** Firmware ids being downloaded right now. */
    val biosBusy: Set<Int> = emptySet(),
    /** Bumped when BIOS files change on the device, so screens recheck what's installed. */
    val biosVersion: Int = 0,
    val biosMessage: String? = null,
    val lastError: String? = null,
    /** Cover art being saved for offline use: done / total (total 0 = nothing to do). */
    val artworkDone: Int = 0,
    val artworkTotal: Int = 0,
    val artworkSaved: Int = 0,
) {
    val matchedLocal: Int get() = local.count { it.matchedRommId != null }
    /** Everything playable without a connection: RomM downloads (newest first), then folder games. */
    val onDevice: List<Game> get() = downloadedGames + local
    val onDeviceCount: Int get() = downloadedGames.size + local.size
    fun isOnDevice(g: Game) = g.source == GameSource.LOCAL || g.key in downloaded
    val all: List<Game> get() = local + romm
    fun gamesFor(platformId: String) = all.filter { it.platformId == platformId }
    fun countFor(platformId: String) = all.count { it.platformId == platformId }
    fun find(key: String) = all.firstOrNull { it.key == key } ?: recents.firstOrNull { it.game.key == key }?.game
        ?: rommRecent.firstOrNull { it.key == key }
}

class LibraryRepository(
    private val context: Context,
    val settings: Settings,
    private val romm: RommClient,
    private val localLib: LocalLibrary,
    val files: GameFiles,
    val artwork: ArtworkCache,
    private val matcher: MetadataMatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val cacheDir = File(context.filesDir, "library").apply { mkdirs() }
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()
    private val syncLock = Mutex()
    private val metaLock = Mutex()
    /** What the folder scan found, before RomM info is added. */
    @Volatile private var scanned: List<Game> = emptyList()

    init {
        scope.launch {
            // Systems that only RomM knows about, so cached games for them still show offline.
            runCatching {
                Platforms.register(json.decodeFromString(ListSerializer(Platform.serializer()), File(cacheDir, "platforms.json").readText()))
            }
            runCatching {
                val fw = json.decodeFromString(ListSerializer(RommFirmware.serializer()), File(cacheDir, "firmware.json").readText())
                _state.update { it.copy(firmware = fw) }
            }
            val local = readList("local.json")
            val rommGames = readList("romm.json")
            val recents = runCatching {
                json.decodeFromString(ListSerializer(RecentEntry.serializer()), File(cacheDir, "recents.json").readText())
            }.getOrDefault(emptyList())
            scanned = local.map { it.stripRommInfo() }
            _state.update { it.copy(local = local, romm = rommGames, recents = recents, artworkSaved = artwork.count()) }
            refreshDownloaded()
            refreshAll()
        }
    }

    fun rommConfig(): RommClient.Config? = settings.value.takeIf { it.rommConfigured }?.let {
        RommClient.Config(it.rommUrl, it.rommUser, it.rommPassword)
    }

    fun refreshAll() {
        scope.launch { scanLocal() }
        scope.launch { syncRomm() }
    }

    suspend fun scanLocal() {
        _state.update { it.copy(scanning = true) }
        val games = runCatching { localLib.scan(settings.value.romFolders) }.getOrDefault(scanned)
        scanned = games
        _state.update { it.copy(scanning = false) }
        applyMetadata()
    }

    /**
     * Copies RomM artwork and info onto matching local games, then saves cover art
     * to the device. Runs after every folder scan and RomM sync, and when the settings change.
     */
    suspend fun applyMetadata(syncedFresh: Boolean = false): Unit = metaLock.withLock {
        val s = settings.value
        val useRomm = s.rommMetadata && s.rommConfigured
        val local = if (useRomm && s.matchLocal) matcher.enrich(scanned, _state.value.romm, useHashes = true)
            else scanned.map { it.stripRommInfo() }
        writeList("local.json", local)
        _state.update { it.copy(local = local) }
        if (!useRomm) return@withLock
        val st = _state.value
        val covers = (st.romm + st.local + st.rommRecent + st.recents.map { it.game }).mapNotNull { it.coverUrl }.toSet()
        if (syncedFresh) artwork.prune(covers)
        if (s.wifiOnlyDownloads && isMetered()) {
            _state.update { it.copy(artworkSaved = artwork.count()) }
            return@withLock
        }
        artwork.prefetch(covers, headers = { url -> if (rommConfig()?.let { url.startsWith(it.baseUrl) } == true) coverHeaders() else emptyMap() }) { done, total ->
            _state.update { it.copy(artworkDone = done, artworkTotal = total) }
        }
        _state.update { it.copy(artworkDone = 0, artworkTotal = 0, artworkSaved = artwork.count()) }
    }

    fun refreshMetadata() { scope.launch { applyMetadata() } }

    fun clearArtwork() {
        artwork.clear()
        _state.update { it.copy(artworkSaved = 0) }
        refreshMetadata()
    }

    private fun isMetered(): Boolean = runCatching {
        (context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).isActiveNetworkMetered
    }.getOrDefault(false)

    suspend fun syncRomm(): Unit = syncLock.withLock {
        val cfg = rommConfig()
        if (cfg == null) {
            _state.update { it.copy(connection = ConnectionState.NotConfigured, romm = emptyList(), rommPlatforms = emptyList(), rommRecent = emptyList()) }
            return
        }
        _state.update { it.copy(syncing = true, connection = ConnectionState.Checking) }
        try {
            val version = romm.check(cfg)
            val platforms = romm.platforms(cfg)
            val added = platforms.mapNotNull { it.platform?.takeIf { p -> p.fromRomm } }
            Platforms.register(added)
            runCatching { File(cacheDir, "platforms.json").writeText(json.encodeToString(ListSerializer(Platform.serializer()), added)) }
            _state.update { it.copy(connection = ConnectionState.Connected(version, cfg.user), rommPlatforms = platforms) }
            runCatching { romm.firmware(cfg) }.onSuccess { fw ->
                _state.update { it.copy(firmware = fw) }
                runCatching { File(cacheDir, "firmware.json").writeText(json.encodeToString(ListSerializer(RommFirmware.serializer()), fw)) }
            }
            val games = withContext(Dispatchers.IO) {
                // Every system RomM has, four at a time to go easy on the server.
                val gate = kotlinx.coroutines.sync.Semaphore(4)
                platforms.filter { it.platform != null }.map { p ->
                    async { gate.withPermit { runCatching { romm.roms(cfg, p) }.getOrDefault(emptyList()) } }
                }.awaitAll().flatten()
            }
            val recent = runCatching { romm.recent(cfg, 20, platforms) }.getOrDefault(emptyList())
            writeList("romm.json", games)
            _state.update { it.copy(romm = games, rommRecent = recent, syncing = false, lastError = null) }
            refreshDownloaded()
            scope.launch { applyMetadata(syncedFresh = true) }
        } catch (e: Exception) {
            _state.update { it.copy(syncing = false, connection = ConnectionState.Failed(e.message ?: e.javaClass.simpleName)) }
        }
    }

    /** Test a RomM login without saving it. */
    suspend fun testRomm(url: String, user: String, password: String): Result<String?> = runCatching {
        romm.check(RommClient.Config(url.trim().trimEnd('/'), user.trim(), password))
    }

    fun coverHeaders(): Map<String, String> = rommConfig()?.let { romm.coverRequestHeaders(it) } ?: emptyMap()

    fun download(game: Game, onDone: (Result<Unit>) -> Unit = {}) {
        val cfg = rommConfig() ?: return onDone(Result.failure(RommException("RomM is not set up")))
        if (_state.value.downloads.containsKey(game.key)) {
            // Already downloading: report back when that download finishes.
            scope.launch {
                _state.first { !it.downloads.containsKey(game.key) }
                val ok = files.isDownloaded(game)
                withContext(Dispatchers.Main) { onDone(if (ok) Result.success(Unit) else Result.failure(RommException(_state.value.lastError ?: "Download failed"))) }
            }
            return
        }
        _state.update { it.copy(downloads = it.downloads + (game.key to (it.partial[game.key] ?: 0f)), downloadErrors = it.downloadErrors - game.key) }
        // Keeps the app running (with a notification) while downloads are in progress.
        runCatching { DownloadService.start(context) }
        val job = scope.launch {
            val r: Result<Unit> = try {
                romm.download(cfg, game, files.rommDir(game)) { p ->
                    _state.update { it.copy(downloads = it.downloads + (game.key to p)) }
                }
                Result.success(Unit)
            } catch (e: kotlinx.coroutines.CancellationException) {
                files.deleteDownload(game)
                Result.failure(RommException("Download cancelled"))
            } catch (e: Exception) {
                // Keep the partial file: Resume carries on from there.
                Result.failure(e)
            }
            jobs.remove(game.key)
            val err = r.exceptionOrNull()?.takeIf { it.message != "Download cancelled" }?.let { it.message ?: it.javaClass.simpleName }
            _state.update {
                it.copy(
                    downloads = it.downloads - game.key, lastError = err,
                    downloadErrors = if (err != null) it.downloadErrors + (game.key to err) else it.downloadErrors - game.key,
                )
            }
            refreshDownloaded()
            withContext(Dispatchers.Main) { onDone(r) }
        }
        jobs[game.key] = job
    }

    private val jobs = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Job>()

    /** Stops a download and throws away what it had. */
    fun cancelDownload(game: Game) {
        jobs.remove(game.key)?.cancel()
        scope.launch {
            kotlinx.coroutines.delay(300)
            if (!_state.value.downloads.containsKey(game.key)) files.deleteDownload(game)
            _state.update { it.copy(downloadErrors = it.downloadErrors - game.key) }
            refreshDownloaded()
        }
    }

    // ---------- BIOS / firmware from RomM ----------

    /** The RomMDroid system a firmware file belongs to. */
    fun platformOf(fw: RommFirmware): Platform? = _state.value.rommPlatforms.firstOrNull { it.id == fw.rommPlatformId }?.platform

    fun firmwareFor(platform: Platform): List<RommFirmware> = _state.value.firmware.filter { platformOf(it)?.id == platform.id }

    fun isInstalled(fw: RommFirmware) = files.isBiosInstalled(platformOf(fw), fw)

    /** BIOS files that can be picked for [platform] (see [BiosChoice]). */
    fun biosOptions(platform: Platform): List<BiosChoice.Option> =
        BiosChoice.options(platform, files.systemDir, _state.value.firmware, { platformOf(it)?.id }, ::isInstalled)

    /**
     * Gets the BIOS picked for [game] ready: downloads it from RomM if needed and returns the
     * system folder to start the game with, or null to use the normal one.
     */
    suspend fun prepareBios(game: Game, settings: SettingsState): File? = withContext(Dispatchers.IO) {
        val platform = game.platform ?: return@withContext null
        BiosChoice.restore(files.runSystemDir, files.systemDir)
        val name = BiosChoice.effective(settings, game) ?: return@withContext null
        if (!BiosChoice.supports(platform)) return@withContext null
        val options = biosOptions(platform)
        val pick = options.firstOrNull { it.fileName == name }
            ?: throw IllegalStateException("The BIOS picked for ${platform.shortName} ($name) isn't on this device or your RomM server any more. Pick another one on the game or system page.")
        if (!pick.installed && pick.firmware != null) {
            if (downloadFirmware(listOf(pick.firmware)) > 0) throw IllegalStateException("Couldn't download $name from RomM.")
        }
        val file = pick.firmware?.let { files.biosTarget(platform, it.fileName) } ?: File(files.systemDir, name)
        BiosChoice.stage(files.systemDir, files.runSystemDir, platform.id, file, options.map { it.fileName })
    }

    /** Downloads firmware files one by one; returns how many failed. */
    suspend fun downloadFirmware(list: List<RommFirmware>): Int {
        val cfg = rommConfig() ?: return list.size
        var failed = 0
        for (fw in list) {
            _state.update { it.copy(biosBusy = it.biosBusy + fw.id) }
            val r = runCatching { romm.downloadFirmware(cfg, fw, files.biosTarget(platformOf(fw), fw.fileName)) }
            if (r.isFailure) failed++
            _state.update {
                it.copy(biosBusy = it.biosBusy - fw.id, biosVersion = it.biosVersion + 1,
                    biosMessage = r.exceptionOrNull()?.let { e -> "${fw.fileName}: ${e.message}" } ?: it.biosMessage)
            }
        }
        return failed
    }

    fun downloadFirmwareInBackground(list: List<RommFirmware>) { scope.launch { _state.update { it.copy(biosMessage = null) }; downloadFirmware(list) } }

    /** Before playing: fetch any of this system's BIOS files that RomM has and the device doesn't. */
    suspend fun ensureFirmware(platform: Platform): Int {
        if (!settings.value.autoBios || rommConfig() == null) return 0
        val missing = firmwareFor(platform).filter { !isInstalled(it) }
        if (missing.isEmpty()) return 0
        downloadFirmware(missing)
        return missing.size
    }

    /**
     * Copies the BIOS files on this device to Download/RomMDroid/BIOS/<system>/ so other emulator
     * apps (RetroArch, NetherSX2…) can be pointed at them. Returns how many were copied.
     */
    suspend fun exportFirmware(): Int = withContext(Dispatchers.IO) {
        var n = 0
        for (fw in _state.value.firmware) {
            val p = platformOf(fw)
            val f = files.biosTarget(p, fw.fileName).takeIf { it.exists() } ?: continue
            runCatching { SharedDownloads.save(context, f, "BIOS/${p?.shortName ?: "Other"}") }.onSuccess { n++ }
        }
        _state.update { it.copy(biosMessage = "Copied $n file${if (n == 1) "" else "s"} to Download/RomMDroid/BIOS") }
        n
    }

    fun deleteDownload(game: Game) {
        files.deleteDownload(game)
        refreshDownloaded()
    }

    private fun refreshDownloaded() {
        val st = _state.value
        val games = (st.romm + st.recents.map { it.game } + st.rommRecent)
            .filter { it.source == GameSource.ROMM }
            .distinctBy { it.key }
            .filter { files.isDownloaded(it) }
            .sortedByDescending { files.rommDir(it).lastModified() }
        val partial = st.romm.filter { it.key !in st.downloads }.mapNotNull { g -> files.partialFraction(g)?.let { g.key to it } }.toMap()
        _state.update {
            it.copy(
                partial = partial,
                downloaded = games.map { g -> g.key }.toSet(),
                downloadedGames = games,
                downloadedBytes = games.sumOf { g -> files.downloadedSize(g) },
            )
        }
    }

    fun markPlayed(game: Game) {
        val list = (listOf(RecentEntry(game, System.currentTimeMillis())) + _state.value.recents.filter { it.game.key != game.key }).take(30)
        _state.update { it.copy(recents = list) }
        scope.launch(Dispatchers.IO) {
            File(cacheDir, "recents.json").writeText(json.encodeToString(ListSerializer(RecentEntry.serializer()), list))
        }
    }

    fun clearError() = _state.update { it.copy(lastError = null) }

    private fun readList(name: String): List<Game> = runCatching {
        json.decodeFromString(ListSerializer(Game.serializer()), File(cacheDir, name).readText())
    }.getOrDefault(emptyList())

    private fun writeList(name: String, list: List<Game>) = runCatching {
        File(cacheDir, name).writeText(json.encodeToString(ListSerializer(Game.serializer()), list))
    }
}
