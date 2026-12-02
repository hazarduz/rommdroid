package com.rommdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rommdroid.ui.components.GameCover
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

@Composable
fun LaunchDialog(state: LaunchState, onDismiss: () -> Unit) {
    if (state is LaunchState.Idle) return
    Dialog(onDismissRequest = { if (state is LaunchState.Failed || state is LaunchState.Confirm) onDismiss() }) { LaunchCard(state, onDismiss) }
}

@Composable
fun LaunchCard(state: LaunchState, onDismiss: () -> Unit) {
        val game = when (state) { is LaunchState.Working -> state.game; is LaunchState.Failed -> state.game; is LaunchState.Confirm -> state.game; else -> return }
        val accent = game.platform?.let { Color(it.accent) } ?: Retro.Violet
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Retro.Panel)
                .border(2.dp, accent, RoundedCornerShape(18.dp)).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GameCover(game, Modifier.width(110.dp).height(140.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.height(14.dp))
            Text(game.title, fontFamily = PixelFont, fontSize = 11.sp, lineHeight = 16.sp, color = Color.White, maxLines = 2)
            Spacer(Modifier.height(14.dp))
            when (state) {
                is LaunchState.Working -> {
                    Text(state.step.uppercase() + (state.progress?.let { " ${(it * 100).toInt()}%" } ?: "…"), fontFamily = LabelFont, color = accent)
                    Spacer(Modifier.height(10.dp))
                    if (state.progress != null) LinearProgressIndicator(progress = { state.progress }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = accent)
                    else LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = accent)
                }
                is LaunchState.Failed -> {
                    Text("GAME OVER", fontFamily = PixelFont, fontSize = 12.sp, color = Retro.Pink)
                    Spacer(Modifier.height(8.dp))
                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = Retro.Ink)
                    Spacer(Modifier.height(14.dp))
                    PixelButton("OK", onDismiss, Modifier.fillMaxWidth(), height = 44.dp)
                }
                is LaunchState.Confirm -> {
                    Text(state.title.uppercase(), fontFamily = PixelFont, fontSize = 12.sp, color = accent)
                    Spacer(Modifier.height(8.dp))
                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = Retro.Ink)
                    Spacer(Modifier.height(14.dp))
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        PixelButton("Cancel", onDismiss, Modifier.weight(1f), color = Retro.PanelHi, height = 44.dp)
                        PixelButton(state.confirmLabel, state.confirm, Modifier.weight(1f), color = Retro.Violet, height = 44.dp)
                    }
                }
                else -> {}
            }
        }
    }
