package com.rommdroid

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.PadStyle
import com.rommdroid.game.VirtualGamepadView
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Button labels are drawn in the middle of their buttons. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class PadLabelTest {
    @Test fun startLabelIsCentredInItsPill() {
        val v = VirtualGamepadView(ApplicationProvider.getApplicationContext()).apply { style = PadStyle.GAMEBOY }
        val w = 1233; val h = 2673
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        // START pill: centre-bottom anchor, +46dp across, -44dp up (portrait), 62x26dp; density 3.
        val cx = (w / 2f + 46 * 3).toInt(); val cy = (h - 44 * 3)
        val halfW = 31 * 3 - 6; val halfH = 13 * 3 - 6
        // Find the white text pixels inside the pill and check they're balanced around its centre.
        var minX = Int.MAX_VALUE; var maxX = Int.MIN_VALUE; var minY = Int.MAX_VALUE; var maxY = Int.MIN_VALUE
        for (y in cy - halfH..cy + halfH) for (x in cx - halfW..cx + halfW) {
            val p = bmp.getPixel(x, y)
            // Only the label is solid white; the pill's outline is half-transparent.
            if (Color.alpha(p) == 255 && Color.red(p) > 200 && Color.green(p) > 200 && Color.blue(p) > 200) {
                minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y)
            }
        }
        assertTrue("no label found", minX <= maxX)
        val textCx = (minX + maxX) / 2f; val textCy = (minY + maxY) / 2f
        assertTrue("label off-centre horizontally by ${textCx - cx}px", abs(textCx - cx) <= 3)
        assertTrue("label off-centre vertically by ${textCy - cy}px", abs(textCy - cy) <= 3)
        assertTrue("label wider than the pill", maxX - minX < 2 * halfW)
    }
}
