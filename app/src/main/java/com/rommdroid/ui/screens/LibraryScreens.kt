package com.rommdroid.ui.screens

import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.rommdroid.ui.components.retroClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.CoreManager
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Platform
import com.rommdroid.data.Platforms
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.EmptyState
import com.rommdroid.ui.components.GameCard
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.components.PlatformArt
import com.rommdroid.ui.components.PlatformCard
import com.rommdroid.ui.components.SectionHeader
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

@Composable
fun SystemsScreen(lib: LibraryState, onPlatform: (Platform) -> Unit) {
    val (have, rest) = Platforms.all.sortedBy { it.name.lowercase() }.partition { lib.countFor(it.id) > 0 }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(156.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("SYSTEMS", fontFamily = PixelFont, fontSize = 18.sp, color = Retro.Ink, modifier = Modifier.padding(vertical = 8.dp))
        }
        items(have, key = { it.id }) { p ->
            PlatformCard(p, lib.countFor(p.id), Modifier.aspectRatio(0.82f)) { onPlatform(p) }
        }
        if (rest.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Supported, no games yet", Modifier.padding(top = 8.dp)) }
            items(rest, key = { "e" + it.id }) { p ->
                PlatformCard(p, 0, Modifier.aspectRatio(0.82f).then(Modifier.background(Color.Transparent))) { onPlatform(p) }
            }
        }
    }
}

enum class SourceFilter(val label: String) { ALL("All"), ON_DEVICE("On device"), ROMM("From RomM") }

@Composable
fun PlatformScreen(
    platform: Platform,
    lib: LibraryState,
    settings: SettingsState,
    coreState: CoreManager.CoreState?,
    onBack: () -> Unit,
    onGame: (Game) -> Unit,
    bios: (@Composable () -> Unit)? = null,
) {
    var filter by rememberSaveable { mutableStateOf(SourceFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    val games = lib.gamesFor(platform.id).filter {
        when (filter) {
            SourceFilter.ALL -> true
            SourceFilter.ON_DEVICE -> lib.isOnDevice(it)
            SourceFilter.ROMM -> it.source == GameSource.ROMM
        }
    }.filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(118.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { PlatformBanner(platform, lib.countFor(platform.id), settings, coreState, onBack) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                if (bios != null) { bios(); Spacer(Modifier.height(10.dp)) }
                SearchToggle(query, { query = it }, "Search ${platform.shortName} games")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SourceFilter.entries.toList()) { f ->
                        FilterChip(
                            selected = filter == f, onClick = { filter = f },
                            label = { Text(f.label.uppercase(), fontFamily = LabelFont) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(platform.accent).copy(alpha = 0.3f), selectedLabelColor = Color.White),
                        )
                    }
                }
            }
        }
        if (games.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState("No games here", "Put ${platform.name} games (${platform.extensions.joinToString { ".$it" }.ifEmpty { "disc images" }}) in a ROM folder, or add them to RomM.")
            }
        }
        items(games, key = { it.key }) { g ->
            GameCard(g, g.key in lib.downloaded, lib.downloads[g.key]) { onGame(g) }
        }
    }
}

@Composable
private fun PlatformBanner(p: Platform, count: Int, settings: SettingsState, core: CoreManager.CoreState?, onBack: () -> Unit) {
    val accent = Color(p.accent)
    Box(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(p.secondary), Color(p.primary))))
            .border(2.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(20.dp)),
    ) {
        PlatformArt(p, Modifier.align(Alignment.CenterEnd).width(170.dp).height(120.dp).padding(12.dp))
        Column(Modifier.padding(12.dp).padding(end = 150.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.3f))) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Spacer(Modifier.height(10.dp))
            Text(p.name.uppercase(), fontFamily = PixelFont, fontSize = 14.sp, lineHeight = 20.sp, color = Color.White,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.3f)).padding(4.dp))
            Spacer(Modifier.height(6.dp))
            Text(listOfNotNull(p.maker.takeIf { it.isNotBlank() }, p.year.takeIf { it > 0 }?.toString(), "$count games").joinToString(" · "), fontFamily = LabelFont, fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelChip(p.bits, Color.White)
                val builtIn = settings.useBuiltIn(p)
                val label = when {
                    !builtIn -> "External app"
                    core is CoreManager.CoreState.Ready -> "Core ready"
                    core is CoreManager.CoreState.Downloading -> "Core ${(core.progress * 100).toInt()}%"
                    else -> "Core on first play"
                }
                PixelChip(label, if (builtIn && core is CoreManager.CoreState.Ready) Retro.Mint else Retro.Amber, filled = true)
            }
        }
    }
}

/**
 * Search that only shows a text box after the Search button is pressed, so moving
 * through the screen with a controller or TV remote never pops up the keyboard.
 * The box closes again on Enter, Back / B, or when the keyboard is dismissed;
 * the query stays applied and is shown on the button with a clear (×) button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchToggle(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, accent: Color = Retro.Mint) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val buttonFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.isImeVisible
    var imeWasShown by remember { mutableStateOf(false) }

    fun close() {
        keyboard?.hide()
        editing = false
        imeWasShown = false
    }

    if (editing) {
        BackHandler { close() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() }; keyboard?.show() }
        // Keyboard dismissed (e.g. Back on a controller): leave the text box too.
        LaunchedEffect(imeVisible) {
            if (imeVisible) imeWasShown = true else if (imeWasShown) close()
        }
        OutlinedTextField(
            value = value, onValueChange = onChange, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                IconButton(onClick = { onChange(""); close() }) { Icon(Icons.Filled.Close, "Clear and close search") }
            },
            placeholder = { Text(hint) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { close() }, onDone = { close() }),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = Retro.Line, focusedContainerColor = Retro.Panel, unfocusedContainerColor = Retro.Panel),
            modifier = modifier.fillMaxWidth().focusRequester(focus),
        )
    } else {
        LaunchedEffect(Unit) { if (value.isNotEmpty()) runCatching { buttonFocus.requestFocus() } }
        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.focusRequester(buttonFocus).retroClickable(shape, accent) { editing = true }
                    .background(if (value.isEmpty()) Retro.Panel else accent.copy(alpha = 0.18f))
                    .border(1.dp, if (value.isEmpty()) Retro.Line else accent, shape)
                    .heightIn(min = 48.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = if (value.isEmpty()) Retro.Ink else accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (value.isEmpty()) "SEARCH" else "\u201C$value\u201D",
                    fontFamily = LabelFont, fontSize = 14.sp, color = Retro.Ink, maxLines = 1,
                )
            }
            if (value.isNotEmpty()) {
                Box(
                    Modifier.size(48.dp).retroClickable(RoundedCornerShape(12.dp), accent) { onChange("") }
                        .background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, "Clear search", tint = Retro.Ink, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

/** Every game that plays without a connection: RomM downloads first, then folder games. */
@Composable
fun OnDeviceScreen(lib: LibraryState, onBack: () -> Unit, onGame: (Game) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val games = lib.onDevice.filter { filter == null || it.platformId == filter }
    val platforms = Platforms.all.filter { p -> lib.onDevice.any { it.platformId == p.id } }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(118.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Retro.Panel)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Retro.Ink)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("ON THIS DEVICE", fontFamily = PixelFont, fontSize = 16.sp, color = Retro.Ink)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "${lib.downloadedGames.size} downloaded from RomM (${humanSize(lib.downloadedBytes)}) · ${lib.local.size} in your ROM folders. These play without a connection.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = Retro.InkDim,
                )
                if (platforms.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(platforms, key = { it.id }) { p ->
                            FilterChip(
                                selected = filter == p.id, onClick = { filter = if (filter == p.id) null else p.id },
                                label = { Text(p.shortName, fontFamily = LabelFont) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(p.accent).copy(alpha = 0.35f)),
                            )
                        }
                    }
                }
            }
        }
        if (games.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            EmptyState("Nothing here yet", "Download a game from RomM (open it and press Download) or add a ROM folder in Settings.")
        }
        items(games, key = { it.key }) { g -> GameCard(g, g.key in lib.downloaded, lib.downloads[g.key], showPlatform = true) { onGame(g) } }
    }
}

@Composable
fun SearchScreen(lib: LibraryState, onGame: (Game) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var platformFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val results = remember(query, platformFilter, lib.local.size, lib.romm.size) {
        lib.all.asSequence()
            .filter { platformFilter == null || it.platformId == platformFilter }
            .filter { query.length >= 2 && it.title.contains(query, true) || (query.isBlank() && platformFilter != null) }
            .take(300).toList()
    }
    val platforms = Platforms.all.filter { lib.countFor(it.id) > 0 }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(118.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text("SEARCH", fontFamily = PixelFont, fontSize = 18.sp, color = Retro.Ink, modifier = Modifier.padding(vertical = 8.dp))
                SearchToggle(query, { query = it }, "Search ${lib.all.size} games")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(platforms, key = { it.id }) { p ->
                        FilterChip(
                            selected = platformFilter == p.id,
                            onClick = { platformFilter = if (platformFilter == p.id) null else p.id },
                            label = { Text(p.shortName, fontFamily = LabelFont) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(p.accent).copy(alpha = 0.35f)),
                        )
                    }
                }
            }
        }
        if (results.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            EmptyState(if (query.isBlank()) "Press search" else "No matches", if (query.isBlank()) "Press Search to look for a game on this device or your RomM server, or pick a system above." else "Nothing on this device or your RomM server matches that.")
        }
        items(results, key = { it.key }) { g -> GameCard(g, g.key in lib.downloaded, lib.downloads[g.key], showPlatform = true) { onGame(g) } }
    }
}

