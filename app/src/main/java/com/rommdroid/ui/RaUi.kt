package com.rommdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.rommdroid.data.Game
import com.rommdroid.ra.RaAchievement
import com.rommdroid.ra.RaGame
import com.rommdroid.ra.RaGameState
import com.rommdroid.ra.RaProfile
import com.rommdroid.ra.RaProgress
import com.rommdroid.ra.RaState
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat

/** Signed-in RetroAchievements state for cards deep in the tree; empty when signed out. */
val LocalRa = staticCompositionLocalOf { RaState() }

private val Gold = Color(0xFFFFC145)
private fun fmt(n: Int) = NumberFormat.getIntegerInstance().format(n)

/** Small trophy chip on a game cover: "12/40", gold when mastered. */
@Composable
fun RaCoverChip(game: Game, modifier: Modifier = Modifier) {
    val p = LocalRa.current.takeIf { it.signedIn }?.progressFor(game) ?: return
    if (p.total <= 0 || p.best <= 0) return
    val color = if (p.isMastered) Gold else Color.White
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(Retro.Night.copy(alpha = 0.85f)).padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.EmojiEvents, null, tint = color, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text("${p.best}/${p.total}", fontFamily = LabelFont, fontSize = 10.sp, color = color)
    }
}

@Composable
private fun Avatar(url: String, size: Int) {
    AsyncImage(url, null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(10.dp)).background(Retro.PanelHi).border(2.dp, Gold, RoundedCornerShape(10.dp)))
}

/** Home-screen card: who you are on RetroAchievements and how far you've got. */
@Composable
fun RaProfileCard(state: RaState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val profile = state.profile ?: return
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape)
            .then(Modifier.background(Retro.Panel)).border(1.dp, Gold.copy(alpha = 0.6f), shape)
            .retroClickable(shape, Gold) { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(profile.avatarUrl, 48)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("RETROACHIEVEMENTS", fontFamily = LabelFont, fontSize = 10.sp, color = Gold)
            Text(profile.user, fontFamily = PixelFont, fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(
                "${fmt(profile.points)} pts" + (if (profile.softcorePoints > 0) " · ${fmt(profile.softcorePoints)} softcore" else "") +
                    " · ${state.started} games · ${state.mastered} mastered",
                style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.syncing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Gold)
    }
}

/** Settings section: sign in with username + Web API key, or show who is signed in. */
@Composable
fun RaSettings(state: RaState, onSignIn: suspend (String, String) -> Result<RaProfile>, onSignOut: () -> Unit, onSync: () -> Unit) {
    if (state.signedIn) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            state.profile?.let { Avatar(it.avatarUrl, 44); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(state.user, style = MaterialTheme.typography.titleMedium)
                Text(state.profile?.let { "${fmt(it.points)} points · ${state.started} games · ${state.mastered} mastered" } ?: "Signed in",
                    style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
            }
        }
        Spacer(Modifier.height(10.dp))
        val status = when {
            state.syncing -> "Syncing…" to Retro.Amber
            state.error != null -> state.error to Retro.Pink
            else -> "${state.hashedIds.size} device games identified by file" to Retro.Mint
        }
        PixelChip(status.first, status.second)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton("Sync now", onSync, Modifier.weight(1f), color = Retro.PanelHi, height = 44.dp, enabled = !state.syncing)
            PixelButton("Sign out", onSignOut, Modifier.weight(1f), color = Retro.PanelHi, height = 44.dp)
        }
        return
    }
    var user by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Gold, unfocusedBorderColor = Retro.Line, focusedContainerColor = Retro.Night, unfocusedContainerColor = Retro.Night)
    Text("See the achievements you've unlocked for every game. Use your username and your Web API key from retroachievements.org → Settings → Keys (not your password).",
        style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true, colors = colors, shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    OutlinedTextField(
        key, { key = it.trim() }, label = { Text("Web API key") }, singleLine = true, colors = colors, shape = RoundedCornerShape(10.dp),
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (show) "Hide key" else "Show key") } },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    )
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Retro.Pink, modifier = Modifier.padding(vertical = 6.dp)) }
    Spacer(Modifier.height(8.dp))
    PixelButton(if (busy) "Signing in…" else "Sign in", {
        busy = true; message = null
        scope.launch {
            onSignIn(user, key).onFailure { message = it.message ?: "Could not sign in" }
            busy = false
        }
    }, Modifier.fillMaxWidth(), color = Color(0xFF8A5A00), height = 46.dp, enabled = !busy && user.isNotBlank() && key.isNotBlank())
}

/** Achievements section on a game's page. */
@Composable
fun AchievementsSection(stateFlow: StateFlow<RaGameState>, onOpenSettings: () -> Unit) {
    val state by stateFlow.collectAsState()
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.EmojiEvents, null, tint = Gold, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("ACHIEVEMENTS", fontFamily = PixelFont, fontSize = 11.sp, color = Retro.Mint)
        }
        Spacer(Modifier.height(8.dp))
        when (val s = state) {
            RaGameState.NotSignedIn -> InfoBox("Sign in to RetroAchievements in Settings to see the achievements you've unlocked for this game.") {
                PixelButton("Open settings", onOpenSettings, color = Retro.PanelHi, height = 40.dp)
            }
            RaGameState.Unsupported -> InfoBox("RomMDroid can't identify this system's games for RetroAchievements from the file. If the game is in your RomM library, its RetroAchievements link comes from there.")
            RaGameState.NotFound -> InfoBox("This game isn't recognised by RetroAchievements. Only specific dumps (hashes) are supported; another version of the game may be.")
            RaGameState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Gold); Spacer(Modifier.width(8.dp))
                Text("Loading achievements…", style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
            }
            is RaGameState.Failed -> InfoBox(s.message)
            is RaGameState.Loaded -> GameAchievements(s.game)
        }
    }
}

@Composable
private fun InfoBox(text: String, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
        if (action != null) { Spacer(Modifier.height(10.dp)); action() }
    }
}

@Composable
fun GameAchievements(g: RaGame) {
    if (g.total == 0) { InfoBox("This game is on RetroAchievements but has no achievements yet."); return }
    val award = when (g.award) {
        "mastered" -> "MASTERED"; "completed" -> "COMPLETED"; "beaten-hardcore" -> "BEATEN (HARDCORE)"; "beaten-softcore" -> "BEATEN"; else -> null
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Retro.Panel).border(1.dp, Retro.Line, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${g.earned} of ${g.total} unlocked", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
            if (award != null) PixelChip(award, Gold, filled = true)
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { g.earned.toFloat() / g.total }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Gold, trackColor = Retro.Line)
        Spacer(Modifier.height(6.dp))
        Text("${fmt(g.earnedPoints)} / ${fmt(g.points)} points" + (if (g.earnedHardcore > 0) " · ${g.earnedHardcore} in hardcore" else "") + " · ${fmt(g.players)} players",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
    }
    Spacer(Modifier.height(10.dp))
    val sorted = g.achievements.filter { it.unlocked }.sortedByDescending { it.earnedHardcoreAt ?: it.earnedAt } +
        g.achievements.filter { !it.unlocked }.sortedBy { it.order }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { sorted.forEach { AchievementRow(it) } }
}

private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun AchievementRow(a: RaAchievement) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (a.unlocked) Retro.PanelHi else Retro.Panel)
            .border(1.dp, if (a.earnedHardcoreAt != null) Gold.copy(alpha = 0.7f) else Retro.Line, shape).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            AsyncImage(
                model = if (a.unlocked) a.badgeUrl else a.lockedBadgeUrl, contentDescription = null,
                colorFilter = if (a.unlocked) null else grey,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Retro.Night).alpha(if (a.unlocked) 1f else 0.6f),
            )
            if (!a.unlocked) Icon(Icons.Filled.Lock, "Locked", tint = Color.White, modifier = Modifier.align(Alignment.BottomEnd).size(16.dp).background(Retro.Night, CircleShape).padding(2.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.title, style = MaterialTheme.typography.bodyMedium, color = if (a.unlocked) Color.White else Retro.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(a.description, style = MaterialTheme.typography.bodySmall, color = Retro.InkDim, maxLines = 3, overflow = TextOverflow.Ellipsis)
            val earned = a.earnedHardcoreAt ?: a.earnedAt
            if (earned != null) {
                Spacer(Modifier.height(2.dp))
                Text((if (a.earnedHardcoreAt != null) "HARDCORE · " else "UNLOCKED · ") + earned.take(10), fontFamily = LabelFont, fontSize = 10.sp,
                    color = if (a.earnedHardcoreAt != null) Gold else Retro.Mint)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text("${a.points}", fontFamily = PixelFont, fontSize = 11.sp, color = if (a.unlocked) Gold else Retro.InkDim)
    }
}

