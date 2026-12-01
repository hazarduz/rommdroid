package com.rommdroid.game

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Decides when the touch controls are shown.
 *  - Shown on any touch, then fade after [autoHideMs] without touches.
 *  - Hidden straight away when a physical controller is used.
 *  - The player can hide them manually; then only the "show" button brings them back.
 */
class OverlayController(private var autoHideMs: Long, private val keepWithPad: Boolean) {
    enum class Mode { VISIBLE, AUTO_HIDDEN, PAD_HIDDEN, MANUAL_HIDDEN }

    private val _mode = MutableStateFlow(Mode.VISIBLE)
    val mode: StateFlow<Mode> = _mode.asStateFlow()
    private val handler = Handler(Looper.getMainLooper())
    private val hide = Runnable { if (_mode.value == Mode.VISIBLE) _mode.value = Mode.AUTO_HIDDEN }

    fun start(padConnected: Boolean) {
        if (padConnected && !keepWithPad) _mode.value = Mode.PAD_HIDDEN else onTouch()
    }

    fun onTouch() {
        if (_mode.value == Mode.MANUAL_HIDDEN) return
        _mode.value = Mode.VISIBLE
        schedule()
    }

    fun onPhysicalInput() {
        if (keepWithPad || _mode.value == Mode.MANUAL_HIDDEN) return
        handler.removeCallbacks(hide)
        _mode.value = Mode.PAD_HIDDEN
    }

    fun toggleManual() {
        if (_mode.value == Mode.VISIBLE) { handler.removeCallbacks(hide); _mode.value = Mode.MANUAL_HIDDEN }
        else { _mode.value = Mode.VISIBLE; schedule() }
    }

    private fun schedule() {
        handler.removeCallbacks(hide)
        if (autoHideMs > 0) handler.postDelayed(hide, autoHideMs)
    }

    fun dispose() = handler.removeCallbacks(hide)
}
