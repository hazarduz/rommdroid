package com.rommdroid.game

import android.app.ActivityOptions
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display

/**
 * Multi-screen devices (AYN Thor, and phones/tablets with an external display) expose their
 * other screen as a second Android [Display]. RomMDroid can start games on it, or use it as the
 * Nintendo DS touch screen.
 */
object Displays {
    data class Info(val id: Int, val name: String, val width: Int, val height: Int)

    /** Every screen other than [current], built-in ones first. */
    fun others(context: Context, current: Int = Display.DEFAULT_DISPLAY): List<Display> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return dm.displays.filter { it.displayId != current && it.state != Display.STATE_OFF && isUsable(it) }
            .sortedBy { if (it.flags and Display.FLAG_PRESENTATION != 0) 1 else 0 }
    }

    /** The screen that isn't the device's main one (the Thor's bottom screen), if any. */
    fun second(context: Context): Display? = others(context).firstOrNull()

    fun info(d: Display): Info {
        val m = android.util.DisplayMetrics().also { @Suppress("DEPRECATION") d.getRealMetrics(it) }
        return Info(d.displayId, d.name ?: "Screen ${d.displayId}", m.widthPixels, m.heightPixels)
    }

    /** Private displays belong to screen recorders and similar; they aren't screens to play on. */
    private fun isUsable(d: Display): Boolean = d.flags and Display.FLAG_PRIVATE == 0

    /** ActivityOptions that open the next screen on [displayId]; null for the main screen. */
    fun launchOptions(displayId: Int?): Bundle? {
        if (displayId == null || displayId == Display.DEFAULT_DISPLAY || Build.VERSION.SDK_INT < 26) return null
        return ActivityOptions.makeBasic().setLaunchDisplayId(displayId).toBundle()
    }

    /** Where games should start, from the "Play games on" setting. */
    fun gameDisplayId(context: Context, playOnSecond: Boolean): Int? = if (playOnSecond) second(context)?.displayId else null
}
