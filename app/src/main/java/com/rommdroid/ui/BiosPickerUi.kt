package com.rommdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rommdroid.data.BiosChoice
import com.rommdroid.data.Game
import com.rommdroid.data.Platform
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

/** One choice in the BIOS list; [value] null means "remove the pick". */
private data class Entry(val value: String?, val title: String, val note: String?, val downloadable: Boolean = false)

private fun entries(platform: Platform, game: Game?, settings: SettingsState, options: List<BiosChoice.Option>): List<Entry> {
    val systemPick = settings.biosChoices[BiosChoice.platformKey(platform.id)]?.takeIf { it != BiosChoice.AUTO }
    val head = if (game != null) listOf(
        Entry(null, "Same as ${platform.shortName} system", systemPick ?: "Automatic"),
        Entry(BiosChoice.AUTO, "Automatic", "The emulator uses the first BIOS it finds"),
    ) else listOf(Entry(null, "Automatic", "The emulator uses the first BIOS it finds"))
    return head + options.map { Entry(it.fileName, it.fileName, if (it.installed) "On this device" else "Downloads from RomM when you play", !it.installed) }
}

/** What's picked for a game or system, as shown on its page. */
fun biosSummary(platform: Platform, game: Game?, settings: SettingsState): String {
    val own = settings.biosChoices[if (game != null) BiosChoice.gameKey(game) else BiosChoice.platformKey(platform.id)]
    return when {
        own == null && game != null -> "Same as system · " + (settings.biosChoices[BiosChoice.platformKey(platform.id)]?.takeIf { it != BiosChoice.AUTO } ?: "Automatic")
        own == null || own == BiosChoice.AUTO -> "Automatic"
        else -> own
    }
}

/**
 * The "BIOS" row on a game or system page; opens the list of BIOS files to pick from.
 * [onSet] stores (key, file name / AUTO) or removes the key with null.
 */
@Composable
fun BiosPicker(platform: Platform, game: Game?, settings: SettingsState, options: List<BiosChoice.Option>, onSet: (String, String?) -> Unit, modifier: Modifier = Modifier) {
    if (!BiosChoice.supports(platform)) return
    var open by remember { mutableStateOf(false) }
    val key = if (game != null) BiosChoice.gameKey(game) else BiosChoice.platformKey(platform.id)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(12.dp))
            .retroClickable(RoundedCornerShape(12.dp)) { open = true }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Memory, null, tint = Retro.Violet, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(if (game != null) "BIOS FOR THIS GAME" else "${platform.shortName} BIOS", fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim)
            Text(biosSummary(platform, game, settings), style = MaterialTheme.typography.bodyMedium, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("CHANGE", fontFamily = LabelFont, fontSize = 12.sp, color = Retro.Violet)
    }
    if (open) Dialog(onDismissRequest = { open = false }) {
        BiosPickerList(platform, game, settings, options, settings.biosChoices[key]) { v -> onSet(key, v); open = false }
    }
}

@Composable
fun BiosPickerList(platform: Platform, game: Game?, settings: SettingsState, options: List<BiosChoice.Option>, selected: String?, onPick: (String?) -> Unit) {
    Column(
        Modifier.widthIn(max = 460.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Retro.Night).border(2.dp, Retro.Line, RoundedCornerShape(16.dp))
            .padding(16.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
    ) {
        Text("PICK A BIOS", fontFamily = PixelFont, fontSize = 13.sp, color = Retro.Mint)
        Spacer(Modifier.height(4.dp))
        Text(if (game != null) "${game.title} (${platform.shortName})" else platform.name, style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entries(platform, game, settings, options).forEach { e ->
                val on = e.value == selected
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (on) Retro.Violet.copy(alpha = 0.22f) else Retro.Panel)
                        .retroClickable(RoundedCornerShape(10.dp)) { onPick(e.value) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (on) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked, null, tint = if (on) Retro.Violet else Retro.InkDim, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(e.title, style = MaterialTheme.typography.bodyMedium, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        e.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Retro.InkDim) }
                    }
                    if (e.downloadable) Icon(Icons.Filled.CloudDownload, "From RomM", tint = Retro.Violet, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (options.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("No ${platform.shortName} BIOS files yet. Upload them to RomM (the system's Firmware tab) or import them in Settings → BIOS files.",
                style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
        }
        Spacer(Modifier.height(10.dp))
        Text("Used by RomMDroid's built-in emulator. RetroArch and other emulator apps choose their BIOS in their own settings.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
    }
}
