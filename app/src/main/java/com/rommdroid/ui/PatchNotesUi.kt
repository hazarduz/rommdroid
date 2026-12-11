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

/** Every version's patch notes, newest first, each folded until tapped. */
@Composable
fun PatchNotesList(notes: List<PatchNote>, installed: String, openFirstForPreview: Boolean = false) {
    if (notes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        notes.forEach { n ->
            Collapsible("patch-${n.version}", "v${n.version}", level = 1, initiallyOpen = openFirstForPreview && n == notes.first(), color = if (n.version == installed) Retro.Mint else Retro.Ink,
                tag = if (n.version == installed) ({ PixelChip("Installed", Retro.Mint) }) else null) {
                PatchNoteText(n.text)
            }
        }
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
