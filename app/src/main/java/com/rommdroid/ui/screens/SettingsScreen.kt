package com.rommdroid.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.BuildConfig
import com.rommdroid.data.ConnectionState
import com.rommdroid.data.CoreManager
import com.rommdroid.data.FaceLayout
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Platforms
import com.rommdroid.data.SettingsState
import com.rommdroid.data.ShaderChoice
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: SettingsState,
    lib: LibraryState,
    cores: Map<String, CoreManager.CoreState>,
    coreAbi: String,
    biosFiles: List<String>,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onTestRomm: suspend (String, String, String) -> Result<String?>,
    onAddFolder: () -> Unit,
    onImportBios: () -> Unit,
    onDownloadCore: (String) -> Unit,
    onDeleteCore: (String) -> Unit,
    onSyncNow: () -> Unit = {},
    onClearArtwork: () -> Unit = {},
    updates: (@Composable () -> Unit)? = null,
    retroAchievements: (@Composable () -> Unit)? = null,
    retroArch: (@Composable () -> Unit)? = null,
    screens: (@Composable () -> Unit)? = null,
    homeLayout: (@Composable () -> Unit)? = null,
    rommBios: (@Composable () -> Unit)? = null,
) {
    val connection = lib.connection
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("SETTINGS", fontFamily = PixelFont, fontSize = 18.sp, color = Retro.Ink, modifier = Modifier.padding(vertical = 8.dp)) }
        item { Card("RomM server", Retro.Mint) { RommForm(settings, connection, onUpdate, onTestRomm) } }
        if (homeLayout != null) item { Card("Home screen", Retro.Pink) { homeLayout() } }
        if (settings.rommConfigured) item {
            Card("Artwork & info from RomM", Retro.Violet) {
                Text("Cover art, descriptions, release year, genres, developer and screenshots come from your RomM library and are refreshed every time RomMDroid syncs.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
                Spacer(Modifier.height(8.dp))
                Toggle("Download artwork & info automatically", settings.rommMetadata) { v -> onUpdate { it.copy(rommMetadata = v) } }
                Toggle("Match games on this device with RomM", settings.matchLocal) { v -> onUpdate { it.copy(matchLocal = v) } }
                Toggle("Only download on Wi-Fi", settings.wifiOnlyDownloads) { v -> onUpdate { it.copy(wifiOnlyDownloads = v) } }
                Spacer(Modifier.height(8.dp))
                val status = when {
                    lib.artworkTotal > 0 -> "Saving artwork ${lib.artworkDone} / ${lib.artworkTotal}"
                    lib.syncing -> "Syncing with RomM…"
                    else -> "${lib.artworkSaved} covers saved on this device" +
                        (if (settings.matchLocal && lib.local.isNotEmpty()) " · ${lib.matchedLocal} of ${lib.local.size} device games matched" else "")
                }
                PixelChip(status, if (lib.artworkTotal > 0 || lib.syncing) Retro.Amber else Retro.Mint)
                if (lib.artworkTotal > 0) {
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { lib.artworkDone.toFloat() / lib.artworkTotal }, color = Retro.Violet,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelButton("Sync now", onSyncNow, Modifier.weight(1f), color = Retro.PanelHi, height = 44.dp, enabled = !lib.syncing)
                    PixelButton("Re-download", onClearArtwork, Modifier.weight(1f), color = Retro.PanelHi, height = 44.dp, enabled = lib.artworkTotal == 0)
                }
            }
        }
        item {
            Card("ROM folders on this device", Retro.Amber) {
                if (settings.romFolders.isEmpty()) Text("No folders yet. Point RomMDroid at the folder(s) holding your games; sub-folders named after a system (gba, psx, megadrive…) are recognised.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
                settings.romFolders.forEach { f ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Folder, null, tint = Retro.Amber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(prettyTree(f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onUpdate { s -> s.copy(romFolders = s.romFolders - f) } }) { Icon(Icons.Filled.Close, "Remove", tint = Retro.InkDim) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                PixelButton("Add folder", onAddFolder, color = Retro.PanelHi, icon = Icons.Filled.CreateNewFolder, height = 44.dp)
            }
        }
        item {
            Card("Touch controls", Retro.Pink) {
                Label("Auto-hide after no touches")
                val opts = listOf(0, 5, 10, 15, 30)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    opts.forEachIndexed { i, v ->
                        SegmentedButton(
                            selected = settings.autoHideSeconds == v, onClick = { onUpdate { it.copy(autoHideSeconds = v) } },
                            shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                        ) { Text(if (v == 0) "Never" else "${v}s", fontFamily = LabelFont, fontSize = 11.sp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Label("Opacity ${(settings.controlsOpacity * 100).toInt()}%")
                Slider(settings.controlsOpacity, { v -> onUpdate { it.copy(controlsOpacity = v) } }, valueRange = 0.2f..1f, colors = sliderColors())
                Label("Size ${(settings.controlsScale * 100).toInt()}%")
                Slider(settings.controlsScale, { v -> onUpdate { it.copy(controlsScale = v) } }, valueRange = 0.7f..1.4f, colors = sliderColors())
                Toggle("Vibrate on press", settings.haptics) { v -> onUpdate { it.copy(haptics = v) } }
                Toggle("Keep touch controls when a controller is in use", settings.showControlsWhenPadConnected) { v -> onUpdate { it.copy(showControlsWhenPadConnected = v) } }
            }
        }
        item {
            Card("Physical controller", Retro.Violet) {
                Text("Bluetooth and USB controllers work automatically. Press Select + Start (or the Home/Mode button) in-game for the menu.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
                Spacer(Modifier.height(10.dp))
                Label("Face buttons")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    FaceLayout.entries.forEachIndexed { i, f ->
                        SegmentedButton(settings.faceLayout == f, { onUpdate { it.copy(faceLayout = f) } }, SegmentedButtonDefaults.itemShape(i, FaceLayout.entries.size)) {
                            Text(if (f == FaceLayout.POSITIONAL) "By position" else "By label (A=A)", fontFamily = LabelFont, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        item {
            Card("Display", Retro.Amber) {
                Label("Screen filter")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ShaderChoice.entries.forEachIndexed { i, s ->
                        SegmentedButton(settings.shader == s, { onUpdate { it.copy(shader = s) } }, SegmentedButtonDefaults.itemShape(i, ShaderChoice.entries.size)) {
                            Text(s.label.substringBefore(' '), fontFamily = LabelFont, fontSize = 11.sp)
                        }
                    }
                }
                Toggle("Save state automatically when leaving a game", settings.autoSaveState) { v -> onUpdate { it.copy(autoSaveState = v) } }
            }
        }
        item {
            Card("Emulators", Retro.Mint) {
                Text("Cores are downloaded from the libretro buildbot on first play ($coreAbi). Switch a system to \"App\" to open its games in another emulator you have installed instead.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
                Spacer(Modifier.height(8.dp))
                Platforms.all.forEach { p ->
                    val core = p.core
                    val st = core?.let { cores[it] }
                    val builtIn = settings.useBuiltIn(p)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(Color(p.accent)))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (!builtIn) "External app" else when (st) {
                                    is CoreManager.CoreState.Ready -> "$core · ready"
                                    is CoreManager.CoreState.Downloading -> "$core · ${(st.progress * 100).toInt()}%"
                                    is CoreManager.CoreState.Error -> "$core · ${st.message}"
                                    else -> "$core · not downloaded"
                                },
                                fontFamily = LabelFont, fontSize = 10.sp, color = Retro.InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (builtIn && core != null) {
                            when (st) {
                                is CoreManager.CoreState.Downloading -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                is CoreManager.CoreState.Ready -> IconButton(onClick = { onDeleteCore(core) }) { Icon(Icons.Filled.Close, "Delete core", tint = Retro.InkDim) }
                                else -> IconButton(onClick = { onDownloadCore(core) }) { Icon(Icons.Filled.Download, "Download core", tint = Retro.Mint) }
                            }
                        }
                        Switch(
                            checked = builtIn, enabled = core != null,
                            onCheckedChange = { v -> onUpdate { it.copy(builtInOverrides = it.builtInOverrides + (p.id to v)) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = Retro.Mint),
                        )
                    }
                }
            }
        }
        item {
            Card("BIOS files", Retro.Violet) {
                Text("Optional for most systems. PlayStation: scph5501.bin. Mega-CD: bios_CD_U.bin / bios_CD_E.bin / bios_CD_J.bin. Nintendo DS (optional): bios7.bin, bios9.bin, firmware.bin.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
                Spacer(Modifier.height(8.dp))
                biosFiles.forEach { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Memory, null, tint = Retro.Violet, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(it, style = MaterialTheme.typography.bodySmall) } }
                Spacer(Modifier.height(8.dp))
                PixelButton("Import BIOS", onImportBios, color = Retro.PanelHi, icon = Icons.Filled.Memory, height = 44.dp)
                if (rommBios != null) { Spacer(Modifier.height(16.dp)); rommBios() }
            }
        }
        if (retroAchievements != null) item { Card("RetroAchievements", Retro.Amber) { retroAchievements() } }
        if (retroArch != null) item { Card("RetroArch", Retro.Violet) { retroArch() } }
        if (screens != null) item { Card("Screens", Retro.Mint) { screens() } }
        if (updates != null) item { Card("App updates", Retro.Mint) { updates() } }
        item {
            Card("About", Retro.InkDim) {
                Text("RomMDroid ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
                Text("Emulation by libretro cores via LibretroDroid. Games and BIOS files are not included.", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
            }
        }
    }
}

@Composable
fun RommForm(
    settings: SettingsState,
    connection: ConnectionState,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onTest: suspend (String, String, String) -> Result<String?>,
) {
    var url by remember(settings.rommUrl) { mutableStateOf(settings.rommUrl) }
    var user by remember(settings.rommUser) { mutableStateOf(settings.rommUser) }
    var pass by remember(settings.rommPassword) { mutableStateOf(settings.rommPassword) }
    var showPass by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column {
        val status = when (connection) {
            is ConnectionState.Connected -> "Connected as ${connection.user}" + (connection.version?.let { " · RomM $it" } ?: "") to Retro.Mint
            is ConnectionState.Failed -> connection.message to Retro.Pink
            ConnectionState.Checking -> "Connecting…" to Retro.Amber
            ConnectionState.NotConfigured -> "Not connected" to Retro.InkDim
        }
        PixelChip(status.first, status.second)
        Spacer(Modifier.height(10.dp))
        Field(url, { url = it }, "Server address", "https://romm.example.com", KeyboardType.Uri)
        Field(user, { user = it }, "Username", "", KeyboardType.Text)
        OutlinedTextField(
            pass, { pass = it }, label = { Text("Password") }, singleLine = true,
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { IconButton(onClick = { showPass = !showPass }) { Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null) } },
            colors = fieldColors(), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        result?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (it.startsWith("OK")) Retro.Mint else Retro.Pink, modifier = Modifier.padding(vertical = 6.dp)) }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton(if (testing) "Testing…" else "Test", {
                testing = true; result = null
                scope.launch {
                    val r = onTest(url, user, pass)
                    result = r.fold({ v -> "OK — reached RomM" + (v?.let { " $it" } ?: "") }, { e -> e.message ?: "Could not connect" })
                    testing = false
                }
            }, Modifier.weight(1f), color = Retro.PanelHi, height = 44.dp, enabled = !testing && url.isNotBlank())
            PixelButton("Save", { onUpdate { it.copy(rommUrl = url, rommUser = user, rommPassword = pass) } }, Modifier.weight(1f), color = Retro.Violet, height = 44.dp)
        }
        if (settings.rommConfigured) {
            Spacer(Modifier.height(8.dp))
            Text("Disconnect", fontFamily = LabelFont, color = Retro.Pink, modifier = Modifier.clickableText { onUpdate { it.copy(rommUrl = "", rommUser = "", rommPassword = "") } }.padding(6.dp))
        }
    }
}

@Composable
private fun Modifier.clickableText(onClick: () -> Unit): Modifier = this.retroClickable(RoundedCornerShape(6.dp)) { onClick() }

@Composable
private fun Field(v: String, on: (String) -> Unit, label: String, hint: String, type: KeyboardType) {
    OutlinedTextField(
        v, on, label = { Text(label) }, placeholder = { if (hint.isNotEmpty()) Text(hint) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type), colors = fieldColors(), shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Retro.Mint, unfocusedBorderColor = Retro.Line, focusedContainerColor = Retro.Night, unfocusedContainerColor = Retro.Night)

@Composable
private fun sliderColors() = SliderDefaults.colors(thumbColor = Retro.Pink, activeTrackColor = Retro.Pink, inactiveTrackColor = Retro.Line)

@Composable
private fun Label(t: String) = Text(t.uppercase(), fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim, modifier = Modifier.padding(bottom = 6.dp))

@Composable
private fun Toggle(label: String, value: Boolean, on: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(value, on, colors = SwitchDefaults.colors(checkedTrackColor = Retro.Pink))
    }
}

@Composable
fun Card(title: String, color: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.widthIn(max = 760.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Retro.Panel)
            .border(1.dp, Retro.Line, RoundedCornerShape(16.dp)).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color))
            Spacer(Modifier.width(8.dp))
            Text(title.uppercase(), fontFamily = PixelFont, fontSize = 10.sp, color = Retro.Ink)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

fun prettyTree(uri: String): String = runCatching {
    val id = Uri.decode(Uri.parse(uri).lastPathSegment ?: uri)
    val vol = id.substringBefore(':')
    val path = id.substringAfter(':')
    (if (vol == "primary") "Internal" else "SD $vol") + " / " + path
}.getOrDefault(uri)
