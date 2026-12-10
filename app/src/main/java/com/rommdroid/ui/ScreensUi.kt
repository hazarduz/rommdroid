package com.rommdroid.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.SettingsState
import com.rommdroid.game.Displays
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.Retro

/** Settings for dual-screen devices such as the AYN Thor. */
@Composable
fun ScreensSettings(settings: SettingsState, second: Displays.Info?, onUpdate: ((SettingsState) -> SettingsState) -> Unit) {
    Column {
        Text(
            "For devices with two screens, like the AYN Thor, or a phone or tablet with an external display connected.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
        )
        Spacer(Modifier.height(8.dp))
        PixelChip(
            second?.let { "Second screen: ${it.name} · ${it.width}×${it.height}" } ?: "No second screen detected",
            if (second != null) Retro.Mint else Retro.InkDim,
        )
        Spacer(Modifier.height(8.dp))
        Toggle("Game info on the second screen", settings.companionScreen, enabled = second != null) { v -> onUpdate { it.copy(companionScreen = v) } }
        Text(
            "While you browse, the other screen shows the selected game's screenshots, achievements and details, or the system's info and BIOS.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
        )
        Spacer(Modifier.height(12.dp))
        Text("PLAY GAMES ON", fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim, modifier = Modifier.padding(bottom = 6.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(false to "Main screen", true to "Second screen").forEachIndexed { i, (v, label) ->
                SegmentedButton(
                    selected = settings.playOnSecondScreen == v, enabled = second != null || !v,
                    onClick = { onUpdate { it.copy(playOnSecondScreen = v) } },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label, fontFamily = LabelFont, fontSize = 11.sp) }
            }
        }
        Text("Applies to the built-in emulator, RetroArch and other emulator apps.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
            modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp))
        Toggle("DS & 3DS: use both screens", settings.dsDualScreen, enabled = second != null) { v -> onUpdate { it.copy(dsDualScreen = v) } }
        Text(
            "Top screen on the screen the game runs on, touch screen on the other one (built-in emulator).",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
        )
        Toggle("Swap the top and bottom screens", settings.dsSwapScreens, enabled = second != null && settings.dsDualScreen) { v -> onUpdate { it.copy(dsSwapScreens = v) } }
        Spacer(Modifier.height(6.dp))
        Text(
            "Applies to DS and 3DS games in the built-in emulator. If you set 3DS to open in another app (e.g. Azahar), that app's own dual-screen settings apply.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
        )
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, enabled: Boolean, on: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (enabled) Retro.Ink else Retro.InkDim, modifier = Modifier.weight(1f))
        Switch(value && enabled, on, enabled = enabled, colors = SwitchDefaults.colors(checkedTrackColor = Retro.Mint))
    }
}
