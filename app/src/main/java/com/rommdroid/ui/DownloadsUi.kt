package com.rommdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.Game
import com.rommdroid.data.LibraryState
import com.rommdroid.ui.components.EmptyState
import com.rommdroid.ui.components.GameCover
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.screens.humanSize
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

/**
 * The Downloads tab: what's downloading now, downloads that stopped part-way (resume them),
 * and games downloaded from RomM with the space they take.
 */
@Composable
fun DownloadsScreen(
    lib: LibraryState,
    onGame: (Game) -> Unit,
    onCancel: (Game) -> Unit,
    onResume: (Game) -> Unit,
    onRemove: (Game) -> Unit,
) {
    val active = lib.downloads.keys.mapNotNull { lib.find(it) }
    val stopped = (lib.partial.keys + lib.downloadErrors.keys).distinct().filter { it !in lib.downloads }.mapNotNull { lib.find(it) }
    val done = lib.downloadedGames.sortedBy { it.title.lowercase() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("DOWNLOADS", fontFamily = PixelFont, fontSize = 16.sp, color = Retro.Mint)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelChip("${done.size} on device · ${humanSize(lib.downloadedBytes)}", Retro.Mint)
                if (active.isNotEmpty()) PixelChip("${active.size} downloading", Retro.Amber)
            }
        }
        if (active.isEmpty() && stopped.isEmpty() && done.isEmpty()) item {
            EmptyState("Nothing downloaded yet", "Games you download from RomM show up here. They keep downloading with the screen off or in another app.")
        }
        if (active.isNotEmpty()) {
            item { Heading("DOWNLOADING NOW") }
            items(active, key = { "a-" + it.key }) { g ->
                val p = lib.downloads[g.key] ?: -1f
                DownloadRow(g, onGame, sub = if (p >= 0) "${(p * 100).toInt()}%" + (g.sizeBytes.takeIf { it > 0 }?.let { " of ${humanSize(it)}" } ?: "") else "Starting…", progress = p) {
                    IconButton(onClick = { onCancel(g) }) { Icon(Icons.Filled.Close, "Cancel ${g.title}", tint = Retro.Pink) }
                }
            }
        }
        if (stopped.isNotEmpty()) {
            item { Heading("STOPPED") }
            items(stopped, key = { "s-" + it.key }) { g ->
                val part = lib.partial[g.key]
                DownloadRow(g, onGame, sub = lib.downloadErrors[g.key] ?: part?.let { "Stopped at ${(it * 100).toInt()}%" } ?: "Stopped", progress = part, error = g.key in lib.downloadErrors) {
                    IconButton(onClick = { onResume(g) }) { Icon(Icons.Filled.Refresh, "Resume ${g.title}", tint = Retro.Mint) }
                }
            }
        }
        if (done.isNotEmpty()) {
            item { Heading("ON THIS DEVICE") }
            items(done, key = { "d-" + it.key }) { g ->
                DownloadRow(g, onGame, sub = listOfNotNull(g.platform?.shortName, g.sizeBytes.takeIf { it > 0 }?.let(::humanSize)).joinToString(" · ")) {
                    IconButton(onClick = { onRemove(g) }) { Icon(Icons.Filled.Delete, "Remove ${g.title}", tint = Retro.InkDim) }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
}

@Composable
private fun DownloadRow(game: Game, onGame: (Game) -> Unit, sub: String, progress: Float? = null, error: Boolean = false, action: @Composable () -> Unit) {
    Row(
        Modifier.widthIn(max = 760.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(12.dp))
            .retroClickable(RoundedCornerShape(12.dp)) { onGame(game) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameCover(game, Modifier.width(44.dp).aspectRatio(0.75f).clip(RoundedCornerShape(6.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(game.title, style = MaterialTheme.typography.bodyMedium, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = if (error) Retro.Pink else Retro.InkDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (progress != null) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { progress.coerceAtLeast(0f) }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (error) Retro.Amber else Retro.Mint, trackColor = Color.White.copy(alpha = 0.08f))
            }
        }
        Column(Modifier.size(48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { action() }
    }
}
