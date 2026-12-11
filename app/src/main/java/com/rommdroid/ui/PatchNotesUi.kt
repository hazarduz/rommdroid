package com.rommdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rommdroid.ui.components.Collapsible
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.theme.Retro
import com.rommdroid.update.PatchNote

/**
 * Patch notes, newest first: the latest version on its own, every older one folded away under
 * "Previous updates". Each version is itself folded until tapped.
 */
@Composable
fun PatchNotesList(notes: List<PatchNote>, installed: String, openFirstForPreview: Boolean = false, openPreviousForPreview: Boolean = false) {
    if (notes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        NoteRow(notes.first(), installed, openFirstForPreview)
        val older = notes.drop(1)
        if (older.isNotEmpty()) {
            Collapsible("patch-previous", "Previous updates", level = 1, trailing = older.size.toString(), color = Retro.InkDim, initiallyOpen = openPreviousForPreview) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    older.forEach { NoteRow(it, installed, false, level = 2) }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(n: PatchNote, installed: String, open: Boolean, level: Int = 1) {
    Collapsible("patch-${n.version}", "v${n.version}", level = level, initiallyOpen = open, color = if (n.version == installed) Retro.Mint else Retro.Ink,
        tag = if (n.version == installed) ({ PixelChip("Installed", Retro.Mint) }) else null) {
        PatchNoteText(n.text)
    }
}

/** The release-notes markdown: a lead paragraph, then "- " bullets (indented ones nest). */
@Composable
fun PatchNoteText(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        text.lines().filter { it.isNotBlank() }.forEach { raw ->
            val indent = raw.takeWhile { it == ' ' }.length / 2
            val line = raw.trim()
            val clean = line.removePrefix("- ").removePrefix("* ").replace("**", "").replace("`", "").trim()
            if (line.startsWith("- ") || line.startsWith("* ")) {
                Row(Modifier.padding(start = (indent * 14).dp)) {
                    Text("•", color = Retro.Mint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 6.dp))
                    Text(clean, color = Retro.Ink, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text(clean.trimStart('#', ' '), color = Retro.Ink, style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (line.startsWith("#")) FontWeight.Bold else null)
            }
        }
    }
}
