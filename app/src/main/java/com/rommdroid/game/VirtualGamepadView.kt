package com.rommdroid.game

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.rommdroid.R
import com.rommdroid.data.PadStyle
import com.swordfish.libretrodroid.GLRetroView
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Multi-touch on-screen controller drawn in a retro style.
 * Touches that miss every control fall through to the game view underneath
 * (needed for the Nintendo DS touch screen).
 */
class VirtualGamepadView(context: Context) : View(context) {

    interface Listener {
        fun onPadKey(keyCode: Int, pressed: Boolean)
        fun onPadStick(source: Int, x: Float, y: Float)
    }

    var listener: Listener? = null
    var haptics = true
    var scale = 1f
        set(v) { field = v; relayout() }
    var style: PadStyle = PadStyle.GENERIC
        set(v) { field = v; theme = PadLayouts.theme(v); relayout() }
    private var theme = PadTheme()
    private val bounds = android.graphics.Rect()

    /** Draws [label] centred on (cx, cy) by its actual ink, not the font's line box. */
    private fun drawCentered(c: Canvas, label: String, cx: Float, cy: Float) {
        // Bounds are measured from a left-aligned origin, so draw left-aligned too.
        val align = text.textAlign
        text.textAlign = Paint.Align.LEFT
        text.getTextBounds(label, 0, label.length, bounds)
        c.drawText(label, cx - bounds.exactCenterX(), cy - bounds.exactCenterY(), text)
        text.textAlign = align
    }

    private val density = resources.displayMetrics.density
    private val fonts = HashMap<LabelFont, Typeface>()

    /** The typeface closest to the lettering printed on the real controller. */
    private fun font(f: LabelFont): Typeface = fonts.getOrPut(f) {
        when (f) {
            LabelFont.NINTENDO_ROUNDED -> runCatching { ResourcesCompat.getFont(context, R.font.nunito_extrabold) }.getOrNull()
            LabelFont.NINTENDO_ROUNDED_ITALIC -> runCatching { ResourcesCompat.getFont(context, R.font.nunito_extrabold_italic) }.getOrNull()
            LabelFont.SEGA_ITALIC -> Typeface.create("sans-serif-black", Typeface.ITALIC)
            LabelFont.BOLD_SANS -> Typeface.create("sans-serif", Typeface.BOLD)
            LabelFont.MEDIUM_SANS -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        } ?: Typeface.DEFAULT_BOLD
    }

    private data class Placed(val el: PadElement, val cx: Float, val cy: Float, val r: Float, val rect: RectF?)
    private var placed: List<Placed> = emptyList()

    // pointerId -> element it is driving (for dpad/stick capture)
    private val captures = HashMap<Int, Placed>()
    private val pressed = HashSet<Int>()
    private val stickPos = HashMap<Int, PointF>() // source -> normalised position

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Color.WHITE }

    init { isHapticFeedbackEnabled = true }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = relayout()

    private fun relayout() {
        if (width == 0) return
        val portrait = height > width
        val unit = density * scale
        val els = PadLayouts.layout(style, portrait)
        placed = els.map { el ->
            val (ax, ay) = when (el.anchor) {
                Anchor.LEFT_BOTTOM -> 0f to height.toFloat()
                Anchor.RIGHT_BOTTOM -> width.toFloat() to height.toFloat()
                Anchor.CENTER_BOTTOM -> width / 2f to height.toFloat()
                Anchor.LEFT_TOP -> 0f to 0f
                Anchor.RIGHT_TOP -> width.toFloat() to 0f
            }
            // Offsets scale with the controls, but stay inside the screen.
            val cx = ax + el.dx * unit
            val cy = ay + el.dy * unit
            when (el) {
                is PadElement.DPad -> Placed(el, cx, cy, el.radius * unit, null)
                is PadElement.Stick -> Placed(el, cx, cy, el.radius * unit, null)
                is PadElement.Face -> Placed(el, cx, cy, el.radius * unit, null)
                is PadElement.Pill -> {
                    val hw = el.w * unit / 2; val hh = el.h * unit / 2
                    Placed(el, cx, cy, min(hw, hh), RectF(cx - hw, cy - hh, cx + hw, cy + hh))
                }
            }
        }
        invalidate()
    }

    fun releaseAll() {
        pressed.toList().forEach { listener?.onPadKey(it, false) }
        pressed.clear()
        captures.clear()
        stickPos.keys.toList().forEach { listener?.onPadStick(it, 0f, 0f) }
        stickPos.clear()
        invalidate()
    }

    /** True when the point would land on a control. */
    fun hitsControl(x: Float, y: Float): Boolean = placed.any { hit(it, x, y, 1.15f) }

    private fun hit(p: Placed, x: Float, y: Float, slop: Float): Boolean = when (p.el) {
        is PadElement.Pill -> p.rect!!.let { r -> val pad = (slop - 1f) * r.height(); x in (r.left - pad)..(r.right + pad) && y in (r.top - pad)..(r.bottom + pad) }
        else -> hypot(x - p.cx, y - p.cy) <= p.r * slop
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && !hitsControl(event.x, event.y)) return false
        val upIndex = when (event.actionMasked) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> event.actionIndex
            MotionEvent.ACTION_CANCEL -> -2
            else -> -1
        }
        if (upIndex == -2) { releaseAll(); return true }

        val newPressed = HashSet<Int>()
        val newSticks = HashMap<Int, PointF>()
        for (i in 0 until event.pointerCount) {
            if (i == upIndex) { captures.remove(event.getPointerId(i)); continue }
            val id = event.getPointerId(i)
            val x = event.getX(i); val y = event.getY(i)
            val isNew = (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) && i == event.actionIndex
            var cap = captures[id]
            if (cap == null && isNew) {
                cap = placed.firstOrNull { (it.el is PadElement.DPad || it.el is PadElement.Stick) && hit(it, x, y, 1.25f) }
                if (cap != null) captures[id] = cap
            }
            if (cap != null) {
                when (val el = cap.el) {
                    is PadElement.DPad -> dpadKeys(cap, x, y).forEach { newPressed += it }
                    is PadElement.Stick -> {
                        var nx = (x - cap.cx) / cap.r; var ny = (y - cap.cy) / cap.r
                        val len = hypot(nx, ny)
                        if (len > 1f) { nx /= len; ny /= len }
                        newSticks[el.source] = PointF(nx, ny)
                    }
                    else -> {}
                }
                continue
            }
            // Buttons: a thumb between two buttons presses both.
            placed.filter { it.el is PadElement.Face || it.el is PadElement.Pill }.forEach { p ->
                if (hit(p, x, y, if (p.el is PadElement.Face) 1.2f else 1.1f)) {
                    newPressed += when (val el = p.el) { is PadElement.Face -> el.key; is PadElement.Pill -> el.key; else -> 0 }
                }
            }
        }
        val l = listener
        (pressed - newPressed).forEach { l?.onPadKey(it, false) }
        val added = newPressed - pressed
        added.forEach { l?.onPadKey(it, true) }
        if (added.isNotEmpty() && haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        pressed.clear(); pressed += newPressed
        (stickPos.keys - newSticks.keys).forEach { l?.onPadStick(it, 0f, 0f) }
        newSticks.forEach { (src, pt) -> l?.onPadStick(src, pt.x, pt.y) }
        stickPos.clear(); stickPos += newSticks
        invalidate()
        return true
    }

    private fun dpadKeys(p: Placed, x: Float, y: Float): List<Int> {
        val dx = x - p.cx; val dy = y - p.cy
        if (hypot(dx, dy) < p.r * 0.18f) return emptyList()
        val angle = Math.toDegrees(atan2(-dy.toDouble(), dx.toDouble())).let { if (it < 0) it + 360 else it }
        // 8 sectors of 45°, centred on the directions
        val sector = (((angle + 22.5) % 360) / 45).toInt()
        return when (sector) {
            0 -> listOf(KeyEvent.KEYCODE_DPAD_RIGHT)
            1 -> listOf(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP)
            2 -> listOf(KeyEvent.KEYCODE_DPAD_UP)
            3 -> listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT)
            4 -> listOf(KeyEvent.KEYCODE_DPAD_LEFT)
            5 -> listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_DOWN)
            6 -> listOf(KeyEvent.KEYCODE_DPAD_DOWN)
            else -> listOf(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val sw = 2f * density
        stroke.strokeWidth = sw
        text.typeface = Typeface.DEFAULT_BOLD
        placed.forEach { p ->
            when (val el = p.el) {
                is PadElement.DPad -> drawDpad(canvas, p)
                is PadElement.Stick -> drawStick(canvas, p, el)
                is PadElement.Face -> drawFace(canvas, p, el)
                is PadElement.Pill -> drawPill(canvas, p, el)
            }
        }
    }

    private fun drawDpad(c: Canvas, p: Placed) {
        val r = p.r
        val arm = r * 0.36f
        // base disc
        fill.color = 0x55000000; c.drawCircle(p.cx, p.cy, r, fill)
        stroke.color = 0x40FFFFFF; c.drawCircle(p.cx, p.cy, r, stroke)
        val path = Path().apply {
            val e = r * 0.82f
            moveTo(p.cx - arm, p.cy - e); lineTo(p.cx + arm, p.cy - e); lineTo(p.cx + arm, p.cy - arm)
            lineTo(p.cx + e, p.cy - arm); lineTo(p.cx + e, p.cy + arm); lineTo(p.cx + arm, p.cy + arm)
            lineTo(p.cx + arm, p.cy + e); lineTo(p.cx - arm, p.cy + e); lineTo(p.cx - arm, p.cy + arm)
            lineTo(p.cx - e, p.cy + arm); lineTo(p.cx - e, p.cy - arm); lineTo(p.cx - arm, p.cy - arm); close()
        }
        fill.color = theme.dpad; c.drawPath(path, fill)
        stroke.color = theme.outline; c.drawPath(path, stroke)
        // highlight pressed arms
        fill.color = 0xFF3EE6C1.toInt()
        val e = r * 0.82f
        if (KeyEvent.KEYCODE_DPAD_UP in pressed) c.drawRect(p.cx - arm, p.cy - e, p.cx + arm, p.cy - arm, fill)
        if (KeyEvent.KEYCODE_DPAD_DOWN in pressed) c.drawRect(p.cx - arm, p.cy + arm, p.cx + arm, p.cy + e, fill)
        if (KeyEvent.KEYCODE_DPAD_LEFT in pressed) c.drawRect(p.cx - e, p.cy - arm, p.cx - arm, p.cy + arm, fill)
        if (KeyEvent.KEYCODE_DPAD_RIGHT in pressed) c.drawRect(p.cx + arm, p.cy - arm, p.cx + e, p.cy + arm, fill)
        fill.color = (theme.dpadInk and 0x00FFFFFF) or 0x33000000; c.drawCircle(p.cx, p.cy, arm * 0.55f, fill)
        // arrows, centred in each arm
        val mid = (e + arm) / 2f
        text.textSize = r * 0.2f; text.color = theme.dpadInk
        drawCentered(c, "▲", p.cx, p.cy - mid); drawCentered(c, "▼", p.cx, p.cy + mid)
        drawCentered(c, "◀", p.cx - mid, p.cy); drawCentered(c, "▶", p.cx + mid, p.cy)
        text.color = Color.WHITE
    }

    private fun drawStick(c: Canvas, p: Placed, el: PadElement.Stick) {
        fill.color = 0x55000000; c.drawCircle(p.cx, p.cy, p.r, fill)
        stroke.color = 0x60FFFFFF; c.drawCircle(p.cx, p.cy, p.r, stroke)
        val pos = stickPos[el.source]
        val kx = p.cx + (pos?.x ?: 0f) * p.r * 0.6f
        val ky = p.cy + (pos?.y ?: 0f) * p.r * 0.6f
        fill.color = if (pos != null) 0xFF3EE6C1.toInt() else theme.stickKnob
        c.drawCircle(kx, ky, p.r * 0.48f, fill)
        stroke.color = theme.outline; c.drawCircle(kx, ky, p.r * 0.48f, stroke)
        if (el.source == GLRetroView.MOTION_SOURCE_ANALOG_RIGHT) {
            text.textSize = p.r * 0.32f; drawCentered(c, "C", kx, ky)
        }
    }

    private fun drawFace(c: Canvas, p: Placed, el: PadElement.Face) {
        val down = el.key in pressed
        // hard pixel shadow
        fill.color = 0x66000000; c.drawCircle(p.cx, p.cy + p.r * 0.12f, p.r, fill)
        fill.color = if (down) 0xFFFFFFFF.toInt() else el.color
        c.drawCircle(p.cx, p.cy + if (down) p.r * 0.08f else 0f, p.r, fill)
        stroke.color = if (down) 0xFF3EE6C1.toInt() else theme.outline
        c.drawCircle(p.cx, p.cy + if (down) p.r * 0.08f else 0f, p.r, stroke)
        val lightButton = Color.luminance(el.color) > 0.6f
        val ink = when {
            down && lightButton -> 0xFF0B0C12.toInt()
            down -> el.color or 0xFF000000.toInt()
            lightButton -> theme.faceInk.takeIf { Color.luminance(it) < 0.6f } ?: 0xFF5F626B.toInt()
            else -> Color.WHITE
        }
        val cy = p.cy + if (down) p.r * 0.08f else 0f
        val g = p.r * 0.42f
        stroke.strokeWidth = 3f * density
        when (el.glyph) {
            Glyph.TEXT -> {
                text.typeface = font(theme.faceFont); text.color = ink; text.textSize = p.r * 0.72f
                drawCentered(c, el.label, p.cx, cy)
                text.typeface = Typeface.DEFAULT_BOLD; text.color = Color.WHITE
            }
            // PlayStation symbols in their own colours; the triangle is centred by its middle, not its tip.
            Glyph.TRIANGLE -> { stroke.color = if (down) ink else PadLayouts.PS_TRIANGLE; val t = g * 0.9f; c.drawPath(Path().apply { moveTo(p.cx, cy - t); lineTo(p.cx + t * 1.05f, cy + t * 0.75f); lineTo(p.cx - t * 1.05f, cy + t * 0.75f); close(); offset(0f, t * 0.12f) }, stroke) }
            Glyph.CIRCLE -> { stroke.color = if (down) ink else PadLayouts.PS_CIRCLE; c.drawCircle(p.cx, cy, g * 0.82f, stroke) }
            Glyph.CROSS -> { stroke.color = if (down) ink else PadLayouts.PS_CROSS; val k = g * 0.72f; c.drawLine(p.cx - k, cy - k, p.cx + k, cy + k, stroke); c.drawLine(p.cx + k, cy - k, p.cx - k, cy + k, stroke) }
            Glyph.SQUARE -> { stroke.color = if (down) ink else PadLayouts.PS_SQUARE; val k = g * 0.68f; c.drawRect(p.cx - k, cy - k, p.cx + k, cy + k, stroke) }
        }
        stroke.strokeWidth = 2f * density
    }

    private fun drawPill(c: Canvas, p: Placed, el: PadElement.Pill) {
        val r = p.rect!!
        val down = el.key in pressed
        val rad = r.height() / 2
        fill.color = 0x66000000; c.drawRoundRect(RectF(r.left, r.top + 3 * density, r.right, r.bottom + 3 * density), rad, rad, fill)
        val body = if (el.color == PadElement.DEFAULT_PILL) theme.pill else el.color
        fill.color = if (down) 0xFF3EE6C1.toInt() else (body and 0x00FFFFFF) or 0xDD000000.toInt()
        c.drawRoundRect(r, rad, rad, fill)
        stroke.color = theme.outline; c.drawRoundRect(r, rad, rad, stroke)
        // Small enough to sit comfortably inside the pill, whatever the label's length.
        text.typeface = font(theme.pillFont)
        text.textSize = min(r.height() * 0.42f, (if (r.height() >= 34f * density * scale) 13f else 11f) * density * scale)
        while (text.textSize > 6f * density && text.measureText(el.label) > r.width() * 0.72f) text.textSize *= 0.92f
        text.color = if (down) 0xFF0B0C12.toInt() else theme.pillInk
        drawCentered(c, el.label, r.centerX(), r.centerY())
        text.typeface = Typeface.DEFAULT_BOLD; text.color = Color.WHITE
    }

    @Suppress("unused") private fun near(a: Float, b: Float) = abs(a - b) < 0.001f
}
