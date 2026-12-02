package com.rommdroid.ra

import android.content.Context
import android.net.Uri
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

data class RaState(
    val user: String = "",
    val signedIn: Boolean = false,
    val profile: RaProfile? = null,
    /** RetroAchievements game id -> the user's progress. */
    val progress: Map<Int, RaProgress> = emptyMap(),
    /** Local game key -> RetroAchievements game id found by hashing the file. */
    val hashedIds: Map<String, Int> = emptyMap(),
    val syncing: Boolean = false,
    val error: String? = null,
    val lastSync: Long = 0,
) {
    fun gameId(g: Game): Int? = g.raId ?: hashedIds[g.key]
    fun progressFor(g: Game): RaProgress? = gameId(g)?.let { progress[it] }
    val mastered: Int get() = progress.values.count { it.isMastered && it.total > 0 }
    val started: Int get() = progress.values.count { it.best > 0 }
}

/** Per-game detail screen state. */
sealed interface RaGameState {
    data object NotSignedIn : RaGameState
    data object Unsupported : RaGameState
    data object NotFound : RaGameState
    data object Loading : RaGameState
    data class Loaded(val game: RaGame, val refreshing: Boolean = false) : RaGameState
    data class Failed(val message: String) : RaGameState
}

class RetroAchievements(private val context: Context, private val client: RaClient) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = context.getSharedPreferences("retroachievements", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "retroachievements").apply { mkdirs() }
    private val syncLock = Mutex()

    private val _state = MutableStateFlow(RaState())
    val state: StateFlow<RaState> = _state.asStateFlow()

    private val games = MutableStateFlow<Map<Int, RaGame>>(emptyMap())

    /** Hash cache: "uri|size" -> RA hash ("" when the file could not be hashed). */
    private val hashCache: MutableMap<String, String> = readMap("hashes.json").toMutableMap()

    init {
        val user = prefs.getString("user", "").orEmpty()
        val key = prefs.getString("key", "").orEmpty()
        val cachedProfile = runCatching { json.decodeFromString(RaProfile.serializer(), File(dir, "profile.json").readText()) }.getOrNull()
        val cachedProgress = runCatching {
            json.decodeFromString(ListSerializer(RaProgress.serializer()), File(dir, "progress.json").readText())
        }.getOrDefault(emptyList())
        val cachedIds = runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), Int.serializer()), File(dir, "ids.json").readText())
        }.getOrDefault(emptyMap())
        _state.value = RaState(
            user = user, signedIn = user.isNotBlank() && key.isNotBlank(),
            profile = cachedProfile?.takeIf { it.user.equals(user, true) },
            progress = cachedProgress.associateBy { it.gameId }, hashedIds = cachedIds,
        )
    }

    private fun login(): RaClient.Login? {
        val user = prefs.getString("user", "").orEmpty()
        val key = prefs.getString("key", "").orEmpty()
        return if (user.isBlank() || key.isBlank()) null else RaClient.Login(user, key)
    }

    /** Checks the login against RetroAchievements and saves it only when it works. */
    suspend fun signIn(user: String, key: String): Result<RaProfile> = runCatching {
        val login = RaClient.Login(user.trim(), key.trim())
        val profile = client.profile(login)
        prefs.edit().putString("user", login.user).putString("key", login.key).apply()
        writeText("profile.json", json.encodeToString(RaProfile.serializer(), profile))
        _state.update { RaState(user = login.user, signedIn = true, profile = profile, hashedIds = it.hashedIds) }
        games.value = emptyMap()
        profile
    }

    fun signOut() {
        prefs.edit().clear().apply()
        File(dir, "profile.json").delete(); File(dir, "progress.json").delete()
        games.value = emptyMap()
        _state.update { RaState(hashedIds = it.hashedIds) }
    }

    /** Profile, progress for every game, and IDs for local games. Safe to call often. */
    fun sync(library: List<Game>) { scope.launch { syncNow(library) } }

    suspend fun syncNow(library: List<Game>) = syncLock.withLock {
        val login = login() ?: return@withLock
        _state.update { it.copy(syncing = true, error = null) }
        try {
            val profile = client.profile(login)
            val progress = client.completion(login)
            writeText("profile.json", json.encodeToString(RaProfile.serializer(), profile))
            writeText("progress.json", json.encodeToString(ListSerializer(RaProgress.serializer()), progress))
            _state.update { it.copy(profile = profile, progress = progress.associateBy { p -> p.gameId }, lastSync = System.currentTimeMillis()) }
            resolveLocalIds(login, library)
            _state.update { it.copy(syncing = false) }
        } catch (e: Exception) {
            _state.update { it.copy(syncing = false, error = e.message ?: "Could not reach RetroAchievements") }
        }
    }

    /** Finds RetroAchievements IDs for folder games RomM didn't give one, by hashing the files. */
    private suspend fun resolveLocalIds(login: RaClient.Login, library: List<Game>) = withContext(Dispatchers.IO) {
        val candidates = library.filter { it.source == GameSource.LOCAL && it.raId == null && it.localUri != null && RaHasher.supports(it.platformId) }
        if (candidates.isEmpty()) return@withContext
        val hashes = HashMap<String, String>() // game key -> hash
        var cacheChanged = false
        candidates.forEach { g ->
            val cacheKey = "${g.localUri}|${g.sizeBytes}"
            val h = hashCache[cacheKey] ?: (runCatching { RaHasher.hash(context, Uri.parse(g.localUri), g.fileName, g.platformId, g.sizeBytes) }.getOrNull() ?: "")
                .also { hashCache[cacheKey] = it; cacheChanged = true }
            if (h.isNotEmpty()) hashes[g.key] = h
        }
        if (cacheChanged) writeText("hashes.json", json.encodeToString(MapSerializer(String.serializer(), String.serializer()), hashCache))
        val consoles = candidates.filter { it.key in hashes }.mapNotNull { RaHasher.consoles[it.platformId] }.toSet()
        val known = HashMap<String, Int>()
        consoles.forEach { c -> known.putAll(hashList(login, c)) }
        val ids = HashMap(_state.value.hashedIds)
        candidates.forEach { g -> hashes[g.key]?.let { h -> known[h]?.let { ids[g.key] = it } ?: ids.remove(g.key) } }
        writeText("ids.json", json.encodeToString(MapSerializer(String.serializer(), Int.serializer()), ids))
        _state.update { it.copy(hashedIds = ids) }
    }

    /** RetroAchievements' list of known hashes for a console, cached for a week. */
    private suspend fun hashList(login: RaClient.Login, consoleId: Int): Map<String, Int> {
        val f = File(dir, "hashlist-$consoleId.json")
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 7L * 24 * 3600_000) {
            readMap(f.name, Int.serializer()).takeIf { it.isNotEmpty() }?.let { return it }
        }
        val map = runCatching { client.hashes(login, consoleId) }.getOrElse { return readMap(f.name, Int.serializer()) }
        writeText(f.name, json.encodeToString(MapSerializer(String.serializer(), Int.serializer()), map))
        return map
    }

    /** Achievements for one game, cached for a few minutes. */
    fun gameState(game: Game): StateFlow<RaGameState> {
        val out = MutableStateFlow<RaGameState>(RaGameState.Loading)
        scope.launch {
            val st = _state.value
            val id = st.gameId(game)
            when {
                !st.signedIn -> { out.value = RaGameState.NotSignedIn; return@launch }
                id == null && !RaHasher.supports(game.platformId) && game.source == GameSource.LOCAL -> { out.value = RaGameState.Unsupported; return@launch }
                id == null -> { out.value = RaGameState.NotFound; return@launch }
            }
            val cached = games.value[id!!] ?: readGame(id)
            if (cached != null) out.value = RaGameState.Loaded(cached, refreshing = true)
            if (cached != null && System.currentTimeMillis() - cached.fetchedAt < 3 * 60_000) { out.value = RaGameState.Loaded(cached); return@launch }
            val login = login() ?: run { out.value = RaGameState.NotSignedIn; return@launch }
            runCatching { client.game(login, id) }
                .onSuccess { g ->
                    games.update { it + (id to g) }
                    writeText("game-$id.json", json.encodeToString(RaGame.serializer(), g))
                    out.value = RaGameState.Loaded(g)
                    _state.update { s -> s.copy(progress = s.progress + (id to RaProgress(id, g.title, g.total, g.earned, g.earnedHardcore, g.award))) }
                }
                .onFailure { e -> out.value = if (cached != null) RaGameState.Loaded(cached) else RaGameState.Failed(e.message ?: "Could not load achievements") }
        }
        return out
    }

    private fun readGame(id: Int): RaGame? = runCatching { json.decodeFromString(RaGame.serializer(), File(dir, "game-$id.json").readText()) }.getOrNull()

    private fun readMap(name: String): Map<String, String> =
        runCatching { json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), File(dir, name).readText()) }.getOrDefault(emptyMap())

    private fun <V> readMap(name: String, v: kotlinx.serialization.KSerializer<V>): Map<String, V> =
        runCatching { json.decodeFromString(MapSerializer(String.serializer(), v), File(dir, name).readText()) }.getOrDefault(emptyMap())

    private fun writeText(name: String, text: String) = runCatching { File(dir, name).writeText(text) }
}
