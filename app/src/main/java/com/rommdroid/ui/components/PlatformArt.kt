package com.rommdroid.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import com.rommdroid.data.FormFactor
import com.rommdroid.data.Platform

/** Stylised, original line-art of each platform's hardware form factor. */
@Composable
fun PlatformArt(platform: Platform, modifier: Modifier = Modifier) {
    val body = Color(platform.secondary)
    val accent = Color(platform.accent)
    val dark = Color(0xFF101014)
    Canvas(modifier) {
        when (platform.formFactor) {
            FormFactor.HANDHELD_TALL -> handheldTall(body, accent, dark, platform.id == "gb")
            FormFactor.HANDHELD_WIDE -> handheldWide(body, accent, dark)
            FormFactor.DUAL_SCREEN -> dualScreen(body, accent, dark)
            FormFactor.CONSOLE -> console(body, accent, dark)
            FormFactor.DISC_CONSOLE -> discConsole(body, accent, dark, sony = platform.maker.equals("Sony", true))
        }
    }
}

private fun DrawScope.fit(aspect: Float): Pair<Offset, Size> {
    val w = size.width; val h = size.height
    val bw: Float; val bh: Float
    if (w / h > aspect) { bh = h; bw = h * aspect } else { bw = w; bh = w / aspect }
    return Offset((w - bw) / 2, (h - bh) / 2) to Size(bw, bh)
}

private fun DrawScope.handheldTall(body: Color, accent: Color, dark: Color, dmg: Boolean) {
    val (o, s) = fit(0.62f)
    val r = s.width * 0.08f
    drawRoundRect(Color.Black.copy(alpha = 0.35f), o + Offset(s.width * 0.04f, s.width * 0.04f), s, CornerRadius(r))
    drawRoundRect(body, o, s, CornerRadius(r, r))
    // bottom-right rounded corner signature
    drawRoundRect(body, o + Offset(s.width * 0.5f, s.height * 0.6f), Size(s.width * 0.5f, s.height * 0.4f), CornerRadius(s.width * 0.28f))
    val bezel = Offset(o.x + s.width * 0.1f, o.y + s.height * 0.07f)
    val bezelSize = Size(s.width * 0.8f, s.height * 0.42f)
    drawRoundRect(Color(0xFF55566A), bezel, bezelSize, CornerRadius(r * 0.6f))
    val scr = Offset(bezel.x + bezelSize.width * 0.17f, bezel.y + bezelSize.height * 0.14f)
    val scrSize = Size(bezelSize.width * 0.66f, bezelSize.height * 0.72f)
    drawRect(if (dmg) Color(0xFF9BBC0F) else Color(0xFFB9F3FF), scr, scrSize)
    // pixel scenery
    val px = scrSize.width / 10
    val ink = if (dmg) Color(0xFF306230) else accent
    for (i in 0 until 10) drawRect(ink, Offset(scr.x + i * px, scr.y + scrSize.height - px * (1 + (i % 3))), Size(px, px * (1 + (i % 3))))
    drawCircle(accent, s.width * 0.03f, Offset(bezel.x + bezelSize.width * 0.08f, bezel.y + bezelSize.height * 0.4f))
    // d-pad
    val dc = Offset(o.x + s.width * 0.25f, o.y + s.height * 0.66f)
    val arm = s.width * 0.09f; val th = s.width * 0.07f
    drawRect(dark, Offset(dc.x - arm, dc.y - th / 2), Size(arm * 2, th))
    drawRect(dark, Offset(dc.x - th / 2, dc.y - arm), Size(th, arm * 2))
    // A/B
    drawCircle(accent.takeIf { !dmg } ?: Color(0xFF9A2257), s.width * 0.065f, Offset(o.x + s.width * 0.78f, o.y + s.height * 0.62f))
    drawCircle(accent.takeIf { !dmg } ?: Color(0xFF9A2257), s.width * 0.065f, Offset(o.x + s.width * 0.62f, o.y + s.height * 0.67f))
    // start/select
    drawRoundRect(dark.copy(alpha = 0.6f), Offset(o.x + s.width * 0.33f, o.y + s.height * 0.8f), Size(s.width * 0.13f, s.width * 0.035f), CornerRadius(20f))
    drawRoundRect(dark.copy(alpha = 0.6f), Offset(o.x + s.width * 0.52f, o.y + s.height * 0.8f), Size(s.width * 0.13f, s.width * 0.035f), CornerRadius(20f))
    // speaker
    for (i in 0 until 5) drawLine(dark.copy(alpha = 0.4f), Offset(o.x + s.width * (0.66f + i * 0.045f), o.y + s.height * 0.86f), Offset(o.x + s.width * (0.72f + i * 0.045f), o.y + s.height * 0.94f), strokeWidth = s.width * 0.018f)
}

private fun DrawScope.handheldWide(body: Color, accent: Color, dark: Color) {
    val (o, s) = fit(1.75f)
    val r = s.height * 0.4f
    drawRoundRect(Color.Black.copy(alpha = 0.35f), o + Offset(s.height * 0.05f, s.height * 0.05f), s, CornerRadius(r))
    drawRoundRect(body, o, s, CornerRadius(r))
    val scr = Offset(o.x + s.width * 0.3f, o.y + s.height * 0.16f)
    val scrSize = Size(s.width * 0.4f, s.height * 0.62f)
    drawRoundRect(Color(0xFF1B1B22), scr - Offset(s.width * 0.02f, s.height * 0.04f), Size(scrSize.width + s.width * 0.04f, scrSize.height + s.height * 0.08f), CornerRadius(8f))
    drawRect(Color(0xFF6FD3FF), scr, scrSize)
    drawRect(accent.copy(alpha = 0.8f), Offset(scr.x, scr.y + scrSize.height * 0.7f), Size(scrSize.width, scrSize.height * 0.3f))
    drawCircle(Color(0xFFFFE27A), scrSize.height * 0.14f, Offset(scr.x + scrSize.width * 0.75f, scr.y + scrSize.height * 0.3f))
    val dc = Offset(o.x + s.width * 0.14f, o.y + s.height * 0.5f)
    val arm = s.height * 0.16f; val th = s.height * 0.12f
    drawRect(dark, Offset(dc.x - arm, dc.y - th / 2), Size(arm * 2, th))
    drawRect(dark, Offset(dc.x - th / 2, dc.y - arm), Size(th, arm * 2))
    drawCircle(accent, s.height * 0.09f, Offset(o.x + s.width * 0.88f, o.y + s.height * 0.4f))
    drawCircle(accent, s.height * 0.09f, Offset(o.x + s.width * 0.8f, o.y + s.height * 0.58f))
}

private fun DrawScope.dualScreen(body: Color, accent: Color, dark: Color) {
    val (o, s) = fit(0.82f)
    val half = s.height * 0.49f
    val r = s.width * 0.07f
    drawRoundRect(Color.Black.copy(alpha = 0.35f), o + Offset(s.width * 0.03f, s.width * 0.03f), s, CornerRadius(r))
    // top shell
    drawRoundRect(body, o, Size(s.width, half), CornerRadius(r))
    drawRoundRect(Color(0xFF15161C), o + Offset(s.width * 0.16f, half * 0.12f), Size(s.width * 0.68f, half * 0.76f), CornerRadius(r * 0.4f))
    drawRect(Color(0xFF7FD8FF), o + Offset(s.width * 0.21f, half * 0.18f), Size(s.width * 0.58f, half * 0.64f))
    drawRect(accent, o + Offset(s.width * 0.21f, half * 0.6f), Size(s.width * 0.58f, half * 0.22f))
    // hinge
    drawRoundRect(dark.copy(alpha = 0.5f), Offset(o.x + s.width * 0.05f, o.y + half - s.height * 0.012f), Size(s.width * 0.9f, s.height * 0.035f), CornerRadius(10f))
    // bottom shell
    val b = Offset(o.x, o.y + s.height - half)
    drawRoundRect(body, b, Size(s.width, half), CornerRadius(r))
    drawRect(Color(0xFF15161C), b + Offset(s.width * 0.27f, half * 0.14f), Size(s.width * 0.46f, half * 0.7f))
    drawRect(Color(0xFFDDE7F0), b + Offset(s.width * 0.3f, half * 0.19f), Size(s.width * 0.4f, half * 0.6f))
    val dc = b + Offset(s.width * 0.13f, half * 0.45f)
    val arm = s.width * 0.065f; val th = s.width * 0.045f
    drawRect(dark, Offset(dc.x - arm, dc.y - th / 2), Size(arm * 2, th))
    drawRect(dark, Offset(dc.x - th / 2, dc.y - arm), Size(th, arm * 2))
    val fc = b + Offset(s.width * 0.87f, half * 0.45f)
    val d = s.width * 0.055f
    listOf(Offset(0f, -d), Offset(d, 0f), Offset(0f, d), Offset(-d, 0f)).forEach { drawCircle(dark.copy(alpha = 0.85f), s.width * 0.028f, fc + it) }
}

private fun DrawScope.console(body: Color, accent: Color, dark: Color) {
    val (o, s) = fit(1.9f)
    val r = s.height * 0.12f
    drawRoundRect(Color.Black.copy(alpha = 0.35f), o + Offset(s.height * 0.05f, s.height * 0.06f), s, CornerRadius(r))
    drawRoundRect(body, o, s, CornerRadius(r))
    // cartridge slot / lid
    drawRoundRect(dark.copy(alpha = 0.75f), o + Offset(s.width * 0.28f, s.height * 0.12f), Size(s.width * 0.44f, s.height * 0.26f), CornerRadius(r * 0.5f))
    drawRect(accent, o + Offset(s.width * 0.31f, s.height * 0.2f), Size(s.width * 0.38f, s.height * 0.08f))
    // front stripe and vents
    drawRect(accent, o + Offset(0f, s.height * 0.55f), Size(s.width, s.height * 0.08f))
    for (i in 0 until 8) drawRect(dark.copy(alpha = 0.35f), o + Offset(s.width * (0.06f + i * 0.025f), s.height * 0.72f), Size(s.width * 0.012f, s.height * 0.16f))
    drawCircle(Color(0xFFFF3B30), s.height * 0.035f, o + Offset(s.width * 0.88f, s.height * 0.8f))
    drawRoundRect(dark.copy(alpha = 0.6f), o + Offset(s.width * 0.6f, s.height * 0.74f), Size(s.width * 0.2f, s.height * 0.12f), CornerRadius(6f))
}

private fun DrawScope.discConsole(body: Color, accent: Color, dark: Color, sony: Boolean) {
    val (o, s) = fit(1.55f)
    val r = s.height * 0.08f
    drawRoundRect(Color.Black.copy(alpha = 0.35f), o + Offset(s.height * 0.05f, s.height * 0.05f), s, CornerRadius(r))
    drawRoundRect(body, o, s, CornerRadius(r))
    val c = o + Offset(s.width * 0.5f, s.height * 0.42f)
    val lid = s.height * 0.33f
    drawCircle(dark.copy(alpha = 0.15f), lid * 1.05f, c)
    drawCircle(body.copy(red = body.red * 0.92f, green = body.green * 0.92f, blue = body.blue * 0.92f), lid, c)
    drawCircle(dark.copy(alpha = 0.35f), lid, c, style = Stroke(width = s.height * 0.012f))
    // disc shimmer
    drawArc(accent.copy(alpha = 0.5f), -60f, 70f, false, c - Offset(lid * 0.7f, lid * 0.7f), Size(lid * 1.4f, lid * 1.4f), style = Stroke(width = s.height * 0.02f))
    // buttons
    drawRoundRect(dark.copy(alpha = 0.5f), o + Offset(s.width * 0.08f, s.height * 0.8f), Size(s.width * 0.14f, s.height * 0.08f), CornerRadius(6f))
    drawRoundRect(dark.copy(alpha = 0.5f), o + Offset(s.width * 0.78f, s.height * 0.8f), Size(s.width * 0.14f, s.height * 0.08f), CornerRadius(6f))
    // four-colour flourish (original abstract shapes, not a logo)
    if (sony) {
        val cols = listOf(Color(0xFFE53935), Color(0xFFFFB300), Color(0xFF43A047), Color(0xFF1E88E5))
        cols.forEachIndexed { i, col -> drawRect(col, o + Offset(s.width * (0.4f + i * 0.055f), s.height * 0.84f), Size(s.width * 0.04f, s.height * 0.04f)) }
    } else {
        // A single power light in the console's own colour.
        drawCircle(accent, s.height * 0.035f, o + Offset(s.width * 0.5f, s.height * 0.86f))
    }
}
