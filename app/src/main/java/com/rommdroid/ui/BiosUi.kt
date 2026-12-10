package com.rommdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Platform
import com.rommdroid.data.RommFirmware
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.screens.humanSize
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.Retro

/** "From your RomM server" part of the BIOS settings. */
@Composable
fun RommBiosSection(
    lib: LibraryState,
    settings: SettingsState,
    platformOf: (RommFirmware) -> Platform?,
    isInstalled: (RommFirmware) -> Boolean,
    onDownload: (List<RommFirmware>) -> Unit,
    onExport: () -> Unit,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
) {
    @Suppress("UNUSED_EXPRESSION") lib.biosVersion // recheck what's installed when files change
    Column {
        Text("FROM YOUR ROMM SERVER", fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim)
        Spacer(Modifier.height(6.dp))
        if (lib.firmware.isEmpty()) {
            Text("No BIOS files on your RomM server yet. Upload them in RomM (a system's page → Firmware) and they'll show up here.",
                style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
            return@Column
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Download a system's BIOS automatically before playing", style = MaterialTheme.typography.bodyMedium, color = Retro.Ink, modifier = Modifier.weight(1f))
            Switch(settings.autoBios, { v -> onUpdate { it.copy(autoBios = v) } }, colors = SwitchDefaults.colors(checkedTrackColor = Retro.Violet))
        }
        Spacer(Modifier.height(6.dp))
        lib.firmware.groupBy { platformOf(it)?.name ?: "Other" }.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (system, files) ->
            Text(system.uppercase(), fontFamily = LabelFont, fontSize = 11.sp, color = Retro.Violet, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            files.sortedBy { it.fileName.lowercase() }.forEach { fw ->
                val installed = isInstalled(fw)
                val busy = fw.id in lib.biosBusy
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(fw.fileName, style = MaterialTheme.typography.bodySmall, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (fw.sizeBytes > 0) Text(humanSize(fw.sizeBytes), fontFamily = LabelFont, fontSize = 10.sp, color = Retro.InkDim)
                            if (fw.verified) Text("VERIFIED", fontFamily = LabelFont, fontSize = 10.sp, color = Retro.Mint)
                        }
                    }
                    when {
                        busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Retro.Violet)
                        installed -> Icon(Icons.Filled.CheckCircle, "Installed", tint = Retro.Mint, modifier = Modifier.size(22.dp))
                        else -> IconButton(onClick = { onDownload(listOf(fw)) }) { Icon(Icons.Filled.Download, "Download ${fw.fileName}", tint = Retro.Violet) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        lib.biosMessage?.let { PixelChip(it, Retro.Amber); Spacer(Modifier.height(8.dp)) }
        val missing = lib.firmware.filter { !isInstalled(it) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton(if (missing.isEmpty()) "All installed" else "Download all (${missing.size})", { onDownload(missing) },
                Modifier.fillMaxWidth(), color = Retro.Violet, icon = Icons.Filled.CloudDownload, height = 44.dp, enabled = missing.isNotEmpty() && lib.biosBusy.isEmpty())
            PixelButton("Save to Downloads", onExport, Modifier.fillMaxWidth(), color = Retro.PanelHi, icon = Icons.Filled.SaveAlt, height = 44.dp)
        }
        Text("RetroArch and other emulator apps keep their own BIOS folders: \"Save to Downloads\" copies the files to Download/RomMDroid/BIOS so you can pick them there.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, modifier = Modifier.padding(top = 6.dp))
    }
}
