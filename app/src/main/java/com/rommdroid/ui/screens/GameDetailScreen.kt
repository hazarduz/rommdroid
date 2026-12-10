package com.rommdroid.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.LibraryState
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.GameCover
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.components.PlatformArt
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameDetailScreen(
    game: Game,
    lib: LibraryState,
    settings: SettingsState,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onPlayExternal: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    achievements: (@Composable () -> Unit)? = null,
    onPlayRetroArch: (() -> Unit)? = null,
    listButtons: (@Composable () -> Unit)? = null,
    onCancelDownload: (() -> Unit)? = null,
    bios: (@Composable () -> Unit)? = null,
) {
    val p = game.platform ?: return
    val accent = Color(p.accent)
    val downloaded = game.key in lib.downloaded
    val progress = lib.downloads[game.key]
    val builtIn = settings.useBuiltIn(p)

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(Color(p.secondary), Color(p.primary).copy(alpha = 0.6f), Retro.Night))))
        PlatformArt(p, Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 8.dp).size(180.dp, 130.dp))
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > 640.dp
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.35f))) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Spacer(Modifier.height(24.dp))
                val cover = @Composable {
                    GameCover(game, Modifier.width(if (wide) 240.dp else 170.dp).aspectRatio(0.75f).clip(RoundedCornerShape(14.dp)).border(3.dp, accent, RoundedCornerShape(14.dp)))
                }
                val info = @Composable {
                    Column {
                        PixelChip(p.name, accent, filled = true)
                        Spacer(Modifier.height(10.dp))
                        Text(game.title, fontFamily = PixelFont, fontSize = 17.sp, lineHeight = 26.sp, color = Color.White)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            game.year?.let { PixelChip(it.toString(), Retro.InkDim) }
                            game.regions.forEach { PixelChip(it, Retro.Amber) }
                            game.genres.take(3).forEach { PixelChip(it, Retro.Violet) }
                            PixelChip(if (game.source == GameSource.LOCAL) "On device" else if (downloaded) "Downloaded" else "In RomM", if (game.source == GameSource.LOCAL || downloaded) Retro.Mint else Retro.Violet)
                            if (game.source == GameSource.LOCAL && game.matchedRommId != null) PixelChip("Info from RomM", Retro.Violet)
                            game.rating?.let { PixelChip("★ ${(it / 10f).let { r -> String.format(java.util.Locale.US, "%.1f", r) }}", Retro.Amber) }
                        }
                    }
                }
                if (wide) Row(verticalAlignment = Alignment.Bottom) { cover(); Spacer(Modifier.width(20.dp)); Box(Modifier.weight(1f)) { info() } }
                else { cover(); Spacer(Modifier.height(16.dp)); info() }

                Spacer(Modifier.height(20.dp))
                Column(Modifier.widthIn(max = 520.dp)) {
                    val partial = lib.partial[game.key]
                    val downloadError = lib.downloadErrors[game.key]
                    if (progress != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("DOWNLOADING ${if (progress >= 0) "${(progress * 100).toInt()}%" else "…"}", fontFamily = LabelFont, color = Retro.Mint, modifier = Modifier.weight(1f))
                            if (onCancelDownload != null) Text("CANCEL", fontFamily = LabelFont, color = Retro.Pink,
                                modifier = Modifier.retroClickable(RoundedCornerShape(6.dp)) { onCancelDownload() }.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { progress.coerceAtLeast(0f) }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Retro.Mint)
                        Text("Keeps going with the screen off or in another app.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, modifier = Modifier.padding(top = 4.dp))
                        Spacer(Modifier.height(12.dp))
                    } else if (downloadError != null) {
                        Text(downloadError, style = MaterialTheme.typography.bodySmall, color = Retro.Pink)
                        Spacer(Modifier.height(10.dp))
                    }
                    val inRetroArch = settings.useRetroArch && onPlayRetroArch != null
                    val playLabel = when {
                        game.source == GameSource.ROMM && !downloaded && partial != null -> "Resume download & play"
                        game.source == GameSource.ROMM && !downloaded -> if (inRetroArch) "Download & play in RetroArch" else "Download & play"
                        inRetroArch -> "Play in RetroArch"
                        else -> "Play"
                    }
                    PixelButton(playLabel, onPlay, Modifier.fillMaxWidth(), color = Retro.Pink, icon = Icons.Filled.PlayArrow, enabled = progress == null)
                    Spacer(Modifier.height(12.dp))
                    if (onPlayRetroArch != null && !settings.useRetroArch) {
                        PixelButton("Play in RetroArch", onPlayRetroArch, Modifier.fillMaxWidth(), color = Color(0xFF3A2E7A), height = 46.dp, enabled = progress == null)
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PixelButton("Other app", onPlayExternal, Modifier.weight(1f), color = Retro.PanelHi, icon = Icons.AutoMirrored.Filled.OpenInNew, height = 46.dp)
                        if (game.source == GameSource.ROMM) {
                            if (downloaded) PixelButton("Remove", onDelete, Modifier.weight(1f), color = Retro.PanelHi, icon = Icons.Filled.Delete, height = 46.dp)
                            else PixelButton(if (partial != null) "Resume ${(partial * 100).toInt()}%" else "Download", onDownload, Modifier.weight(1f), color = Retro.PanelHi, icon = Icons.Filled.CloudDownload, height = 46.dp, enabled = progress == null)
                        }
                    }
                    if (listButtons != null) { Spacer(Modifier.height(12.dp)); listButtons() }
                    if (bios != null) { Spacer(Modifier.height(12.dp)); bios() }
                }
                if (!game.summary.isNullOrBlank()) {
                    Spacer(Modifier.height(24.dp))
                    Text("ABOUT", fontFamily = PixelFont, fontSize = 11.sp, color = Retro.Mint)
                    Spacer(Modifier.height(8.dp))
                    Text(game.summary, style = MaterialTheme.typography.bodyMedium, color = Retro.Ink, modifier = Modifier.widthIn(max = 720.dp))
                }
                if (game.screenshots.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    Text("SCREENSHOTS", fontFamily = PixelFont, fontSize = 11.sp, color = Retro.Mint)
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(game.screenshots.size) { i ->
                            coil.compose.AsyncImage(
                                model = com.rommdroid.ui.components.artworkModel(game.screenshots[i]),
                                contentDescription = "Screenshot ${i + 1} of ${game.title}",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.height(140.dp).aspectRatio(4f / 3f).clip(RoundedCornerShape(10.dp)).background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(10.dp)),
                            )
                        }
                    }
                }
                if (achievements != null) {
                    Spacer(Modifier.height(24.dp))
                    achievements()
                }
                Spacer(Modifier.height(24.dp))
                Text("DETAILS", fontFamily = PixelFont, fontSize = 11.sp, color = Retro.Mint)
                Spacer(Modifier.height(8.dp))
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    game.developer?.let { DetailRow("Developer", it) }
                    game.publisher?.takeIf { it != game.developer }?.let { DetailRow("Publisher", it) }
                    game.franchise?.let { DetailRow("Series", it) }
                    game.players?.let { DetailRow("Players", it) }
                    game.ageRating?.let { DetailRow("Rated", it) }
                    DetailRow("File", game.fileName)
                    if (game.sizeBytes > 0) DetailRow("Size", humanSize(game.sizeBytes))
                    DetailRow("Source", when {
                        game.source == GameSource.ROMM -> "RomM #${game.rommId}"
                        game.matchedRommId != null -> "Device folder · info from RomM #${game.matchedRommId}"
                        else -> "Device folder"
                    })
                    DetailRow("Runs in", when {
                        settings.useRetroArch && onPlayRetroArch != null -> "RetroArch (${p.core} core)"
                        builtIn -> "RomMDroid (${p.core} core)"
                        else -> com.rommdroid.game.ExternalEmulators.describe(androidx.compose.ui.platform.LocalContext.current, p)
                    })
                    p.coreNote?.let { DetailRow("Note", it) }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label.uppercase(), fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim, modifier = Modifier.width(96.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = Retro.Ink)
    }
}

fun humanSize(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB")
    var v = bytes.toDouble(); var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (i == 0) "$bytes B" else String.format(java.util.Locale.US, "%.1f %s", v, units[i])
}
