package com.rommdroid.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** The player's own lists. */
enum class GameList(val title: String, val empty: String) {
    FAVOURITES("Favourites", "Tap the heart on any game to keep it here."),
    TO_PLAY("To Play", "Add games you want to get round to, then work through the list."),
}

@Serializable
data class ListEntry(val game: Game, val addedAt: Long)

@Serializable
data class ListsState(
    val favourites: List<ListEntry> = emptyList(),
    val toPlay: List<ListEntry> = emptyList(),
) {
    fun entries(list: GameList) = when (list) { GameList.FAVOURITES -> favourites; GameList.TO_PLAY -> toPlay }
    fun contains(list: GameList, key: String) = entries(list).any { it.game.key == key }
    fun isFavourite(key: String) = contains(GameList.FAVOURITES, key)
    fun isToPlay(key: String) = contains(GameList.TO_PLAY, key)

    /** Newest first; games still in the library use their latest details. */
    fun games(list: GameList, lib: LibraryState): List<Game> =
        entries(list).sortedByDescending { it.addedAt }.map { e -> lib.find(e.game.key) ?: e.game }
}

/** Favourites and To Play, stored on the device. */
class GameLists(context: Context) {
    private val file = File(context.filesDir, "library/lists.json")
    private val json = Json { ignoreUnknownKeys = true }
    /** One writer at a time, so saves land in the order they were made. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val _state = MutableStateFlow(
        runCatching { json.decodeFromString(ListsState.serializer(), file.readText()) }.getOrDefault(ListsState()),
    )
    val state: StateFlow<ListsState> = _state.asStateFlow()

    fun toggle(list: GameList, game: Game) =
        if (_state.value.contains(list, game.key)) remove(list, listOf(game.key)) else add(list, listOf(game))

    fun add(list: GameList, games: List<Game>) = change(list) { cur ->
        val now = System.currentTimeMillis()
        val known = cur.map { it.game.key }.toSet()
        cur + games.filter { it.key !in known }.distinctBy { it.key }.mapIndexed { i, g -> ListEntry(g, now + i) }
    }

    fun remove(list: GameList, keys: Collection<String>) = change(list) { cur -> cur.filter { it.game.key !in keys } }

    private fun change(list: GameList, f: (List<ListEntry>) -> List<ListEntry>) {
        _state.update { s ->
            when (list) {
                GameList.FAVOURITES -> s.copy(favourites = f(s.favourites))
                GameList.TO_PLAY -> s.copy(toPlay = f(s.toPlay))
            }
        }
        val snapshot = _state.value
        scope.launch {
            runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(json.encodeToString(ListsState.serializer(), snapshot))
                tmp.renameTo(file)
            }
        }
    }
}
