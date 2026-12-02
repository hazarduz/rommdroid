package com.rommdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rommdroid.ui.components.PixelButton
import com.rommdroid.ui.components.PixelChip
import com.rommdroid.ui.screens.humanSize
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro
import com.rommdroid.update.AppRelease
import com.rommdroid.update.UpdateState
import java.text.DateFormat
import java.util.Date

private fun UpdateState.release(): AppRelease? = when (this) {
    is UpdateState.Available -> release
    is UpdateState.Downloading -> release
    is UpdateState.Installing -> release
    is UpdateState.NeedsPermission -> release
    is UpdateState.Failed -> release
    else -> null
}

/** Home-screen banner; shows only while there is something to do. */
@Composable
fun UpdateBanner(state: UpdateState, dismissedVersion: String?, onInstall: (AppRelease) -> Unit, onAllow: () -> Unit, onDismiss: (AppRelease) -> Unit) {
    val release = state.release() ?: return
    if (state is UpdateState.Available && release.version == dismissedVersion) return
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF173A35), Color(0xFF151724))))
            .border(2.dp, Retro.Mint.copy(alpha = 0.7f), shape).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, null, tint = Retro.Mint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("UPDATE ${release.version}", fontFamily = PixelFont, fontSize = 11.sp, color = Color.White)
                Text(
                    when (state) {
                        is UpdateState.Downloading -> "Downloading ${(state.progress * 100).toInt()}%"
                        is UpdateState.Installing -> "Installing… confirm if Android asks"
                        is UpdateState.NeedsPermission -> "Allow RomMDroid to install updates, then come back"
                        is UpdateState.Failed -> state.message
                        else -> "A new version of RomMDroid is ready" + (if (release.sizeBytes > 0) " (${humanSize(release.sizeBytes)})" else "")
                    },
                    style = MaterialTheme.typography.bodySmall, color = if (state is UpdateState.Failed) Retro.Pink else Retro.InkDim,
                )
            }
            if (state is UpdateState.Available) {
                IconButton(onClick = { onDismiss(release) }) { Icon(Icons.Filled.Close, "Not now", tint = Retro.InkDim) }
            }
        }
        if (state is UpdateState.Downloading) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(progress = { state.progress }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = Retro.Mint)
        }
        when (state) {
            is UpdateState.Available, is UpdateState.Failed -> {
                Spacer(Modifier.height(10.dp))
                PixelButton(if (state is UpdateState.Failed) "Try again" else "Update now", { onInstall(release) }, color = Color(0xFF0F7A66), height = 44.dp)
            }
            is UpdateState.NeedsPermission -> {
                Spacer(Modifier.height(10.dp))
                PixelButton("Allow installs", onAllow, color = Retro.Violet, height = 44.dp)
            }
            else -> {}
        }
    }
}

/** Settings section: version, automatic checks, check now, release notes. */
@Composable
fun UpdateSettings(
    state: UpdateState,
    currentVersion: String,
    repo: String,
    autoCheck: Boolean,
    onAutoCheck: (Boolean) -> Unit,
    onCheck: () -> Unit,
    onInstall: (AppRelease) -> Unit,
    onAllow: () -> Unit,
) {
    Column {
        Text("Installed version $currentVersion. New versions are published as releases of github.com/$repo and installed from inside the app.",
            style = MaterialTheme.typography.bodySmall, color = Retro.InkDim)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Check for updates automatically", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(autoCheck, onAutoCheck, colors = SwitchDefaults.colors(checkedTrackColor = Retro.Mint))
        }
        Spacer(Modifier.height(6.dp))
        val (label, color) = when (state) {
            UpdateState.Idle -> "Not checked yet" to Retro.InkDim
            UpdateState.Checking -> "Checking…" to Retro.Amber
            is UpdateState.UpToDate -> "Up to date · checked ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(state.checkedAt))}" to Retro.Mint
            is UpdateState.Available -> "Version ${state.release.version} available" to Retro.Amber
            is UpdateState.Downloading -> "Downloading ${state.release.version}: ${(state.progress * 100).toInt()}%" to Retro.Amber
            is UpdateState.Installing -> "Installing ${state.release.version}…" to Retro.Amber
            is UpdateState.NeedsPermission -> "Needs permission to install" to Retro.Pink
            is UpdateState.Failed -> state.message to Retro.Pink
        }
        PixelChip(label, color)
        if (state is UpdateState.Downloading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { state.progress }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = Retro.Mint)
        }
        val release = state.release()
        if (release != null && release.notes.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("WHAT'S NEW IN ${release.version}", fontFamily = LabelFont, fontSize = 11.sp, color = Retro.InkDim)
            Text(release.notes, style = MaterialTheme.typography.bodySmall, color = Retro.Ink,
                modifier = Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState()).padding(top = 4.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton("Check now", onCheck, Modifier.weight(1f), color = Retro.PanelHi, height = 44.dp,
                enabled = state !is UpdateState.Checking && state !is UpdateState.Downloading && state !is UpdateState.Installing)
            when {
                state is UpdateState.NeedsPermission -> PixelButton("Allow installs", onAllow, Modifier.weight(1f), color = Retro.Violet, height = 44.dp)
                release != null && (state is UpdateState.Available || state is UpdateState.Failed) ->
                    PixelButton("Install ${release.version}", { onInstall(release) }, Modifier.weight(1f), color = Color(0xFF0F7A66), height = 44.dp)
            }
        }
    }
}
