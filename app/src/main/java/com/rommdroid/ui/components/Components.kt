package com.rommdroid.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.MediaStyle
import com.rommdroid.data.Platform
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.Retro

/** Faint dot-matrix grid behind screens. */
fun Modifier.retroBackdrop(): Modifier = this
    .background(Retro.Night)
    .drawBehind {
        val step = 18.dp.toPx()
        val dot = Color.White.copy(alpha = 0.035f)
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) { drawRect(dot, Offset(x, y), Size(2f, 2f)); x += step }
            y += step
        }
        drawRect(Brush.verticalGradient(listOf(Retro.Violet.copy(alpha = 0.10f), Color.Transparent), endY = size.height * 0.5f))
    }

/** Clickable with a chunky focus ring, so the UI works with a D-pad, TV remote or controller. */
@Composable
fun Modifier.retroClickable(shape: Shape = RoundedCornerShape(14.dp), focusColor: Color = Retro.Mint, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "focusScale")
    return this
        .scale(scale)
        .then(if (focused) Modifier.border(3.dp, focusColor, shape) else Modifier)
        .clip(shape)
        .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
}

@Composable
fun PixelChip(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (filled) color else color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (filled) Retro.Night else color, maxLines = 1)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(Retro.Pink))
        Spacer(Modifier.width(10.dp))
        Text(title.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 12.sp), color = Retro.Ink, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

/** Big chunky button with a hard pixel drop-shadow. */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Retro.Violet,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .height(height)
            .drawBehind {
                drawRoundRect(Color.Black.copy(alpha = 0.5f), topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(10.dp.toPx()))
            }
            .retroClickable(shape, Color.White) { if (enabled) onClick() }
            .background(if (enabled) color else Retro.Line)
            .border(2.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text.uppercase(), fontFamily = PixelFont, fontSize = 11.sp, color = Color.White, maxLines = 1)
    }
}

/** Where saved RomM artwork lives; null in previews and tests. */
val LocalArtwork = androidx.compose.runtime.staticCompositionLocalOf<com.rommdroid.data.ArtworkCache?> { null }

/** The saved copy of an image when there is one, else its URL. */
@Composable
fun artworkModel(url: String?): Any? {
    val cache = LocalArtwork.current
    return url?.let { cache?.local(it) ?: it }
}

/** Game cover: real artwork when available, otherwise generated media art for the platform. */
@Composable
fun GameCover(game: Game, modifier: Modifier = Modifier) {
    val platform = game.platform
    Box(modifier) {
        if (game.coverUrl != null) {
            SubcomposeAsyncImage(
                model = artworkModel(game.coverUrl),
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { if (platform != null) GeneratedCover(game.title, platform, Modifier.fillMaxSize()) },
                error = { if (platform != null) GeneratedCover(game.title, platform, Modifier.fillMaxSize()) },
            )
        } else if (platform != null) {
            GeneratedCover(game.title, platform, Modifier.fillMaxSize())
        }
    }
}

/** Original cartridge / disc style artwork built from the platform palette. */
@Composable
fun GeneratedCover(title: String, platform: Platform, modifier: Modifier = Modifier) {
    val primary = Color(platform.primary)
    val secondary = Color(platform.secondary)
    val accent = Color(platform.accent)
    val seed = title.hashCode()
    val hue = (((seed % 360) + 360) % 360).toFloat()
    val labelColor = Color.hsv(hue, 0.55f, 0.85f)
    Box(modifier.background(Brush.verticalGradient(listOf(secondary, primary)))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            when (platform.media) {
                MediaStyle.DISC -> {
                    drawRect(Color.Black.copy(alpha = 0.25f), Offset(0f, 0f), Size(w * 0.08f, h))
                    val c = Offset(w * 0.56f, h * 0.42f); val r = w * 0.36f
                    drawCircle(Brush.sweepGradient(listOf(Color(0xFFDADADA), labelColor, Color(0xFFBFE9FF), Color(0xFFDADADA)), c), r, c)
                    drawCircle(secondary, r * 0.28f, c)
                    drawCircle(Color.Black.copy(alpha = 0.4f), r * 0.1f, c)
                    drawCircle(Color.White.copy(alpha = 0.3f), r, c, style = Stroke(2f))
                }
                MediaStyle.CARD_DS -> {
                    val cw = w * 0.7f; val ch = cw * 1.05f
                    val o = Offset((w - cw) / 2, h * 0.08f)
                    drawRoundRect(Color(0xFF2A2C33), o, Size(cw, ch), CornerRadius(w * 0.04f))
                    drawRect(labelColor, o + Offset(cw * 0.08f, ch * 0.12f), Size(cw * 0.84f, ch * 0.62f))
                    for (i in 0 until 6) drawRect(Color(0xFFD4AF37), o + Offset(cw * (0.12f + i * 0.13f), ch * 0.84f), Size(cw * 0.08f, ch * 0.1f))
                }
                else -> {
                    val cw = w * 0.76f
                    val ch = when (platform.media) { MediaStyle.CART_GBA -> cw * 0.62f; MediaStyle.CART_MD, MediaStyle.CART_NES -> cw * 1.0f; else -> cw * 1.12f }
                    val o = Offset((w - cw) / 2, h * 0.07f)
                    drawRoundRect(Color.Black.copy(alpha = 0.35f), o + Offset(6f, 8f), Size(cw, ch), CornerRadius(w * 0.03f))
                    drawRoundRect(Color(0xFF3A3A44).takeIf { platform.media != MediaStyle.CART_GB } ?: Color(0xFFBDBBB0), o, Size(cw, ch), CornerRadius(w * 0.03f))
                    // ridges
                    for (i in 0 until 4) drawRect(Color.Black.copy(alpha = 0.15f), o + Offset(cw * 0.1f + i * cw * 0.2f, ch * 0.03f), Size(cw * 0.12f, ch * 0.05f))
                    val lo = o + Offset(cw * 0.1f, ch * 0.16f)
                    drawRoundRect(labelColor, lo, Size(cw * 0.8f, ch * 0.66f), CornerRadius(w * 0.015f))
                    drawRect(accent, lo, Size(cw * 0.8f, ch * 0.1f))
                    // simple pixel "sprite"
                    val px = cw * 0.05f
                    val sprite = listOf("0110", "1111", "1011", "0110")
                    val so = lo + Offset(cw * 0.3f, ch * 0.24f)
                    sprite.forEachIndexed { y, row -> row.forEachIndexed { x, ch2 -> if (ch2 == '1') drawRect(Color.White.copy(alpha = 0.85f), so + Offset(x * px * 1.6f, y * px * 1.6f), Size(px * 1.6f, px * 1.6f)) } }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(6.dp)) {
            Text(
                title, fontFamily = PixelFont, fontSize = 7.sp, lineHeight = 10.sp, color = Color.White, maxLines = 2,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun SourceBadge(game: Game, downloaded: Boolean, modifier: Modifier = Modifier) {
    val (icon, color) = when {
        game.source == GameSource.LOCAL -> Icons.Filled.SdCard to Retro.Amber
        downloaded -> Icons.Filled.DownloadDone to Retro.Mint
        else -> Icons.Filled.CloudDownload to Retro.Violet
    }
    Box(modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(Retro.Night.copy(alpha = 0.8f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
    }
}

@Composable
fun GameCard(
    game: Game,
    downloaded: Boolean,
    progress: Float?,
    modifier: Modifier = Modifier,
    showPlatform: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.retroClickable(shape) { onClick() }.background(Retro.Panel).border(1.dp, Retro.Line, shape)) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.78f)) {
            GameCover(game, Modifier.fillMaxSize())
            Column(Modifier.align(Alignment.TopEnd).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SourceBadge(game, downloaded)
                com.rommdroid.ui.ListBadges(game)
            }
            com.rommdroid.ui.RaCoverChip(game, Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 34.dp))
            if (showPlatform) game.platform?.let {
                PixelChip(it.shortName, Color(it.accent), Modifier.align(Alignment.TopStart).padding(6.dp), filled = true)
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { if (progress < 0) 0f else progress },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
                    color = Retro.Mint, trackColor = Color.Black.copy(alpha = 0.5f),
                )
            }
        }
        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(game.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, color = Retro.Ink)
            Text(
                listOfNotNull(game.year?.toString(), game.regions.firstOrNull()).joinToString(" · ").ifEmpty { game.platform?.name ?: "" },
                fontFamily = LabelFont, fontSize = 10.sp, color = Retro.InkDim, maxLines = 1,
            )
        }
    }
}

@Composable
fun PlatformCard(platform: Platform, count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val accent = Color(platform.accent)
    Box(
        modifier
            .retroClickable(shape, accent) { onClick() }
            .background(Brush.linearGradient(listOf(Color(platform.secondary), Color(platform.primary))))
            .border(2.dp, accent.copy(alpha = 0.5f), shape),
    ) {
        Canvas(Modifier.matchParentSize()) {
            // diagonal hardware stripe
            val stripe = size.height * 0.12f
            drawRect(accent.copy(alpha = 0.85f), Offset(0f, size.height * 0.62f), Size(size.width, stripe))
            for (i in 0 until 3) drawRect(accent.copy(alpha = 0.25f - i * 0.07f), Offset(0f, size.height * 0.62f + stripe + i * stripe * 0.6f), Size(size.width, stripe * 0.3f))
        }
        PlatformArt(platform, Modifier.align(Alignment.TopCenter).fillMaxWidth().aspectRatio(1.9f).padding(top = 12.dp, start = 18.dp, end = 18.dp))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelChip(platform.bits, Color.White)
                Spacer(Modifier.weight(1f))
                Text("$count", fontFamily = PixelFont, fontSize = 10.sp, color = Color.White)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                platform.name.uppercase(), fontFamily = PixelFont, fontSize = 9.sp, lineHeight = 13.sp, color = Color.White, maxLines = 2,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 4.dp, vertical = 2.dp),
            )
            val meta = listOfNotNull(platform.maker.takeIf { it.isNotBlank() }?.uppercase(), platform.year.takeIf { it > 0 }?.toString()).joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, fontFamily = LabelFont, fontSize = 10.sp, color = Color.White,
                modifier = Modifier.padding(top = 2.dp).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 4.dp, vertical = 1.dp))
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val p = size.width / 8
                val ghost = listOf("00111100", "01111110", "11011011", "11111111", "11111111", "11111111", "11011011", "10010001")
                ghost.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c == '1') drawRect(Retro.Violet, Offset(x * p, y * p), Size(p, p)) } }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(title.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 12.sp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Retro.InkDim, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(16.dp)); action() }
    }
}

@Composable
fun BoxScope.ScanlineOverlay() {
    Canvas(Modifier.matchParentSize()) {
        var y = 0f
        while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.12f), Offset(0f, y), Size(size.width, 1.5f)); y += 4f }
    }
}

/** The RomMDroid logo: the pixel controller from the app icon, on its dark-green tile. */
private val LOGO_GRID = listOf(
    "...##########...",
    "..#BBBBBBBBBB#..",
    ".#BBBBBBBBBBBB#.",
    "#BBKBBBBBBBBMBB#",
    "#BKKKBBBBBBWBPB#",
    "#BBKBBSSBSSBYBB#",
    "#BBBBBBBBBBBBBB#",
    "#BBBB######BBBB#",
    ".#BB#......#BB#.",
    "..##........##..",
)
private val LOGO_COLORS = mapOf(
    '#' to Color(0xFF0B0C12), 'B' to Color(0xFF8C6CFF), 'K' to Color(0xFF0B0C12), 'M' to Color(0xFF3EE6C1),
    'W' to Color(0xFFFFFFFF), 'P' to Color(0xFFFF5C8A), 'Y' to Color(0xFFFFC145), 'S' to Color(0xFF3A2E7A),
)

@Composable
fun LogoTile(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.22f))
            .background(Brush.verticalGradient(listOf(Color(0xFF123B37), Color(0xFF0B0C12)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.toPx() * 0.82f / 16f
            val ox = (this.size.width - cell * 16) / 2
            val oy = (this.size.height - cell * LOGO_GRID.size) / 2
            LOGO_GRID.forEachIndexed { y, row ->
                row.forEachIndexed { x, ch ->
                    LOGO_COLORS[ch]?.let { drawRect(it, Offset(ox + x * cell, oy + y * cell), Size(cell + 0.5f, cell + 0.5f)) }
                }
            }
        }
    }
}
