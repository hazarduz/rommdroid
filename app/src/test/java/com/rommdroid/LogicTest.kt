package com.rommdroid

import android.os.Looper
import com.rommdroid.data.LocalLibrary
import com.rommdroid.data.Platforms
import com.rommdroid.game.OverlayController
import com.rommdroid.game.OverlayController.Mode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LogicTest {

    private fun idle(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    @Test fun controlsHideAfterTenSecondsWithoutTouches() {
        val o = OverlayController(10_000, keepWithPad = false)
        o.start(padConnected = false)
        assertEquals(Mode.VISIBLE, o.mode.value)
        idle(9); assertEquals(Mode.VISIBLE, o.mode.value)
        o.onTouch() // touching restarts the timer
        idle(9); assertEquals(Mode.VISIBLE, o.mode.value)
        idle(2); assertEquals(Mode.AUTO_HIDDEN, o.mode.value)
        o.onTouch(); assertEquals(Mode.VISIBLE, o.mode.value)
    }

    @Test fun physicalControllerHidesControlsImmediately() {
        val o = OverlayController(10_000, keepWithPad = false)
        o.start(padConnected = true)
        assertEquals(Mode.PAD_HIDDEN, o.mode.value)
        o.onTouch(); assertEquals(Mode.VISIBLE, o.mode.value)
        o.onPhysicalInput(); assertEquals(Mode.PAD_HIDDEN, o.mode.value)
    }

    @Test fun manualHideIgnoresTouchesUntilToggled() {
        val o = OverlayController(10_000, keepWithPad = false)
        o.start(false)
        o.toggleManual(); assertEquals(Mode.MANUAL_HIDDEN, o.mode.value)
        o.onTouch(); assertEquals(Mode.MANUAL_HIDDEN, o.mode.value)
        o.toggleManual(); assertEquals(Mode.VISIBLE, o.mode.value)
    }

    @Test fun neverHideWhenDelayIsZero() {
        val o = OverlayController(0, keepWithPad = false)
        o.start(false); idle(120)
        assertEquals(Mode.VISIBLE, o.mode.value)
    }

    @Test fun keepWithPadSettingKeepsControls() {
        val o = OverlayController(10_000, keepWithPad = true)
        o.start(padConnected = true); o.onPhysicalInput()
        assertEquals(Mode.VISIBLE, o.mode.value)
    }

    @Test fun cleansRomFileNames() {
        assertEquals("Pixel Quest", LocalLibrary.cleanTitle("Pixel Quest (USA) [!].gba"))
        assertEquals("Neon Rally 2", LocalLibrary.cleanTitle("Neon_Rally_2 (Europe) (Rev 1).md"))
        assertEquals(listOf("USA", "Europe"), LocalLibrary.regionTags("Game (USA, Europe).sms"))
    }

    @Test fun mapsRommSlugsAndExtensions() {
        assertEquals("md", Platforms.byAlias("genesis-slash-megadrive")?.id)
        assertEquals("psx", Platforms.byAlias("ps")?.id)
        assertEquals("sms", Platforms.byAlias("sms")?.id)
        assertEquals("3ds", Platforms.byAlias("3ds")?.id)
        assertEquals("gbc", Platforms.byExtension("gbc")?.id)
        assertEquals("nds", Platforms.byExtension("NDS")?.id)
        assertEquals("gba", Platforms.byExtension("gba")?.id)
    }
}
