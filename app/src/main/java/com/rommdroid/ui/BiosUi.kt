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
import androidx.compose.material.icons.filled.Memory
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
import com.rommdroid.data.BiosChoice
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Platform
import com.rommdroid.data.Platforms
import com.rommdroid.data.RommFirmware
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.Collapsible
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.screens.humanSize
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.Retro

/** A BIOS file already in RomMDroid's BIOS folder ([path] relative to it). */
data class LocalBios(val path: String, val size: Long) {
    val name: String get() = path.substringAfterLast('/')
}

/** Which system a BIOS file that didn't come from RomM is for, judged by its name and size. */
fun guessBiosSystem(file: LocalBios): String {
    val n = file.name.lowercase()
    if (file.path.startsWith("citra/")) return Platforms.byId("3ds")?.name ?: "Nintendo 3DS"
    if (n in setOf("bios7.bin", "bios9.bin", "firmware.bin") || n.startsWith("dsi_")) return Platforms.byId("nds")?.name ?: "Nintendo DS"
    BiosChoice.rules.forEach { (id, rule) ->
        if (file.size in rule.sizes && (rule.pattern.matches(file.name) || rule.names.any { it.equals(file.name, true) })) return Platforms.byId(id)?.name ?: id
    }
    return "Other files"
}

/**
 * Settings → BIOS files. Everything starts folded:
 *  Downloaded → system → files on this device (from RomM or imported)
 *  Available on RomM → system → files you can still download
 */
@Composable
fun BiosFilesSection(
    lib: LibraryState,
    settings: SettingsState,
    local: List<LocalBios>,
    platformOf: (RommFirmware) -> Platform?,
    isInstalled: (RommFirmware) -> Boolean,
    onDownload: (List<RommFirmware>) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    openForPreview: Boolean = false,
) {
    @Suppress("UNUSED_EXPRESSION") lib.biosVersion // recheck what's installed when files change
    val romm = settings.rommConfigured
    val installed = lib.firmware.filter { isInstalled(it) }
    val available = lib.firmware.filter { !isInstalled(it) }
    val fromRomm = installed.map { it.fileName.lowercase() }.toSet()
    val imported = local.filter { it.name.lowercase() !in fromRomm }
    fun systemOf(fw: RommFirmware) = platformOf(fw)?.name ?: "Other files"

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Most systems run without a BIOS. Some (PlayStation, Mega-CD, DS) work better or need one. Files from your RomM server or imported here go where the built-in emulator looks.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
        if (romm) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Download a system's BIOS from RomM automatically before playing", style = MaterialTheme.typography.bodyMedium, color = Retro.Ink, modifier = Modifier.weight(1f))
            Switch(settings.autoBios, { v -> onUpdate { it.copy(autoBios = v) } }, colors = SwitchDefaults.colors(checkedTrackColor = Retro.Violet))
        }

        // ---- Downloaded ----
        val downloadedGroups = (installed.map { systemOf(it) to Row(it.fileName, it.sizeBytes, it.verified, false) } +
            imported.map { guessBiosSystem(it) to Row(it.path, it.size, false, true) })
            .groupBy({ it.first }, { it.second }).toSortedMap(String.CASE_INSENSITIVE_ORDER)
        Collapsible("bios-downloaded", "Downloaded", initiallyOpen = openForPreview, trailing = files(downloadedGroups.values.sumOf { it.size }), color = Retro.Mint) {
            if (downloadedGroups.isEmpty()) Hint("No BIOS files on this device yet.")
            downloadedGroups.forEach { (system, rows) ->
                Collapsible("bios-dl-$system", system, initiallyOpen = openForPreview, trailing = rows.size.toString(), level = 1) {
                    rows.sortedBy { it.name.lowercase() }.forEach { r ->
                        FileRow(r.name, r.size, r.verified, if (r.imported) "IMPORTED" else null) {
                            Icon(Icons.Filled.CheckCircle, "On this device", tint = Retro.Mint, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // ---- Available on RomM ----
        if (romm) {
            val groups = available.groupBy { systemOf(it) }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
            Collapsible("bios-available", "Available on RomM", initiallyOpen = openForPreview, trailing = files(available.size), color = Retro.Violet) {
                when {
                    lib.firmware.isEmpty() -> Hint("No BIOS files on your RomM server yet. Upload them in RomM (a system's page → Firmware) and they'll show up here.")
                    available.isEmpty() -> Hint("You have every BIOS file from your RomM server.")
                }
                groups.forEach { (system, files) ->
                    Collapsible("bios-av-$system", system, initiallyOpen = openForPreview && system == groups.firstKey(), trailing = files.size.toString(), level = 1) {
                        files.sortedBy { it.fileName.lowercase() }.forEach { fw ->
                            FileRow(fw.fileName, fw.sizeBytes, fw.verified, null) {
                                if (fw.id in lib.biosBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Retro.Violet)
                                else IconButton(onClick = { onDownload(listOf(fw)) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Download, "Download ${fw.fileName}", tint = Retro.Violet) }
                            }
                        }
                        if (files.size > 1) PixelButton("Download all ${files.size}", { onDownload(files) }, Modifier.fillMaxWidth().padding(top = 4.dp),
                            color = Retro.PanelHi, icon = Icons.Filled.CloudDownload, height = 40.dp, enabled = lib.biosBusy.isEmpty())
                    }
                }
                if (available.isNotEmpty()) PixelButton("Download everything (${available.size})", { onDownload(available) }, Modifier.fillMaxWidth().padding(top = 6.dp),
                    color = Retro.Violet, icon = Icons.Filled.CloudDownload, height = 44.dp, enabled = lib.biosBusy.isEmpty())
            }
        }

        lib.biosMessage?.let { PixelChip(it, Retro.Amber) }
        PixelButton("Import BIOS", onImport, Modifier.fillMaxWidth(), color = Retro.PanelHi, icon = Icons.Filled.Memory, height = 44.dp)
        PixelButton("Save to Downloads", onExport, Modifier.fillMaxWidth(), color = Retro.PanelHi, icon = Icons.Filled.SaveAlt, height = 44.dp)
        Hint("RetroArch and other emulator apps keep their own BIOS folders: “Save to Downloads” copies the files to Download/RomMDroid/BIOS so you can pick them there.")
    }
}

private fun files(n: Int) = if (n == 1) "1 file" else "$n files"

private data class Row(val name: String, val size: Long, val verified: Boolean, val imported: Boolean)

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, modifier = Modifier.padding(vertical = 4.dp))

@Composable
private fun FileRow(name: String, size: Long, verified: Boolean, tag: String?, action: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(start = 24.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodySmall, color = Retro.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (size > 0) Text(humanSize(size), fontFamily = LabelFont, fontSize = 10.sp, color = Retro.InkDim)
                if (verified) Text("VERIFIED", fontFamily = LabelFont, fontSize = 10.sp, color = Retro.Mint)
                tag?.let { Text(it, fontFamily = LabelFont, fontSize = 10.sp, color = Retro.Amber) }
            }
        }
        action()
    }
    Spacer(Modifier.height(1.dp))
}
