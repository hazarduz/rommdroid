package com.rommdroid.game

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View

/**
 * Nintendo DS on two screens. The DS core draws both screens stacked (Top/Bottom, no gap) into
 * a small off-screen surface; after each frame that surface is copied and each half is drawn on
 * its own display. Touches on the touch-screen half are passed back to the game.
 */
object DsLayout {
    const val WIDTH = 256
    const val HEIGHT = 384 // two 256x192 screens, no gap
    /** Buffer size for the hidden render surface (2x for clean scaling). */
    const val BUFFER_W = WIDTH * 2
    const val BUFFER_H = HEIGHT * 2

    /** Largest 4:3 rectangle centred in a [w]x[h] view. */
    fun fit(w: Int, h: Int): RectF {
        val aspect = 4f / 3f
        return if (w.toFloat() / h > aspect) {
            val dw = h * aspect
            RectF((w - dw) / 2f, 0f, (w + dw) / 2f, h.toFloat())
        } else {
            val dh = w / aspect
            RectF(0f, (h - dh) / 2f, w.toFloat(), (h + dh) / 2f)
        }
    }

    /**
     * Maps a point on a screen-half view to the full stacked frame, as fractions 0..1.
     * Returns null when the point is outside the drawn screen.
     */
    fun toFrame(x: Float, y: Float, drawn: RectF, bottomHalf: Boolean): Pair<Float, Float>? {
        if (!drawn.contains(x, y)) return null
        val nx = (x - drawn.left) / drawn.width()
        val ny = (y - drawn.top) / drawn.height()
        return nx to (if (bottomHalf) 0.5f + ny * 0.5f else ny * 0.5f)
    }
}

/** Draws one half (top or bottom DS screen) of the latest frame, letterboxed to 4:3. */
@SuppressLint("ViewConstructor")
class ScreenSliceView(context: Context, var bottomHalf: Boolean, private val smooth: Boolean) : View(context) {
    private var frame: Bitmap? = null
    private val paint = Paint().apply { isFilterBitmap = smooth }
    private val src = Rect()
    var drawn = RectF(); private set
    /** Receives touches as fractions of the full stacked frame (null = finger lifted / outside). */
    var onTouchFrame: ((action: Int, x: Float, y: Float) -> Unit)? = null

    init { setBackgroundColor(Color.BLACK) }

    fun show(bitmap: Bitmap) { frame = bitmap; postInvalidateOnAnimation() }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { drawn = DsLayout.fit(w, h) }

    override fun onDraw(canvas: Canvas) {
        val b = frame ?: return
        val half = b.height / 2
        src.set(0, if (bottomHalf) half else 0, b.width, if (bottomHalf) b.height else half)
        canvas.drawBitmap(b, src, drawn, paint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cb = onTouchFrame ?: return false
        val p = DsLayout.toFrame(event.x, event.y, drawn, bottomHalf)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                if (p != null) cb(MotionEvent.ACTION_MOVE, p.first, p.second) else cb(MotionEvent.ACTION_UP, 0f, 0f)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> cb(MotionEvent.ACTION_UP, 0f, 0f)
        }
        return true
    }
}

/** The DS touch screen on the second display. */
class DsSecondScreen(outer: Context, display: Display, val slice: ScreenSliceView) : Presentation(outer, display) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(slice)
        window?.decorView?.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
    }
}

/**
 * Copies each rendered frame out of the hidden render surface (PixelCopy, Android 7+) into one of
 * two bitmaps, alternating so a view never draws a bitmap while it's being written.
 */
class FrameMirror(private val source: SurfaceView, private val onFrame: (Bitmap) -> Unit) {
    private val bitmaps = Array(2) { Bitmap.createBitmap(DsLayout.BUFFER_W, DsLayout.BUFFER_H, Bitmap.Config.ARGB_8888) }
    private var next = 0
    private var pending = false
    private val handler = Handler(Looper.getMainLooper())

    /** Call once per rendered frame; skips if the previous copy hasn't finished. */
    fun capture() {
        if (pending || !source.holder.surface.isValid) return
        pending = true
        val target = bitmaps[next]
        runCatching {
            PixelCopy.request(source, target, { result ->
                pending = false
                if (result == PixelCopy.SUCCESS) { onFrame(target); next = 1 - next }
            }, handler)
        }.onFailure { pending = false }
    }
}

/** Builds the MotionEvent the game view expects for a touch at frame fractions (fx, fy). */
fun frameTouchEvent(view: View, action: Int, fx: Float, fy: Float, downTime: Long): MotionEvent =
    MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, fx * view.width, fy * view.height, 0)
