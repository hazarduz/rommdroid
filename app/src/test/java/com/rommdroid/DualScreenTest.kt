package com.rommdroid

import android.os.SystemClock
import android.view.Display
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.rommdroid.game.Displays
import com.rommdroid.game.DsLayout
import com.rommdroid.game.ScreenSliceView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplayManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DualScreenTest {
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun fitsA43ScreenInAnyView() {
        val wide = DsLayout.fit(1920, 1080)          // letterboxed left/right
        assertEquals(1440f, wide.width(), 0.01f); assertEquals(1080f, wide.height(), 0.01f); assertEquals(240f, wide.left, 0.01f)
        val tall = DsLayout.fit(1080, 1240)          // Thor-style bottom screen: bars top/bottom
        assertEquals(1080f, tall.width(), 0.01f); assertEquals(810f, tall.height(), 0.01f); assertEquals(215f, tall.top, 0.01f)
    }

    @Test fun mapsTouchesOnTheBottomScreenIntoTheStackedFrame() {
        val ds = com.rommdroid.game.DualGeometry.DS
        val drawn = DsLayout.fit(400, 300)
        assertEquals(0.5f to 0.75f, DsLayout.toFrame(200f, 150f, drawn, ds.bottom))
        assertEquals(0f to 0.5f, DsLayout.toFrame(0f, 0f, drawn, ds.bottom))
        assertEquals(0.5f to 0.25f, DsLayout.toFrame(200f, 150f, drawn, ds.top))
        assertNull(DsLayout.toFrame(200f, 400f, drawn, ds.bottom))
    }

    @Test fun threeDsScreensHaveTheirOwnShapes() {
        val g = com.rommdroid.game.DualGeometry.N3DS
        assertEquals(5f / 3f, g.aspect(false), 0.001f) // 400x240 top screen
        assertEquals(4f / 3f, g.aspect(true), 0.001f)  // 320x240 touch screen
        // The touch screen is narrower and centred: its left edge is 10% into the frame.
        val drawn = DsLayout.fit(1080, 1240, g.aspect(true))
        assertEquals(0.5f, DsLayout.toFrame(540f, 620f, drawn, g.bottom)!!.first, 0.001f)
        assertEquals(0.75f, DsLayout.toFrame(540f, 620f, drawn, g.bottom)!!.second, 0.001f)
        assertEquals(0.1f, DsLayout.toFrame(drawn.left, 620f, drawn, g.bottom)!!.first, 0.001f)
    }

    @Test fun sliceViewReportsTouchesAndLifts() {
        val v = ScreenSliceView(app, bottomHalf = true, smooth = false)
        v.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 400, 300)
        val got = mutableListOf<Triple<Int, Float, Float>>()
        v.onTouchFrame = { a, x, y -> got += Triple(a, x, y) }
        val t = SystemClock.uptimeMillis()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 100f, 150f, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 100f, 150f, 0))
        assertEquals(MotionEvent.ACTION_MOVE, got[0].first)
        assertEquals(0.25f, got[0].second, 0.001f); assertEquals(0.75f, got[0].third, 0.001f)
        assertEquals(MotionEvent.ACTION_UP, got[1].first)
    }

    @Test fun findsTheSecondScreenAndLaunchesThere() {
        assertNull(Displays.second(app))
        assertNull(Displays.launchOptions(Displays.gameDisplayId(app, playOnSecond = true)))
        val id = ShadowDisplayManager.addDisplay("w360dp-h400dp")
        val second = Displays.second(app)
        assertNotNull(second); assertEquals(id, second!!.displayId)
        val opts = Displays.launchOptions(Displays.gameDisplayId(app, playOnSecond = true))!!
        assertEquals(id, opts.getInt("android.activity.launchDisplayId"))
        assertNull(Displays.launchOptions(Displays.gameDisplayId(app, playOnSecond = false)))
        assertNull(Displays.launchOptions(Display.DEFAULT_DISPLAY))
    }
}
