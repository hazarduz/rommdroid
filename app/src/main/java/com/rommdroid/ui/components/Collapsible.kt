package com.rommdroid.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.Retro

/**
 * A row that folds its content away; tap (or press A on a controller) to open or close it.
 * Closed by default unless [initiallyOpen]. [key] keeps its state while the screen is open.
 */
@Composable
fun Collapsible(
    key: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    color: Color = Retro.Ink,
    level: Int = 0,
    initiallyOpen: Boolean = false,
    tag: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable(key) { mutableStateOf(initiallyOpen) }
    val indent: Dp = (level * 12).dp
    Column(modifier.fillMaxWidth().padding(start = indent)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(if (level == 0) Retro.PanelHi.copy(alpha = 0.55f) else Color.Transparent)
                .then(if (level == 0) Modifier.border(1.dp, Retro.Line, RoundedCornerShape(8.dp)) else Modifier)
                .retroClickable(RoundedCornerShape(8.dp)) { open = !open }
                .padding(horizontal = 10.dp, vertical = if (level == 0) 10.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (open) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight, if (open) "Collapse" else "Expand",
                tint = Retro.InkDim, modifier = Modifier.size(20.dp))
            Text(title, fontFamily = LabelFont, fontSize = if (level == 0) 13.sp else 12.sp, color = color,
                modifier = Modifier.weight(1f).padding(start = 6.dp))
            tag?.invoke()
            trailing?.let { Text(it, fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim, modifier = Modifier.padding(start = 8.dp)) }
        }
        AnimatedVisibility(open) {
            Column(Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp, bottom = 6.dp)) { content() }
        }
    }
}
