package com.rommdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.Game
import com.rommdroid.data.GameList
import com.rommdroid.data.LibraryState
import com.rommdroid.data.ListsState
import com.rommdroid.data.Platforms
import com.rommdroid.ui.components.EmptyState
import com.rommdroid.ui.components.GameCard
import com.rommdroid.ui.components.GameCover
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.screens.SearchToggle
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

/** The player's lists, for badges deep in the tree. */
val LocalLists = staticCompositionLocalOf { ListsState() }

val FavRed = Color(0xFFFF5C8A)
val ToPlayBlue = Color(0xFF6FC3FF)

fun GameList.icon(on: Boolean): ImageVector = when (this) {
    GameList.FAVOURITES -> if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
    GameList.TO_PLAY -> if (on) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder
}
fun GameList.color(): Color = if (this == GameList.FAVOURITES) FavRed else ToPlayBlue
fun GameList.route() = if (this == GameList.FAVOURITES) "favourites" else "toplay"

/** Small heart / bookmark badges on a game cover. */
@Composable
fun ListBadges(game: Game, modifier: Modifier = Modifier) {
    val lists = LocalLists.current
    val marks = GameList.entries.filter { lists.contains(it, game.key) }
    if (marks.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        marks.forEach { l ->
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(Retro.Night.copy(alpha = 0.8f)), contentAlignment = Alignment.Center) {
                Icon(l.icon(true), l.title, tint = l.color(), modifier = Modifier.size(15.dp))
            }
        }
    }
}

/** "Favourite" and "To Play" buttons on a game's page. */
@Composable
fun ListButtons(game: Game, lists: ListsState, onToggle: (GameList) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GameList.entries.forEach { l ->
            val on = lists.contains(l, game.key)
            val shape = RoundedCornerShape(10.dp)
            Row(
                Modifier.weight(1f).height(46.dp).retroClickable(shape, l.color()) { onToggle(l) }
                    .background(if (on) l.color().copy(alpha = 0.18f) else Retro.PanelHi)
                    .border(2.dp, if (on) l.color() else Color.White.copy(alpha = 0.18f), shape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Icon(l.icon(on), null, tint = if (on) l.color() else Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    (if (on) (if (l == GameList.FAVOURITES) "Favourite" else "On To Play") else (if (l == GameList.FAVOURITES) "Favourite" else "To Play")).uppercase(),
                    fontFamily = PixelFont, fontSize = 10.sp, color = if (on) l.color() else Color.White, maxLines = 1,
                )
            }
        }
    }
}

/** Two big tiles on Home that open the lists. */
@Composable
fun ListShortcuts(lists: ListsState, onOpen: (GameList) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GameList.entries.forEach { l ->
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.weight(1f).retroClickable(shape, l.color()) { onOpen(l) }.background(Retro.Panel)
                    .border(1.dp, l.color().copy(alpha = 0.6f), shape).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(l.icon(true), null, tint = l.color(), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.title.uppercase(), fontFamily = PixelFont, fontSize = 10.sp, color = Color.White, maxLines = 1)
                    Text("${lists.entries(l).size} games", fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim)
                }
            }
        }
    }
}

/** A list's own screen: its games, with an "Add games" button and an edit mode for removing. */
@Composable
fun ListScreen(
    list: GameList, lists: ListsState, lib: LibraryState,
    onBack: () -> Unit, onGame: (Game) -> Unit, onAdd: () -> Unit, onRemove: (String) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val games = lists.games(list, lib)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(118.dp), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Retro.Panel)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Retro.Ink)
                    }
                    Spacer(Modifier.width(12.dp))
                    Icon(list.icon(true), null, tint = list.color(), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(list.title.uppercase(), fontFamily = PixelFont, fontSize = 16.sp, color = Retro.Ink, modifier = Modifier.weight(1f))
                    if (games.isNotEmpty()) {
                        IconButton(onClick = { editing = !editing }) {
                            Icon(if (editing) Icons.Filled.Close else Icons.Filled.Edit, if (editing) "Done removing" else "Remove games", tint = Retro.InkDim)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                PixelButton(if (editing) "Done" else "Add games", { if (editing) editing = false else onAdd() },
                    color = if (editing) Retro.PanelHi else list.color().copy(red = list.color().red * 0.55f, green = list.color().green * 0.55f, blue = list.color().blue * 0.55f),
                    icon = if (editing) null else Icons.Filled.Add, height = 44.dp)
                if (editing) Text("Tap a game to remove it from ${list.title}.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, modifier = Modifier.padding(top = 8.dp))
            }
        }
        if (games.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyState("${list.title} is empty", list.empty) }
        items(games, key = { it.key }) { g ->
            Box {
                GameCard(g, g.key in lib.downloaded, lib.downloads[g.key]) { if (editing) onRemove(g.key) else onGame(g) }
                if (editing) Box(
                    Modifier.align(Alignment.TopStart).padding(6.dp).size(28.dp).clip(RoundedCornerShape(14.dp)).background(Retro.Pink),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, "Remove ${g.title}", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

/** Pick games from the whole library to add to a list (tick as many as you like). */
@Composable
fun AddGamesScreen(list: GameList, lists: ListsState, lib: LibraryState, onBack: () -> Unit, onAdd: (List<Game>) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var platform by rememberSaveable { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val candidates = remember(lib.local.size, lib.romm.size, query, platform) {
        lib.all.asSequence()
            .filter { platform == null || it.platformId == platform }
            .filter { query.isBlank() || it.title.contains(query, true) }
            .sortedBy { it.title.lowercase() }.take(500).toList()
    }
    val platforms = Platforms.all.filter { p -> lib.countFor(p.id) > 0 }.sortedBy { it.name.lowercase() }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Retro.Panel)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Retro.Ink)
                }
                Spacer(Modifier.width(12.dp))
                Text("ADD TO ${list.title.uppercase()}", fontFamily = PixelFont, fontSize = 13.sp, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(10.dp))
            SearchToggle(query, { query = it }, "Search ${lib.all.size} games")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(platforms, key = { it.id }) { p ->
                    FilterChip(
                        selected = platform == p.id, onClick = { platform = if (platform == p.id) null else p.id },
                        label = { Text(p.shortName, fontFamily = LabelFont) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(p.accent).copy(alpha = 0.35f)),
                    )
                }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (candidates.isEmpty()) item { EmptyState("No games", "Nothing matches that search.") }
            items(candidates, key = { it.key }) { g ->
                val already = lists.contains(list, g.key)
                val on = already || g.key in picked
                val shape = RoundedCornerShape(10.dp)
                Row(
                    Modifier.fillMaxWidth().retroClickable(shape, list.color()) { if (!already) picked = if (g.key in picked) picked - g.key else picked + g.key }
                        .background(if (on) list.color().copy(alpha = 0.12f) else Retro.Panel).border(1.dp, if (on) list.color().copy(alpha = 0.6f) else Retro.Line, shape)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GameCover(g, Modifier.width(44.dp).aspectRatio(0.78f).clip(RoundedCornerShape(6.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.title, style = MaterialTheme.typography.bodyMedium, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text((g.platform?.name ?: "") + if (already) " · already added" else "", fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim, maxLines = 1)
                    }
                    Icon(if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, if (on) "Selected" else "Not selected",
                        tint = if (on) list.color() else Retro.InkDim)
                }
            }
        }
        Box(Modifier.fillMaxWidth().background(Retro.Night).padding(16.dp)) {
            PixelButton(
                if (picked.isEmpty()) "Pick games to add" else "Add ${picked.size} game${if (picked.size == 1) "" else "s"}",
                { onAdd(lib.all.filter { it.key in picked }) }, Modifier.fillMaxWidth(), color = Retro.Violet, enabled = picked.isNotEmpty(),
            )
        }
    }
}

/** Just the games of a list, as a sideways row (Home draws the title bar). */
@Composable
fun ListGamesRow(list: GameList, lists: ListsState, lib: LibraryState, onGame: (Game) -> Unit) {
    val games = lists.games(list, lib).take(20)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(games, key = { list.name + it.key }) { g ->
            GameCard(g, g.key in lib.downloaded, lib.downloads[g.key], Modifier.width(128.dp), showPlatform = true) { onGame(g) }
        }
    }
}

/** A Home row for one list (only when it has games). */
@Composable
fun ListRow(list: GameList, lists: ListsState, lib: LibraryState, onAll: () -> Unit, onGame: (Game) -> Unit) {
    val games = lists.games(list, lib).take(20)
    if (games.isEmpty()) return
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(list.icon(true), null, tint = list.color(), modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(10.dp))
            Text(list.title.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 12.sp), color = Retro.Ink, modifier = Modifier.weight(1f))
            Text("ALL ${lists.entries(list).size} ›", fontFamily = LabelFont, color = Retro.Mint, modifier = Modifier.retroClickable { onAll() }.padding(6.dp))
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(games, key = { list.name + it.key }) { g ->
                GameCard(g, g.key in lib.downloaded, lib.downloads[g.key], Modifier.width(128.dp), showPlatform = true) { onGame(g) }
            }
        }
    }
}
