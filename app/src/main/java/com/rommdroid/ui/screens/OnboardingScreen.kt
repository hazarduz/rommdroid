package com.rommdroid.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.ConnectionState
import com.rommdroid.data.Platforms
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PlatformArt
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

@Composable
fun OnboardingScreen(
    settings: SettingsState,
    connection: ConnectionState,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onTestRomm: suspend (String, String, String) -> Result<String?>,
    onAddFolder: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Logo()
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("gb", "md", "nds", "psx").mapNotNull { Platforms.byId(it) }.forEach { PlatformArt(it, Modifier.size(64.dp)) }
        }
        Spacer(Modifier.height(20.dp))
        Text("YOUR RETRO SHELF", fontFamily = PixelFont, fontSize = 14.sp, color = Retro.Amber)
        Spacer(Modifier.height(10.dp))
        Text(
            "Play games stored on this device and stream your collection from a RomM server. Touch controls fade away after 10 seconds, and any Bluetooth or USB controller just works.",
            style = MaterialTheme.typography.bodyMedium, color = Retro.InkDim, modifier = Modifier.widthIn(max = 520.dp),
        )
        Spacer(Modifier.height(24.dp))
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card("1 · Games on this device", Retro.Amber) {
                Text(
                    if (settings.romFolders.isEmpty()) "Pick the folder that holds your ROMs." else "${settings.romFolders.size} folder(s) added: ${settings.romFolders.joinToString { prettyTree(it) }}",
                    style = MaterialTheme.typography.bodySmall, color = Retro.InkDim,
                )
                Spacer(Modifier.height(10.dp))
                PixelButton("Add ROM folder", onAddFolder, color = Retro.PanelHi, icon = Icons.Filled.CreateNewFolder, height = 44.dp)
            }
            Card("2 · RomM server (optional)", Retro.Mint) { RommForm(settings, connection, onUpdate, onTestRomm) }
            PixelButton("Start", { onUpdate { it.copy(onboarded = true) }; onDone() }, Modifier.fillMaxWidth(), color = Retro.Pink, icon = Icons.Filled.PlayArrow)
            Text("You can change all of this later in Settings.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.height(32.dp))
    }
}
