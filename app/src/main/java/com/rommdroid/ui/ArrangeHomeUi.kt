package com.rommdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.data.HomeSection
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

/** Settings section with the button to the arranger. */
@Composable
fun HomeLayoutSettings(settings: SettingsState, onArrange: () -> Unit) {
    Column {
        val shown = settings.homeLayout.filter { it !in settings.homeHiddenSections }
        Text("Choose what's on Home and in which order. Now: " + shown.joinToString(" · ") { it.title },
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
        Spacer(Modifier.height(10.dp))
        PixelButton("Arrange Home screen", onArrange, color = Retro.PanelHi, icon = Icons.Filled.ViewQuilt, height = 44.dp)
    }
}

/** Reorder (▲/▼, works with touch and controllers) and show/hide each Home section. */
@Composable
fun ArrangeHomeScreen(settings: SettingsState, onUpdate: ((SettingsState) -> SettingsState) -> Unit, onBack: () -> Unit) {
    val order = settings.homeLayout
    val hidden = settings.homeHiddenSections
    fun move(i: Int, by: Int) = onUpdate { s ->
        val list = s.homeLayout.toMutableList()
        val j = (i + by).coerceIn(0, list.lastIndex)
        if (j != i) { val x = list.removeAt(i); list.add(j, x) }
        s.copy(homeOrder = list.map { it.name })
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Column(Modifier.widthIn(max = 720.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Retro.Panel)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Retro.Ink)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("ARRANGE HOME", fontFamily = PixelFont, fontSize = 16.sp, color = Retro.Ink)
                }
                Spacer(Modifier.height(10.dp))
                Text("Use the arrows to move a section up or down, and the switch to show it on Home or remove it. " +
                    "On Home itself, tap a section's title to collapse or expand it, or use its ⋮ menu. Changes apply straight away.",
                    style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
                Spacer(Modifier.height(6.dp))
            }
        }
        itemsIndexed(order, key = { _, s -> s.name }) { i, section ->
            val shown = section !in hidden
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().clip(shape).background(Retro.Panel).border(1.dp, if (shown) Retro.Line else Retro.Line.copy(alpha = 0.4f), shape)
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    IconButton(onClick = { move(i, -1) }, enabled = i > 0, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.KeyboardArrowUp, "Move ${section.title} up", tint = if (i > 0) Retro.Mint else Retro.Line)
                    }
                    IconButton(onClick = { move(i, +1) }, enabled = i < order.lastIndex, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.KeyboardArrowDown, "Move ${section.title} down", tint = if (i < order.lastIndex) Retro.Mint else Retro.Line)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).alpha(if (shown) 1f else 0.5f)) {
                    Text("${i + 1}. ${section.title}", style = MaterialTheme.typography.bodyMedium, color = Retro.Ink)
                    Text(
                        when { !shown -> "Removed from Home"; section.name in settings.homeCollapsed -> "Collapsed · ${section.hint}"; else -> section.hint },
                        fontFamily = LabelFont, fontSize = 11.sp, color = if (!shown) Retro.Pink else Retro.InkDim,
                    )
                }
                Switch(
                    checked = shown,
                    onCheckedChange = { v -> onUpdate { s -> s.copy(homeHidden = if (v) s.homeHidden - section.name else s.homeHidden + section.name) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Retro.Mint),
                )
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            PixelButton("Reset to default", { onUpdate { it.copy(homeOrder = emptyList(), homeHidden = emptySet(), homeCollapsed = emptySet()) } },
                color = Retro.PanelHi, icon = Icons.Filled.Restore, height = 44.dp)
        }
    }
}


/**
 * Title bar of a Home section: tap the title to collapse or expand it; the ⋮ menu also moves the
 * section or removes it from Home (it can be brought back in Settings → Arrange Home screen).
 */
@Composable
fun HomeSectionHeader(
    title: String,
    collapsed: Boolean,
    onToggle: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onRemove: () -> Unit,
    marker: @Composable () -> Unit = { androidx.compose.foundation.layout.Box(Modifier.size(8.dp).background(Retro.Pink)) },
    action: (@Composable () -> Unit)? = null,
) {
    var menu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val rotation by androidx.compose.animation.core.animateFloatAsState(if (collapsed) -90f else 0f, label = "chevron")
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).retroClickable(RoundedCornerShape(8.dp)) { onToggle() }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            marker()
            Spacer(Modifier.width(10.dp))
            Text(title.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 12.sp), color = Retro.Ink)
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Filled.KeyboardArrowDown, if (collapsed) "Expand $title" else "Collapse $title", tint = Retro.InkDim,
                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rotation },
            )
        }
        if (!collapsed) action?.invoke()
        androidx.compose.foundation.layout.Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.MoreVert, "$title options", tint = Retro.InkDim)
            }
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Retro.PanelHi) {
                androidx.compose.material3.DropdownMenuItem(text = { Text(if (collapsed) "Expand" else "Collapse") }, onClick = { menu = false; onToggle() })
                if (onMoveUp != null) androidx.compose.material3.DropdownMenuItem(text = { Text("Move up") }, onClick = { menu = false; onMoveUp() })
                if (onMoveDown != null) androidx.compose.material3.DropdownMenuItem(text = { Text("Move down") }, onClick = { menu = false; onMoveDown() })
                androidx.compose.material3.DropdownMenuItem(text = { Text("Remove from Home", color = Retro.Pink) }, onClick = { menu = false; onRemove() })
            }
        }
    }
}
