package com.rommdroid.game

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Pure black on the screen the game isn't using. On OLED panels black pixels are off, which
 * saves battery and wear. A tap shows, for a moment, where the game went.
 */
class BlackScreen(outer: Context, display: Display) : Presentation(outer, display) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        val hint = TextView(context).apply {
            text = "Game is on the other screen"
            setTextColor(Color.rgb(70, 70, 80))
            textSize = 13f
            visibility = View.INVISIBLE
        }
        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            addView(hint, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            val handler = Handler(Looper.getMainLooper())
            setOnClickListener {
                hint.visibility = View.VISIBLE
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({ hint.visibility = View.INVISIBLE }, 2000)
            }
        }
        setContentView(root)
        @Suppress("DEPRECATION")
        window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
}

/** Whether a game is on screen (also while it's being moved to the other display). */
object GameSession {
    val active = MutableStateFlow(false)
}
