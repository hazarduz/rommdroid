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
    val lastError: String? = null,
) {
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
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val cacheDir = File(context.filesDir, "library").apply { mkdirs() }
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()
    private val syncLock = Mutex()

    init {
        scope.launch {
            val local = readList("local.json")
            val rommGames = readList("romm.json")
            val recents = runCatching {
                json.decodeFromString(ListSerializer(RecentEntry.serializer()), File(cacheDir, "recents.json").readText())
            }.getOrDefault(emptyList())
            _state.update { it.copy(local = local, romm = rommGames, recents = recents) }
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
        val games = runCatching { localLib.scan(settings.value.romFolders) }.getOrDefault(_state.value.local)
        writeList("local.json", games)
        _state.update { it.copy(local = games, scanning = false) }
    }

    suspend fun syncRomm() = syncLock.withLock {
        val cfg = rommConfig()
        if (cfg == null) {
            _state.update { it.copy(connection = ConnectionState.NotConfigured, romm = emptyList(), rommPlatforms = emptyList(), rommRecent = emptyList()) }
            return
        }
        _state.update { it.copy(syncing = true, connection = ConnectionState.Checking) }
        try {
            val version = romm.check(cfg)
            val platforms = romm.platforms(cfg)
            _state.update { it.copy(connection = ConnectionState.Connected(version, cfg.user), rommPlatforms = platforms) }
            val games = withContext(Dispatchers.IO) {
                platforms.filter { it.platform != null }.map { p -> async { runCatching { romm.roms(cfg, p) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
            }
            val recent = runCatching { romm.recent(cfg, 20, platforms) }.getOrDefault(emptyList())
            writeList("romm.json", games)
            _state.update { it.copy(romm = games, rommRecent = recent, syncing = false, lastError = null) }
            refreshDownloaded()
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
        _state.update { it.copy(downloads = it.downloads + (game.key to 0f)) }
        scope.launch {
            val r = runCatching {
                romm.download(cfg, game, files.rommDir(game)) { p ->
                    _state.update { it.copy(downloads = it.downloads + (game.key to p)) }
                }
            }
            if (r.isFailure) files.deleteDownload(game)
            _state.update { it.copy(downloads = it.downloads - game.key, lastError = r.exceptionOrNull()?.message) }
            refreshDownloaded()
            withContext(Dispatchers.Main) { onDone(r.map { }) }
        }
    }

    fun deleteDownload(game: Game) {
        files.deleteDownload(game)
        refreshDownloaded()
    }

    private fun refreshDownloaded() {
        val keys = _state.value.romm.filter { files.isDownloaded(it) }.map { it.key }.toSet() +
            _state.value.recents.map { it.game }.filter { files.isDownloaded(it) }.map { it.key }
        _state.update { it.copy(downloaded = keys) }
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
