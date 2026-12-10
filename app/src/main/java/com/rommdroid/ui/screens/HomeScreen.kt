package com.rommdroid.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.ConnectionState
import com.rommdroid.data.Game
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Platform
import com.rommdroid.data.HomeSection
import com.rommdroid.ui.color
import com.rommdroid.ui.icon
import com.rommdroid.data.Platforms
import com.rommdroid.ui.components.GameCard
import com.rommdroid.ui.components.GameCover
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.components.PlatformCard
import com.rommdroid.ui.components.SectionHeader
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

@Composable
fun Logo(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        com.rommdroid.ui.components.LogoTile(32.dp)
        Spacer(Modifier.width(10.dp))
        Text("ROMM", fontFamily = PixelFont, fontSize = 15.sp, color = Retro.Ink)
        Text("DROID", fontFamily = PixelFont, fontSize = 15.sp, color = Retro.Mint)
    }
}

@Composable
fun LogoMark(modifier: Modifier = Modifier) {
    com.rommdroid.ui.components.LogoTile(44.dp, modifier.padding(vertical = 12.dp))
}

@Composable
fun ConnectionChip(state: ConnectionState, onClick: () -> Unit) {
    val (label, color, icon) = when (state) {
        is ConnectionState.Connected -> Triple("RomM online", Retro.Mint, Icons.Filled.Cloud)
        ConnectionState.Checking -> Triple("Syncing", Retro.Amber, Icons.Filled.Cloud)
        is ConnectionState.Failed -> Triple("RomM offline", Retro.Pink, Icons.Filled.CloudOff)
        ConnectionState.NotConfigured -> Triple("Local only", Retro.InkDim, Icons.Filled.CloudOff)
    }
    Row(
        Modifier.retroClickable(RoundedCornerShape(20.dp)) { onClick() }.background(color.copy(alpha = 0.14f)).border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(label.uppercase(), fontFamily = LabelFont, fontSize = 11.sp, color = color)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    lib: LibraryState,
    onPlatform: (Platform) -> Unit,
    onGame: (Game) -> Unit,
    onPlay: (Game) -> Unit,
    onSettings: () -> Unit,
    onRefresh: () -> Unit,
    onAllSystems: () -> Unit,
    onOnDevice: () -> Unit = {},
    banner: @Composable () -> Unit = {},
    raCard: @Composable () -> Unit = {},
    lists: com.rommdroid.data.ListsState? = null,
    onList: (com.rommdroid.data.GameList) -> Unit = {},
    layout: List<HomeSection> = HomeSection.defaultOrder,
    hidden: Set<HomeSection> = emptySet(),
    collapsed: Set<HomeSection> = emptySet(),
    onToggleSection: (HomeSection) -> Unit = {},
    onMoveSection: (HomeSection, Int) -> Unit = { _, _ -> },
    onRemoveSection: (HomeSection) -> Unit = {},
) {
    val visible = layout.filter { it !in hidden }
    @Composable
    fun header(section: HomeSection, title: String, marker: (@Composable () -> Unit)? = null, action: (@Composable () -> Unit)? = null) {
        val i = visible.indexOf(section)
        com.rommdroid.ui.HomeSectionHeader(
            title = title, collapsed = section in collapsed, onToggle = { onToggleSection(section) },
            onMoveUp = if (i > 0) ({ onMoveSection(section, -1) }) else null,
            onMoveDown = if (i in 0 until visible.lastIndex) ({ onMoveSection(section, +1) }) else null,
            onRemove = { onRemoveSection(section) },
            marker = marker ?: { Box(Modifier.size(8.dp).background(Retro.Pink)) },
            action = action,
        )
    }
    fun open(section: HomeSection) = section !in collapsed
    val platforms = rememberPlatforms(lib) {
        val withGames = Platforms.all.filter { lib.countFor(it.id) > 0 }
        val featured = Platforms.featured.mapNotNull { Platforms.byId(it) }
        (withGames + featured).distinct().sortedBy { it.name.lowercase() }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        // Pinned: the logo, RomM status and refresh stay at the top while the shelf scrolls.
        stickyHeader {
            Row(
                Modifier.fillMaxWidth().background(Retro.Night.copy(alpha = 0.96f)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Logo(Modifier.weight(1f))
                ConnectionChip(lib.connection, onSettings)
                IconButton(onClick = onRefresh) {
                    if (lib.syncing || lib.scanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Retro.Mint)
                    else Icon(Icons.Filled.Refresh, "Refresh", tint = Retro.InkDim)
                }
            }
        }
        item { banner() }
        visible.forEach { section ->
            when (section) {
                HomeSection.CONTINUE -> item(key = "continue") {
                    val last = lib.recents.firstOrNull()?.game
                    if (last != null) ContinueHero(last, onPlay = { onPlay(last) }, onOpen = { onGame(last) })
                    else WelcomeHero(lib, onSettings)
                }
                HomeSection.STATS -> item(key = "stats") { StatsStrip(lib, onOnDevice, onAllSystems) }
                HomeSection.RETROACHIEVEMENTS -> item(key = "ra") { raCard() }
                HomeSection.LIST_SHORTCUTS -> if (lists != null) item(key = "lists") { com.rommdroid.ui.ListShortcuts(lists, onList) }
                HomeSection.FAVOURITES, HomeSection.TO_PLAY -> if (lists != null) {
                    val list = if (section == HomeSection.FAVOURITES) com.rommdroid.data.GameList.FAVOURITES else com.rommdroid.data.GameList.TO_PLAY
                    if (lists.entries(list).isNotEmpty()) {
                        item(key = section.name + "-h") {
                            header(section, list.title,
                                marker = { Icon(list.icon(true), null, tint = list.color(), modifier = Modifier.size(14.dp)) },
                                action = { Text("ALL ${lists.entries(list).size} ›", fontFamily = LabelFont, color = Retro.Mint, modifier = Modifier.retroClickable { onList(list) }.padding(6.dp)) })
                        }
                        if (open(section)) item(key = section.name) { com.rommdroid.ui.ListGamesRow(list, lists, lib, onGame) }
                    }
                }
                HomeSection.RECENT -> {
                    // With "Continue playing" shown, the most recent game is already up there.
                    val recent = if (HomeSection.CONTINUE in hidden) lib.recents else lib.recents.drop(1)
                    if (recent.isNotEmpty()) {
                        item(key = "recent-h") { header(section, "Recently played") }
                        if (open(section)) item(key = "recent") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(recent, key = { it.game.key }) { r ->
                                    GameCard(r.game, r.game.key in lib.downloaded, lib.downloads[r.game.key], Modifier.width(128.dp), showPlatform = true) { onGame(r.game) }
                                }
                            }
                        }
                    }
                }
                HomeSection.SYSTEMS -> {
                    item(key = "systems-h") { header(section, "Systems", action = { Text("ALL ›", fontFamily = LabelFont, color = Retro.Mint, modifier = Modifier.retroClickable { onAllSystems() }.padding(6.dp)) }) }
                    if (open(section)) item(key = "systems") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(platforms, key = { it.id }) { p ->
                                PlatformCard(p, lib.countFor(p.id), Modifier.width(168.dp).aspectRatio(0.82f)) { onPlatform(p) }
                            }
                        }
                    }
                }
                HomeSection.NEW_ON_ROMM -> if (lib.rommRecent.isNotEmpty()) {
                    item(key = "new-h") { header(section, "New on RomM") }
                    if (open(section)) item(key = "new") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(lib.rommRecent, key = { it.key }) { g ->
                                GameCard(g, g.key in lib.downloaded, lib.downloads[g.key], Modifier.width(128.dp), showPlatform = true) { onGame(g) }
                            }
                        }
                    }
                }
                HomeSection.ON_DEVICE -> {
                    // Downloads first (newest first) so a game you just fetched from RomM is right here.
                    val onDevice = lib.onDevice.take(20)
                    if (onDevice.isNotEmpty()) {
                        item(key = "device-h") {
                            header(section, "On this device", action = {
                                Text("ALL ${lib.onDeviceCount} ›", fontFamily = LabelFont, color = Retro.Mint, modifier = Modifier.retroClickable { onOnDevice() }.padding(6.dp))
                            })
                        }
                        if (open(section)) item(key = "device") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(onDevice, key = { "dev-" + it.key }) { g ->
                                    GameCard(g, g.key in lib.downloaded, lib.downloads[g.key], Modifier.width(128.dp), showPlatform = true) { onGame(g) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun rememberPlatforms(lib: LibraryState, calc: () -> List<Platform>) = androidx.compose.runtime.remember(lib.local.size, lib.romm.size) { calc() }

@Composable
private fun ContinueHero(game: Game, onPlay: () -> Unit, onOpen: () -> Unit) {
    val p = game.platform ?: return
    val accent = Color(p.accent)
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(p.secondary), Color(p.primary), Retro.Night)))
            .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.65f))))
            .border(2.dp, accent.copy(alpha = 0.6f), shape)
            .retroClickable(shape, accent) { onOpen() }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameCover(game, Modifier.width(104.dp).aspectRatio(0.78f).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("CONTINUE", fontFamily = LabelFont, fontSize = 12.sp, color = Retro.Mint)
                Spacer(Modifier.height(6.dp))
                Text(game.title, fontFamily = PixelFont, fontSize = 13.sp, lineHeight = 19.sp, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                PixelChip(p.name, Color.White)
                Spacer(Modifier.height(12.dp))
                PixelButton("Play", onPlay, color = Retro.Pink, icon = Icons.Filled.PlayArrow, height = 44.dp)
            }
        }
    }
}

@Composable
private fun WelcomeHero(lib: LibraryState, onSettings: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF2A1F5C), Color(0xFF13142A))))
            .border(2.dp, Retro.Violet.copy(alpha = 0.6f), shape).padding(20.dp),
    ) {
        Text("PRESS START", fontFamily = PixelFont, fontSize = 16.sp, color = Retro.Amber)
        Spacer(Modifier.height(10.dp))
        Text(
            if (lib.all.isEmpty()) "Add a ROM folder on this device or connect your RomM server to fill your shelf."
            else "Pick a system below, or jump straight into a game.",
            style = MaterialTheme.typography.bodyMedium, color = Retro.Ink,
        )
        if (lib.all.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            PixelButton("Set up sources", onSettings, icon = Icons.Filled.FolderOpen)
        }
    }
}

@Composable
private fun StatsStrip(lib: LibraryState, onOnDevice: () -> Unit, onSystems: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("Games", lib.all.size.toString(), Retro.Violet, Modifier.weight(1f), onSystems)
        Stat("On device", lib.onDeviceCount.toString(), Retro.Amber, Modifier.weight(1f), onOnDevice)
        Stat("In RomM", lib.romm.size.toString(), Retro.Mint, Modifier.weight(1f), onSystems)
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.retroClickable(RoundedCornerShape(12.dp)) { onClick() }.background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(value, fontFamily = PixelFont, fontSize = 16.sp, color = color)
        Spacer(Modifier.height(6.dp))
        Text(label.uppercase(), fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim)
    }
}
