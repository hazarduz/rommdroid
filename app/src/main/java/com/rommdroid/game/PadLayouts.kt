package com.rommdroid.game

import android.view.KeyEvent.KEYCODE_BUTTON_A
import android.view.KeyEvent.KEYCODE_BUTTON_B
import android.view.KeyEvent.KEYCODE_BUTTON_L1
import android.view.KeyEvent.KEYCODE_BUTTON_L2
import android.view.KeyEvent.KEYCODE_BUTTON_R1
import android.view.KeyEvent.KEYCODE_BUTTON_R2
import android.view.KeyEvent.KEYCODE_BUTTON_SELECT
import android.view.KeyEvent.KEYCODE_BUTTON_START
import android.view.KeyEvent.KEYCODE_BUTTON_X
import android.view.KeyEvent.KEYCODE_BUTTON_Y
import com.rommdroid.data.PadStyle
import com.swordfish.libretrodroid.GLRetroView

/**
 * Key codes sent to LibretroDroid map straight onto the libretro RetroPad:
 * BUTTON_A = right face button, BUTTON_B = bottom, BUTTON_X = top, BUTTON_Y = left.
 */
object RetroKeys {
    const val A = KEYCODE_BUTTON_A
    const val B = KEYCODE_BUTTON_B
    const val X = KEYCODE_BUTTON_X
    const val Y = KEYCODE_BUTTON_Y
    const val L = KEYCODE_BUTTON_L1
    const val R = KEYCODE_BUTTON_R1
    const val L2 = KEYCODE_BUTTON_L2
    const val R2 = KEYCODE_BUTTON_R2
    const val START = KEYCODE_BUTTON_START
    const val SELECT = KEYCODE_BUTTON_SELECT
}

enum class Anchor { LEFT_BOTTOM, RIGHT_BOTTOM, CENTER_BOTTOM, LEFT_TOP, RIGHT_TOP }

enum class Glyph { TEXT, TRIANGLE, CIRCLE, CROSS, SQUARE }

sealed class PadElement {
    abstract val anchor: Anchor
    abstract val dx: Float   // dp offset of the element centre from the anchor
    abstract val dy: Float

    data class DPad(override val anchor: Anchor, override val dx: Float, override val dy: Float, val radius: Float = 74f) : PadElement()
    data class Stick(override val anchor: Anchor, override val dx: Float, override val dy: Float, val radius: Float = 70f, val source: Int = GLRetroView.MOTION_SOURCE_ANALOG_LEFT) : PadElement()
    data class Face(
        override val anchor: Anchor, override val dx: Float, override val dy: Float,
        val key: Int, val label: String, val color: Int, val radius: Float = 31f, val glyph: Glyph = Glyph.TEXT,
    ) : PadElement()
    data class Pill(
        override val anchor: Anchor, override val dx: Float, override val dy: Float,
        val key: Int, val label: String, val w: Float = 62f, val h: Float = 26f, val color: Int = DEFAULT_PILL,
    ) : PadElement()

    companion object {
        /** Pill colour meaning "use the controller style's own pill colour". */
        const val DEFAULT_PILL = 0xFF3A3D52.toInt()
    }
}

/**
 * Lettering styles printed on real controllers. The originals are proprietary, so each maps to the
 * closest freely licensed font: Nunito (rounded, like Nintendo's) is bundled; the rest are Android's Roboto.
 */
enum class LabelFont {
    /** Nintendo handhelds and the SNES: rounded heavy sans. */
    NINTENDO_ROUNDED,
    /** Game Boy SELECT / START: rounded bold italic. */
    NINTENDO_ROUNDED_ITALIC,
    /** Sega Mega Drive / Master System: heavy italic sans. */
    SEGA_ITALIC,
    /** NES, N64 and others: bold Helvetica-style sans. */
    BOLD_SANS,
    /** PlayStation: clean medium-weight sans. */
    MEDIUM_SANS,
}

/** Colours of a controller style: D-pad, circle pad, pill buttons and face-button labels. */
data class PadTheme(
    val faceFont: LabelFont = LabelFont.BOLD_SANS,
    val pillFont: LabelFont = LabelFont.BOLD_SANS,
    val dpad: Int = 0xCC22232B.toInt(),
    val dpadInk: Int = 0xAAFFFFFF.toInt(),
    val stickKnob: Int = 0xDD2B2D36.toInt(),
    val pill: Int = 0xFF3A3D52.toInt(),
    val pillInk: Int = 0xFFFFFFFF.toInt(),
    val faceInk: Int = 0xFFFFFFFF.toInt(),
    val outline: Int = 0x80FFFFFF.toInt(),
)

object PadLayouts {
    /** Nintendo DS Lite / 3DS XL: white buttons with grey lettering, grey circle pad. */
    val HANDHELD_WHITE = PadTheme(
        faceFont = LabelFont.NINTENDO_ROUNDED, pillFont = LabelFont.NINTENDO_ROUNDED,
        dpad = 0xF0EDEDF1.toInt(), dpadInk = 0xFF8A8D96.toInt(), stickKnob = 0xF0B9BBC2.toInt(),
        pill = 0xFFE4E4E9.toInt(), pillInk = 0xFF5F626B.toInt(), faceInk = 0xFF7D808A.toInt(), outline = 0x66000000,
    )
    /** PlayStation: dark buttons, light-grey Start/Select. */
    val PLAYSTATION = PadTheme(faceFont = LabelFont.MEDIUM_SANS, pillFont = LabelFont.MEDIUM_SANS, pill = 0xFF2B2D36.toInt(), pillInk = 0xFFD8D8DE.toInt())

    fun theme(style: PadStyle): PadTheme = when (style) {
        PadStyle.NDS, PadStyle.N3DS -> HANDHELD_WHITE
        PadStyle.PSX -> PLAYSTATION
        PadStyle.GAMEBOY -> PadTheme(faceFont = LabelFont.NINTENDO_ROUNDED, pillFont = LabelFont.NINTENDO_ROUNDED_ITALIC)
        PadStyle.GBA, PadStyle.SNES -> PadTheme(faceFont = LabelFont.NINTENDO_ROUNDED, pillFont = LabelFont.NINTENDO_ROUNDED)
        PadStyle.MEGADRIVE, PadStyle.SMS -> PadTheme(faceFont = LabelFont.SEGA_ITALIC, pillFont = LabelFont.SEGA_ITALIC)
        else -> PadTheme()
    }

    /** Official PlayStation symbol colours. */
    const val PS_TRIANGLE = 0xFF2FBF9F.toInt()
    const val PS_CIRCLE = 0xFFE5484D.toInt()
    const val PS_CROSS = 0xFF7B9BE6.toInt()
    const val PS_SQUARE = 0xFFE48FC6.toInt()

    private const val GREY = 0xFF2E3142.toInt()
    private const val MAROON = 0xFF9A2257.toInt()
    private const val INDIGO = 0xFF4B3FA6.toInt()
    private const val BLACK = 0xFF18181C.toInt()
    private const val WHITE = 0xFFF2F2F5.toInt()

    fun layout(style: PadStyle, portrait: Boolean): List<PadElement> {
        val list = mutableListOf<PadElement>()
        val cy = if (portrait) -170f else -120f
        val cx = 118f
        val left = Anchor.LEFT_BOTTOM
        val right = Anchor.RIGHT_BOTTOM

        fun shoulders(vararg pairs: Pair<Int, String>) {
            pairs.forEachIndexed { i, (key, label) ->
                val isLeft = key == RetroKeys.L || key == RetroKeys.L2
                val row = if (key == RetroKeys.L2 || key == RetroKeys.R2) 1 else 0
                val anchor = if (portrait) (if (isLeft) left else right) else (if (isLeft) Anchor.LEFT_TOP else Anchor.RIGHT_TOP)
                val x = if (isLeft) 78f else -78f
                val y = if (portrait) (cy - 128f - row * 40f) else (48f + row * 44f)
                list += PadElement.Pill(anchor, x, y, key, label, w = 112f, h = 36f)
            }
        }
        fun startSelect(startLabel: String = "START", selectLabel: String? = "SELECT") {
            val y = if (portrait) -44f else -30f
            if (selectLabel != null) list += PadElement.Pill(Anchor.CENTER_BOTTOM, -46f, y, RetroKeys.SELECT, selectLabel)
            list += PadElement.Pill(Anchor.CENTER_BOTTOM, if (selectLabel != null) 46f else 0f, y, RetroKeys.START, startLabel)
        }
        fun dpad() { list += PadElement.DPad(left, cx, cy) }
        fun diamond(top: PadElement.Face.() -> PadElement.Face = { this }, colors: IntArray, labels: Array<String>, keys: IntArray, glyphs: Array<Glyph>? = null) {
            val s = 58f
            val pos = arrayOf(0f to -s, s to 0f, 0f to s, -s to 0f) // top, right, bottom, left
            for (i in 0..3) list += PadElement.Face(right, -cx + pos[i].first, cy + pos[i].second, keys[i], labels[i], colors[i], glyph = glyphs?.get(i) ?: Glyph.TEXT).top()
        }

        when (style) {
            PadStyle.GAMEBOY -> {
                dpad()
                list += PadElement.Face(right, -cx - 36f, cy + 22f, RetroKeys.B, "B", MAROON, radius = 34f)
                list += PadElement.Face(right, -cx + 36f, cy - 22f, RetroKeys.A, "A", MAROON, radius = 34f)
                startSelect()
            }
            PadStyle.GBA -> {
                dpad()
                list += PadElement.Face(right, -cx - 36f, cy + 22f, RetroKeys.B, "B", INDIGO, radius = 34f)
                list += PadElement.Face(right, -cx + 36f, cy - 22f, RetroKeys.A, "A", INDIGO, radius = 34f)
                shoulders(RetroKeys.L to "L", RetroKeys.R to "R")
                startSelect()
            }
            PadStyle.NES -> {
                dpad()
                list += PadElement.Face(right, -cx - 38f, cy, RetroKeys.B, "B", 0xFFC62828.toInt(), radius = 33f)
                list += PadElement.Face(right, -cx + 38f, cy, RetroKeys.A, "A", 0xFFC62828.toInt(), radius = 33f)
                startSelect()
            }
            PadStyle.SMS -> {
                dpad()
                list += PadElement.Face(right, -cx - 38f, cy + 8f, RetroKeys.B, "1", BLACK, radius = 34f)
                list += PadElement.Face(right, -cx + 38f, cy - 8f, RetroKeys.A, "2", BLACK, radius = 34f)
                startSelect(startLabel = "START", selectLabel = null)
            }
            PadStyle.MEGADRIVE -> {
                dpad()
                // Genesis Plus GX: A = RetroPad Y, B = RetroPad B, C = RetroPad A
                list += PadElement.Face(right, -cx - 62f, cy + 20f, RetroKeys.Y, "A", BLACK, radius = 30f)
                list += PadElement.Face(right, -cx, cy, RetroKeys.B, "B", BLACK, radius = 30f)
                list += PadElement.Face(right, -cx + 62f, cy - 20f, RetroKeys.A, "C", BLACK, radius = 30f)
                list += PadElement.Face(right, -cx - 62f, cy - 52f, RetroKeys.L, "X", GREY, radius = 21f)
                list += PadElement.Face(right, -cx, cy - 72f, RetroKeys.X, "Y", GREY, radius = 21f)
                list += PadElement.Face(right, -cx + 62f, cy - 92f, RetroKeys.R, "Z", GREY, radius = 21f)
                startSelect(startLabel = "START", selectLabel = "MODE")
            }
            PadStyle.SNES -> {
                dpad()
                diamond(colors = intArrayOf(0xFF3949AB.toInt(), 0xFFD32F2F.toInt(), 0xFFF9A825.toInt(), 0xFF2E7D32.toInt()), labels = arrayOf("X", "A", "B", "Y"), keys = intArrayOf(RetroKeys.X, RetroKeys.A, RetroKeys.B, RetroKeys.Y))
                shoulders(RetroKeys.L to "L", RetroKeys.R to "R")
                startSelect()
            }
            PadStyle.NDS -> {
                dpad()
                diamond(colors = intArrayOf(WHITE, WHITE, WHITE, WHITE), labels = arrayOf("X", "A", "B", "Y"), keys = intArrayOf(RetroKeys.X, RetroKeys.A, RetroKeys.B, RetroKeys.Y))
                shoulders(RetroKeys.L to "L", RetroKeys.R to "R")
                startSelect()
            }
            PadStyle.N3DS -> {
                // Circle pad (analog) above a smaller D-pad, as on the console.
                list += PadElement.Stick(left, cx, cy - (if (portrait) 30f else 90f), radius = 60f)
                list += PadElement.DPad(left, cx - (if (portrait) 46f else 0f), cy + (if (portrait) 100f else 40f) , radius = 46f)
                diamond(colors = intArrayOf(WHITE, WHITE, WHITE, WHITE), labels = arrayOf("X", "A", "B", "Y"), keys = intArrayOf(RetroKeys.X, RetroKeys.A, RetroKeys.B, RetroKeys.Y))
                shoulders(RetroKeys.L to "L", RetroKeys.R to "R", RetroKeys.L2 to "ZL", RetroKeys.R2 to "ZR")
                startSelect()
            }
            PadStyle.PSX -> {
                dpad()
                val c = 0xFF2B2D36.toInt()
                diamond(colors = intArrayOf(c, c, c, c), labels = arrayOf("", "", "", ""), keys = intArrayOf(RetroKeys.X, RetroKeys.A, RetroKeys.B, RetroKeys.Y), glyphs = arrayOf(Glyph.TRIANGLE, Glyph.CIRCLE, Glyph.CROSS, Glyph.SQUARE))
                shoulders(RetroKeys.L to "L1", RetroKeys.R to "R1", RetroKeys.L2 to "L2", RetroKeys.R2 to "R2")
                startSelect()
            }
            PadStyle.N64 -> {
                list += PadElement.Stick(left, cx, cy)
                list += PadElement.Face(right, -cx - 34f, cy + 34f, RetroKeys.B, "B", 0xFF2E7D32.toInt(), radius = 30f)
                list += PadElement.Face(right, -cx + 30f, cy + 8f, RetroKeys.A, "A", 0xFF1565C0.toInt(), radius = 32f)
                list += PadElement.Stick(right, -cx + 4f, cy - 92f, radius = 44f, source = GLRetroView.MOTION_SOURCE_ANALOG_RIGHT)
                shoulders(RetroKeys.L to "L", RetroKeys.R to "R", RetroKeys.L2 to "Z")
                startSelect(selectLabel = null)
            }
            PadStyle.GENERIC -> {
                dpad()
                diamond(colors = intArrayOf(GREY, GREY, GREY, GREY), labels = arrayOf("X", "A", "B", "Y"), keys = intArrayOf(RetroKeys.X, RetroKeys.A, RetroKeys.B, RetroKeys.Y))
                shoulders(RetroKeys.L to "L", RetroKeys.R to "R")
                startSelect()
            }
        }
        return list
    }
}
