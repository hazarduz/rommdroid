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


/** Settings section for handing games to the RetroArch app, ES-DE style. */
@Composable
fun RetroArchSettings(settings: SettingsState, installed: Boolean, onUpdate: ((SettingsState) -> SettingsState) -> Unit, playStoreBuild: Boolean = false, onGetRetroArch: () -> Unit) {
    Column {
        Text(
            "Play games in the RetroArch app instead of RomMDroid's built-in emulator. RetroArch is approved by RetroAchievements, so achievements unlock " +
                "there with its own pop-ups and count on your profile. Quit RetroArch to come back here; RomMDroid then refreshes your achievements.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
        )
        Spacer(Modifier.height(10.dp))
        PixelChip(
            when { !installed -> "RetroArch not installed"; playStoreBuild -> "Google Play version installed"; else -> "RetroArch installed" },
            if (installed && !playStoreBuild) Retro.Mint else Retro.Pink,
        )
        if (playStoreBuild) {
            Spacer(Modifier.height(8.dp))
            Text(
                "The Google Play version of RetroArch often can't start games from other apps (you get a black screen) and is missing some cores. " +
                    "Uninstall it and install RetroArch from retroarch.com (64-bit), F-Droid or the Samsung Galaxy Store instead.",
                style = MaterialTheme.typography.bodySmall, color = Retro.Pink,
            )
            Spacer(Modifier.height(8.dp))
            PixelButton("Get RetroArch from retroarch.com", onGetRetroArch, color = Retro.PanelHi, height = 44.dp)
        }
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
        Text("If a game opens to a black screen, the core for that system isn't installed in RetroArch yet (step 3).",
            style = MaterialTheme.typography.bodySmall, color = Retro.Amber, modifier = Modifier.padding(top = 4.dp))
        Text(
            "1. Allow RetroArch \"All files access\" when it asks, so it can open your games.\n" +
                "2. Settings → Achievements: sign in to RetroAchievements (hardcore mode is up to you).\n" +
                "3. Main Menu → Load Core → Download a Core, and get the cores for your systems:\n" +
                Platforms.all.filter { it.core != null && it.id != "3ds" }.groupBy { it.core!! }
                    .entries.joinToString("\n") { (core, ps) -> "    • ${com.rommdroid.game.CORE_NAMES[core] ?: core} — ${ps.joinToString(", ") { it.shortName }}" },
            style = MaterialTheme.typography.bodySmall, color = Retro.Ink, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text("Games from RomM are copied to Download/RomMDroid so RetroArch can read them.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
    }
}
