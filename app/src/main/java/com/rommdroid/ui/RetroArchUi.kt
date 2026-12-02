package com.rommdroid.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.Platforms
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.Retro

/** How RetroArch's core downloader names each core. */
private val coreNames = mapOf(
    "genesis_plus_gx" to "Genesis Plus GX", "picodrive" to "PicoDrive", "fceumm" to "FCEUmm", "snes9x" to "Snes9x",
    "mupen64plus_next_gles3" to "Mupen64Plus-Next", "gambatte" to "Gambatte", "mgba" to "mGBA", "melonds" to "melonDS",
    "pcsx_rearmed" to "PCSX-ReARMed", "mednafen_pce_fast" to "Beetle PCE FAST", "mednafen_ngp" to "Beetle NeoPop",
    "mednafen_wswan" to "Beetle WonderSwan", "handy" to "Handy", "stella2014" to "Stella 2014",
)

/** Settings section for handing games to the RetroArch app, ES-DE style. */
@Composable
fun RetroArchSettings(settings: SettingsState, installed: Boolean, onUpdate: ((SettingsState) -> SettingsState) -> Unit, onGetRetroArch: () -> Unit) {
    Column {
        Text(
            "Play games in the RetroArch app instead of RomMDroid's built-in emulator. RetroArch is approved by RetroAchievements, so achievements unlock " +
                "there with its own pop-ups and count on your profile. Quit RetroArch to come back here; RomMDroid then refreshes your achievements.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
        )
        Spacer(Modifier.height(10.dp))
        PixelChip(if (installed) "RetroArch installed" else "RetroArch not installed", if (installed) Retro.Mint else Retro.Pink)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Play all games in RetroArch", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(settings.useRetroArch && installed, { v -> onUpdate { it.copy(useRetroArch = v) } }, enabled = installed,
                colors = SwitchDefaults.colors(checkedTrackColor = Retro.Violet))
        }
        if (!installed) {
            Spacer(Modifier.height(8.dp))
            PixelButton("Get RetroArch", onGetRetroArch, color = Retro.PanelHi, height = 44.dp)
            return@Column
        }
        Spacer(Modifier.height(10.dp))
        Text("ONE-TIME SETUP IN RETROARCH", fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim)
        Text(
            "1. Allow RetroArch \"All files access\" when it asks, so it can open your games.\n" +
                "2. Settings → Achievements: sign in to RetroAchievements (hardcore mode is up to you).\n" +
                "3. Main Menu → Load Core → Download a Core, and get the cores for your systems:\n" +
                Platforms.all.filter { it.core != null && it.id != "3ds" }.groupBy { it.core!! }
                    .entries.joinToString("\n") { (core, ps) -> "    • ${coreNames[core] ?: core} — ${ps.joinToString(", ") { it.shortName }}" },
            style = MaterialTheme.typography.bodySmall, color = Retro.Ink, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text("Games from RomM are copied to Download/RomMDroid so RetroArch can read them.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
    }
}
