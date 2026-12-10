package com.rommdroid.ui

import android.app.Presentation
import android.os.Bundle
import android.view.Display
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.rommdroid.data.BiosChoice
import com.rommdroid.data.Game
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Platform
import com.rommdroid.data.RommFirmware
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.GameCover
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.components.PlatformArt
import com.rommdroid.ui.components.artworkModel
import com.rommdroid.ui.screens.GameDetails
import com.rommdroid.ui.screens.GameScreenshots
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro
import com.rommdroid.ui.theme.RomMDroidTheme

/** What the second screen shows: follows the page open on the main screen. */
sealed interface CompanionView {
    data object Home : CompanionView
    data class OfGame(val game: Game) : CompanionView
    data class OfPlatform(val platform: Platform) : CompanionView
}

/**
 * The second screen (AYN Thor's bottom screen, or an external display) while browsing. It never
 * takes the controller's focus, so the D-pad keeps driving the main screen; it can be touched.
 */
class CompanionPresentation(private val activity: ComponentActivity, display: Display, private val content: @Composable () -> Unit) :
    Presentation(activity, display) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setContent { RomMDroidTheme { Box(Modifier.fillMaxSize().background(Retro.Night)) { content() } } }
        }
        setContentView(view)
        @Suppress("DEPRECATION")
        window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
}

/** Everything the companion pages need from the app. */
class CompanionData(
    val lib: LibraryState,
    val settings: SettingsState,
    val firmwareFor: (Platform) -> List<RommFirmware> = { emptyList() },
    val isInstalled: (RommFirmware) -> Boolean = { false },
    val runsIn: @Composable (Platform) -> String = { p -> if (settings.useBuiltIn(p)) "RomMDroid (${p.core} core)" else "Emulator app" },
    val achievements: (@Composable (Game) -> Unit)? = null,
)

@Composable
fun CompanionScreen(view: CompanionView, data: CompanionData) {
    when (view) {
        is CompanionView.OfGame -> GameCompanion(view.game, data)
        is CompanionView.OfPlatform -> PlatformCompanion(view.platform, data)
        CompanionView.Home -> HomeCompanion(data)
    }
}

@Composable
private fun GameCompanion(game: Game, data: CompanionData) {
    val p = game.platform ?: return
    var hero by remember(game.key) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val shot = game.screenshots.getOrNull(hero)
            if (shot != null) {
                coil.compose.AsyncImage(
                    model = artworkModel(shot), contentDescription = "Screenshot of ${game.title}", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Retro.Panel)
                        .border(2.dp, Color(p.accent), RoundedCornerShape(14.dp)),
                )
            } else {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(p.secondary), Color(p.primary)))).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    GameCover(game, Modifier.height(150.dp).aspectRatio(0.75f).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(14.dp))
                    PlatformArt(p, Modifier.weight(1f).height(120.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(game.title, fontFamily = PixelFont, fontSize = 13.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (game.screenshots.size > 1) GameScreenshots(game, height = 70.dp) { hero = it }
        data.achievements?.let { Spacer(Modifier.height(20.dp)); it(game) }
        GameDetails(game, data.settings, retroArchAvailable = false)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PlatformCompanion(p: Platform, data: CompanionData) {
    val lib = data.lib
    val games = lib.gamesFor(p.id)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(p.secondary), Color(p.primary))))
            .border(2.dp, Color(p.accent).copy(alpha = 0.6f), RoundedCornerShape(18.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name.uppercase(), fontFamily = PixelFont, fontSize = 14.sp, lineHeight = 20.sp, color = Color.White,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.3f)).padding(4.dp))
                Spacer(Modifier.height(6.dp))
                Text(listOfNotNull(p.maker.takeIf { it.isNotBlank() }, p.year.takeIf { it > 0 }?.toString(), p.bits.takeIf { it.isNotBlank() }).joinToString(" · "),
                    fontFamily = LabelFont, fontSize = 12.sp, color = Color.White)
            }
            PlatformArt(p, Modifier.size(150.dp, 105.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("GAMES", games.size.toString(), Retro.Mint, Modifier.weight(1f))
            Stat("ON DEVICE", games.count { lib.isOnDevice(it) }.toString(), Retro.Amber, Modifier.weight(1f))
            Stat("IN ROMM", games.count { it.source == com.rommdroid.data.GameSource.ROMM }.toString(), Retro.Violet, Modifier.weight(1f))
        }
        Section("RUNS IN")
        Text(data.runsIn(p), style = MaterialTheme.typography.bodyMedium, color = Retro.Ink)
        p.coreNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, modifier = Modifier.padding(top = 4.dp)) }
        val fw = data.firmwareFor(p)
        if (fw.isNotEmpty() || BiosChoice.supports(p)) {
            Section("BIOS")
            if (BiosChoice.supports(p)) Text("Using: ${biosSummary(p, null, data.settings)}", style = MaterialTheme.typography.bodyMedium, color = Retro.Ink)
            fw.sortedBy { it.fileName.lowercase() }.forEach { f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f.fileName, style = MaterialTheme.typography.bodySmall, color = Retro.Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (data.isInstalled(f)) Icon(Icons.Filled.CheckCircle, "On device", tint = Retro.Mint, modifier = Modifier.size(18.dp))
                    else Icon(Icons.Filled.CloudDownload, "In RomM", tint = Retro.Violet, modifier = Modifier.size(18.dp))
                }
            }
            if (fw.isEmpty()) Text("No BIOS for this system on your RomM server.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
        }
        val recent = lib.recents.map { it.game }.filter { it.platformId == p.id }.take(6)
        if (recent.isNotEmpty()) {
            Section("PLAYED LATELY")
            CoverRow(recent)
        }
    }
}

@Composable
private fun HomeCompanion(data: CompanionData) {
    val lib = data.lib
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("ROMMDROID", fontFamily = PixelFont, fontSize = 18.sp, color = Retro.Mint)
        Text("Pick a game on the top screen to see its screenshots, achievements and details here.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
            modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("SYSTEMS", lib.all.map { it.platformId }.distinct().size.toString(), Retro.Mint, Modifier.weight(1f))
            Stat("GAMES", lib.all.size.toString(), Retro.Violet, Modifier.weight(1f))
            Stat("ON DEVICE", lib.onDeviceCount.toString(), Retro.Amber, Modifier.weight(1f))
        }
        if (lib.downloads.isNotEmpty()) {
            Section("DOWNLOADING")
            lib.downloads.forEach { (key, p) ->
                val g = lib.find(key)
                Text(g?.title ?: key, style = MaterialTheme.typography.bodySmall, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(progress = { p.coerceAtLeast(0f) }, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp).height(6.dp).clip(RoundedCornerShape(3.dp)), color = Retro.Mint)
            }
        }
        val recent = lib.recents.map { it.game }.take(8)
        if (recent.isNotEmpty()) { Section("PLAYED LATELY"); CoverRow(recent) }
        val fresh = lib.rommRecent.take(8)
        if (fresh.isNotEmpty()) { Section("NEW ON ROMM"); CoverRow(fresh) }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(18.dp))
    Text(title, fontFamily = PixelFont, fontSize = 11.sp, color = Retro.Mint)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Retro.Panel).border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(value, fontFamily = PixelFont, fontSize = 18.sp, color = color)
        Spacer(Modifier.height(4.dp))
        Text(label, fontFamily = LabelFont, fontSize = 10.sp, color = Retro.InkDim)
    }
}

@Composable
private fun CoverRow(games: List<Game>) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(games.size) { i ->
            Column(Modifier.width(84.dp)) {
                GameCover(games[i], Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(8.dp)))
                Text(games[i].title, fontSize = 10.sp, lineHeight = 12.sp, color = Retro.InkDim, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

