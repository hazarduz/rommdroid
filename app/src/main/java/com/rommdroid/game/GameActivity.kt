package com.rommdroid.game

import androidx.compose.foundation.layout.heightIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.rommdroid.RomMDroidApp
import com.rommdroid.data.FaceLayout
import com.rommdroid.data.Game
import com.rommdroid.data.PadStyle
import com.rommdroid.data.ShaderChoice
import com.rommdroid.ui.components.retroClickable
import com.rommdroid.ui.theme.LabelFont
import com.rommdroid.ui.theme.PixelFont
import com.rommdroid.ui.theme.RomMDroidTheme
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

class GameActivity : ComponentActivity(), VirtualGamepadView.Listener {

    private lateinit var game: Game
    private lateinit var retroView: GLRetroView
    private lateinit var pad: VirtualGamepadView
    private lateinit var overlay: OverlayController
    private val app get() = RomMDroidApp.instance
    private val files get() = app.repo.files
    private val settings get() = app.settings.value

    private var menuOpen by mutableStateOf(false)
    private var fastForward by mutableStateOf(false)
    private var shader by mutableStateOf(ShaderChoice.SHARP)
    private var toast by mutableStateOf<String?>(null)
    private var stateVersion by mutableStateOf(0)
    private var errorMessage by mutableStateOf<String?>(null)
    private var errorLog by mutableStateOf<List<String>>(emptyList())

    private val ports = LinkedHashMap<Int, Int>()
    private val heldKeys = HashMap<Int, MutableSet<Int>>() // port -> pressed keycodes (for menu combo)
    private val triggerState = HashMap<Int, BooleanArray>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = Json.decodeFromString(Game.serializer(), intent.getStringExtra(EXTRA_GAME)!!)
        val romPath = intent.getStringExtra(EXTRA_ROM)!!
        val corePath = intent.getStringExtra(EXTRA_CORE)!!
        val platform = game.platform!!
        shader = settings.shader

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val data = GLRetroViewData(this).apply {
            coreFilePath = corePath
            gameFilePath = romPath
            systemDirectory = intent.getStringExtra(EXTRA_SYSTEM) ?: files.systemDir.absolutePath
            savesDirectory = files.savesDir.absolutePath
            shader = shaderFor(this@GameActivity.shader)
            rumbleEventsEnabled = false
            preferLowLatencyAudio = true
            variables = coreVariables()
            files.sramFile(game).takeIf { it.exists() }?.let { saveRAMState = it.readBytes() }
        }
        retroView = GLRetroView(this, data).apply {
            isFocusable = false
            isFocusableInTouchMode = false
        }
        lifecycle.addObserver(retroView)
        setUpDualScreen()
        // Runs after the view's own resume handler: keeps the game paused while the menu is open.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) { if (menuOpen) pauseEmulation() }
            override fun onPause(owner: LifecycleOwner) { persist() }
        })

        overlay = OverlayController(settings.autoHideSeconds * 1000L, settings.showControlsWhenPadConnected)
        pad = VirtualGamepadView(this).apply {
            style = platform.pad
            scale = settings.controlsScale
            haptics = settings.haptics
            listener = this@GameActivity
        }
        overlay.start(isGamepadConnected())

        lifecycleScope.launch {
            retroView.getGLRetroErrors().collect { code ->
                errorMessage = when (code) {
                    GLRetroView.ERROR_LOAD_LIBRARY -> "The ${platform.core} core could not be loaded on this device."
                    GLRetroView.ERROR_LOAD_GAME -> File(romPath).let { f ->
                        "The emulator could not open ${f.name} (${if (f.exists()) com.rommdroid.ui.screens.humanSize(f.length()) else "file missing"}). " +
                            "It may be damaged, or a format the ${platform.core} core doesn't support."
                    }
                    GLRetroView.ERROR_GL_NOT_COMPATIBLE -> "This device's graphics driver is not compatible with the ${platform.core} core."
                    else -> "The emulator stopped unexpectedly (error $code)."
                }
                errorLog = withContext(Dispatchers.IO) { coreLog() }
            }
        }
        lifecycleScope.launch {
            retroView.getGLRetroEvents().first { it is GLRetroView.GLRetroEvents.FrameRendered }
            val auto = files.stateFile(game, 0)
            val handoff = intent.getStringExtra(EXTRA_HANDOFF)?.let(::File)
            if (handoff != null && handoff.exists()) {
                // Just moved from the other screen: carry on from that exact moment.
                runCatching { retroView.unserializeState(handoff.readBytes()) }
                handoff.delete()
                showToast("Moved to this screen")
            } else if (settings.autoSaveState && auto.exists()) {
                runCatching { retroView.unserializeState(auto.readBytes()) }
                showToast("Resumed where you left off")
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (menuOpen) closeMenu() else openMenu() }
        })

        GameSession.active.value = true
        setContent { RomMDroidTheme { GameScreen() } }
        // Open the second-screen window once this one is attached.
        dual?.presentation?.let { p -> window.decorView.post { runCatching { p.show() }.onFailure { showToast("Couldn't use the second screen") } } }
    }

    // ---------- Nintendo DS on two screens ----------

    private class Dual(val other: Display, val mainSlice: ScreenSliceView, val secondSlice: ScreenSliceView, val presentation: DsSecondScreen, val mirror: FrameMirror)
    private var dual: Dual? = null
    private var touchDownTime = 0L
    private var touching = false

    private fun currentDisplayId(): Int =
        if (Build.VERSION.SDK_INT >= 30) display?.displayId ?: Display.DEFAULT_DISPLAY else @Suppress("DEPRECATION") windowManager.defaultDisplay.displayId

    /** Screen shapes of this game's console when split across two displays (DS or 3DS), else null. */
    private fun dualGeometry(): DualGeometry? = when {
        !settings.dsDualScreen -> null
        game.platformId == "nds" && game.platform?.core == "melonds" -> DualGeometry.DS
        game.platformId == "3ds" && game.platform?.core == "citra" -> DualGeometry.N3DS
        else -> null
    }

    private fun wantsDual(): Boolean = dualGeometry() != null

    private fun setUpDualScreen() {
        if (!wantsDual()) return
        val other = Displays.others(this, currentDisplayId()).firstOrNull() ?: return
        val swap = settings.dsSwapScreens
        val smooth = settings.shader == ShaderChoice.SMOOTH
        // Top screen here and the touch screen on the other display (or the other way round when swapped).
        val geometry = dualGeometry()!!
        val mainSlice = ScreenSliceView(this, bottomHalf = swap, smooth = smooth, geometry = geometry)
        val secondSlice = ScreenSliceView(this, bottomHalf = !swap, smooth = smooth, geometry = geometry)
        (if (swap) mainSlice else secondSlice).onTouchFrame = ::forwardTouch
        retroView.holder.setFixedSize(geometry.bufferW, geometry.bufferH)
        val mirror = FrameMirror(retroView, geometry) { bmp -> mainSlice.show(bmp); secondSlice.show(bmp) }
        dual = Dual(other, mainSlice, secondSlice, DsSecondScreen(this, other, secondSlice), mirror)
        lifecycleScope.launch {
            retroView.getGLRetroEvents().collect { if (it is GLRetroView.GLRetroEvents.FrameRendered) mirror.capture() }
        }
        showToast(if (swap) "Top screen on the second display" else "Touch screen on the second display")
    }

    /** A touch on the DS touch-screen view, as fractions of the stacked frame. */
    private fun forwardTouch(action: Int, fx: Float, fy: Float) {
        if (action == MotionEvent.ACTION_UP) {
            if (!touching) return
            touching = false
            frameTouchEvent(retroView, MotionEvent.ACTION_UP, 0f, 0f, touchDownTime).also { retroView.onTouchEvent(it); it.recycle() }
            return
        }
        val first = !touching
        if (first) { touching = true; touchDownTime = android.os.SystemClock.uptimeMillis() }
        frameTouchEvent(retroView, if (first) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_MOVE, fx, fy, touchDownTime)
            .also { retroView.onTouchEvent(it); it.recycle() }
        overlay.onTouch()
    }

    // ---------- Compose UI ----------

    @Composable
    private fun GameScreen() {
        val mode by overlay.mode.collectAsStateWithLifecycle()
        val padAlpha by animateFloatAsState(
            when (mode) { OverlayController.Mode.VISIBLE -> settings.controlsOpacity; else -> 0f },
            tween(if (mode == OverlayController.Mode.VISIBLE) 150 else 600), label = "padAlpha",
        )
        val platform = game.platform!!
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val portrait = maxHeight > maxWidth
            val gameFraction = if (platform.pad == PadStyle.NDS || platform.pad == PadStyle.N3DS) 0.62f else 0.5f
            // One native container so touches that miss the controls fall through to the game (DS touch screen).
            val manual = mode == OverlayController.Mode.MANUAL_HIDDEN
            val gameHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) { (maxHeight * gameFraction).roundToPx() }
            val d = dual
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        if (d != null) {
                            // Dual screen: the game renders off to the side, under an opaque view showing this screen's half.
                            addView(retroView, FrameLayout.LayoutParams(dualGeometry()!!.bufferW / 2, dualGeometry()!!.bufferH / 2))
                            addView(d.mainSlice, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                        } else {
                            addView(retroView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                        }
                        addView(pad, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                    }
                },
                update = { root ->
                    val h = if (d != null) dualGeometry()!!.bufferH / 2 else if (portrait) gameHeightPx else FrameLayout.LayoutParams.MATCH_PARENT
                    (retroView.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                        if (lp.height != h) { lp.height = h; lp.gravity = android.view.Gravity.TOP; retroView.layoutParams = lp }
                    }
                    pad.visibility = if (manual) android.view.View.GONE else android.view.View.VISIBLE
                    pad.alpha = padAlpha.coerceAtLeast(0.001f)
                },
                modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            )
            // Top-centre: menu + hide/show controls
            val barAlpha = if (mode == OverlayController.Mode.VISIBLE) 1f else 0.25f
            Row(
                Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 6.dp).alpha(barAlpha)
                    .clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.45f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarButton(Icons.Filled.Menu, "Menu") { openMenu() }
                BarButton(if (mode == OverlayController.Mode.MANUAL_HIDDEN) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, "Toggle controls") {
                    pad.releaseAll(); overlay.toggleManual()
                    if (overlay.mode.value == OverlayController.Mode.MANUAL_HIDDEN) showToast("Controls hidden — tap the eye to bring them back")
                }
                if (fastForward) Icon(Icons.Filled.FastForward, null, tint = Color(0xFFFFC145), modifier = Modifier.padding(end = 10.dp).size(18.dp))
            }
            AnimatedVisibility(toast != null, Modifier.align(Alignment.TopCenter).padding(top = 64.dp), enter = fadeIn(), exit = fadeOut()) {
                Text(toast ?: "", fontFamily = LabelFont, fontSize = 13.sp, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 12.dp, vertical = 8.dp))
            }
            if (menuOpen) PauseMenu()
            errorMessage?.let { msg -> ErrorPanel(msg) }
        }
    }

    @Composable
    private fun BarButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
        Box(Modifier.size(44.dp).retroClickable(RoundedCornerShape(22.dp)) { onClick() }, contentAlignment = Alignment.Center) {
            Icon(icon, desc, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }

    @Composable
    private fun PauseMenu() {
        val accent = Color(game.platform!!.accent)
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)).safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF151724)).border(2.dp, accent, RoundedCornerShape(18.dp))
                    .verticalScroll(rememberScrollState()).padding(16.dp),
            ) {
                Text("PAUSED", fontFamily = PixelFont, fontSize = 16.sp, color = accent)
                Spacer(Modifier.height(4.dp))
                Text(game.title, color = Color.White, fontSize = 13.sp, maxLines = 1)
                Spacer(Modifier.height(14.dp))
                MenuItem(Icons.Filled.PlayArrow, "Resume", Modifier.focusRequester(first)) { closeMenu() }
                @Suppress("UNUSED_EXPRESSION") stateVersion
                Text("SAVE STATES", fontFamily = LabelFont, fontSize = 11.sp, color = Color(0xFF9A98B3), modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                (1..3).forEach { slot ->
                    val f = files.stateFile(game, slot)
                    val stamp = if (f.exists()) DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(f.lastModified())) else "empty"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MenuItem(Icons.Filled.Save, "Save $slot", Modifier.weight(1f), sub = stamp) { saveState(slot); closeMenu() }
                        MenuItem(Icons.Filled.Upload, "Load $slot", Modifier.weight(1f), enabled = f.exists()) { loadState(slot); closeMenu() }
                    }
                }
                Spacer(Modifier.height(8.dp))
                MenuItem(Icons.Filled.FastForward, if (fastForward) "Normal speed" else "Fast forward ×2") {
                    fastForward = !fastForward; retroView.frameSpeed = if (fastForward) 2 else 1; closeMenu()
                }
                MenuItem(Icons.Filled.Tv, "Screen filter: ${shader.label}") {
                    shader = ShaderChoice.entries[(shader.ordinal + 1) % ShaderChoice.entries.size]
                    retroView.shader = shaderFor(shader)
                }
                MenuItem(Icons.Filled.Gamepad, if (overlay.mode.value == OverlayController.Mode.MANUAL_HIDDEN) "Show touch controls" else "Hide touch controls") {
                    overlay.toggleManual(); closeMenu()
                }
                if (Displays.others(this@GameActivity, currentDisplayId()).isNotEmpty()) {
                    MenuItem(Icons.Filled.SwapVert, if (wantsDual()) "Swap the two screens" else "Move to the other screen",
                        sub = if (wantsDual()) null else "The screen it leaves goes black") { moveToOtherScreen() }
                }
                MenuItem(Icons.Filled.RestartAlt, "Restart game") { retroView.reset(); closeMenu() }
                MenuItem(Icons.AutoMirrored.Filled.ExitToApp, "Quit to launcher") { persist(); finish() }
            }
        }
    }

    @Composable
    private fun MenuItem(icon: ImageVector, label: String, modifier: Modifier = Modifier, sub: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
        Row(
            modifier.fillMaxWidth().padding(vertical = 3.dp).retroClickable(RoundedCornerShape(10.dp), Color(0xFF3EE6C1)) { if (enabled) onClick() }
                .background(Color(0xFF1E2133)).padding(horizontal = 12.dp, vertical = 11.dp).alpha(if (enabled) 1f else 0.4f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, color = Color.White, fontSize = 14.sp)
                if (sub != null) Text(sub, color = Color(0xFF9A98B3), fontSize = 11.sp)
            }
        }
    }

    @Composable
    private fun ErrorPanel(msg: String) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 420.dp).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("GAME OVER", fontFamily = PixelFont, fontSize = 18.sp, color = Color(0xFFFF5C8A))
                Spacer(Modifier.height(12.dp))
                Text(msg, color = Color.White, fontSize = 14.sp)
                if (errorLog.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("WHAT THE EMULATOR SAID", fontFamily = PixelFont, fontSize = 9.sp, color = Color(0xFF9A93B8))
                    Spacer(Modifier.height(6.dp))
                    Text(errorLog.joinToString("\n"), color = Color(0xFFD6D2E8), fontSize = 11.sp, lineHeight = 14.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).background(Color(0xFF15131F)).padding(8.dp).verticalScroll(rememberScrollState()))
                }
                Spacer(Modifier.height(20.dp))
                Box(Modifier.retroClickable { finish() }.focusable().background(Color(0xFF8C6CFF)).padding(horizontal = 24.dp, vertical = 12.dp)) {
                    Text("BACK", fontFamily = PixelFont, fontSize = 11.sp, color = Color.White)
                }
            }
        }
    }

    /** The core's last log lines from this app's own logcat, to show why a game didn't start. */
    private fun coreLog(): List<String> = runCatching {
        val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "400", "-v", "brief", "--pid=${android.os.Process.myPid()}"))
        p.inputStream.bufferedReader().readLines()
            .filter { it.contains("retro", true) || it.contains("pcsx", true) || it.contains("cdr", true) }
            .filter { !it.contains("Choreographer") }
            .map { it.substringAfter("): ", it).trim() }
            .filter { it.isNotBlank() }
            .takeLast(12)
    }.getOrDefault(emptyList())

    private fun showToast(msg: String) {
        toast = msg
        lifecycleScope.launch { kotlinx.coroutines.delay(2500); if (toast == msg) toast = null }
    }

    // ---------- Menu / pause ----------

    private fun openMenu() {
        if (menuOpen) return
        pad.releaseAll()
        menuOpen = true
        pauseEmulation()
    }

    private fun closeMenu() {
        menuOpen = false
        runCatching { LibretroDroid.resume(); retroView.onResume() }
        overlay.onTouch()
    }

    private fun pauseEmulation() = runCatching { retroView.onPause(); LibretroDroid.pause() }

    // ---------- Moving between screens ----------

    private var moveTo: Intent? = null
    private var black: BlackScreen? = null

    /**
     * Restarts the game on the other display from this exact moment (a hand-off save state), and
     * blacks out the screen it leaves. The game screen is a single instance, so the new one is only
     * started once this one has gone (see onDestroy).
     */
    private fun moveToOtherScreen() {
        val other = Displays.others(this, currentDisplayId()).firstOrNull() ?: return showToast("No other screen found")
        pauseEmulation()
        val handoff = File(cacheDir, "handoff.state")
        val ok = runCatching { retroView.serializeState().also { require(it.isNotEmpty()) }.let { handoff.writeBytes(it) } }.isSuccess
        persist()
        moveTo = Intent(intent).setClass(applicationContext, GameActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_TARGET_DISPLAY, other.displayId)
            .putExtra(EXTRA_BLACK_OTHER, true)
            .apply { if (ok) putExtra(EXTRA_HANDOFF, handoff.absolutePath) else removeExtra(EXTRA_HANDOFF) }
        finish()
    }

    /** After a move, black out the screen the game left (not for DS/3DS, which use both). */
    private fun showBlackIfMoved() {
        if (!intent.getBooleanExtra(EXTRA_BLACK_OTHER, false) || dual != null || black != null) return
        val other = Displays.others(this, currentDisplayId()).firstOrNull() ?: return
        black = BlackScreen(this, other).also { b -> runCatching { b.show() }.onFailure { black = null } }
    }

    override fun onStart() {
        super.onStart()
        window.decorView.post { showBlackIfMoved() }
    }

    override fun onStop() {
        // Don't leave the other screen black while the game is in the background.
        black?.let { runCatching { it.dismiss() } }
        black = null
        super.onStop()
    }

    // ---------- Saves ----------

    private fun persist() {
        if (errorMessage != null) return
        runCatching { retroView.serializeSRAM().takeIf { it.isNotEmpty() }?.let { files.sramFile(game).writeBytes(it) } }
        if (settings.autoSaveState && errorMessage == null) runCatching { writeState(0) }
    }

    private fun writeState(slot: Int) {
        val bytes = retroView.serializeState()
        if (bytes.isNotEmpty()) files.stateFile(game, slot).writeBytes(bytes)
    }

    private fun saveState(slot: Int) {
        runCatching { writeState(slot) }.onSuccess { showToast("Saved to slot $slot"); stateVersion++ }.onFailure { showToast("Could not save state") }
    }

    private fun loadState(slot: Int) {
        val f = files.stateFile(game, slot)
        val ok = f.exists() && runCatching { retroView.unserializeState(f.readBytes()) }.getOrDefault(false)
        showToast(if (ok) "Loaded slot $slot" else "Could not load slot $slot")
    }

    // ---------- Touch pad ----------

    override fun onPadKey(keyCode: Int, pressed: Boolean) {
        retroView.sendKeyEvent(if (pressed) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, keyCode, 0)
    }

    override fun onPadStick(source: Int, x: Float, y: Float) = retroView.sendMotionEvent(source, x, y, 0)

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!menuOpen && (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN)) overlay.onTouch()
        return super.dispatchTouchEvent(ev)
    }

    // ---------- Physical controllers ----------

    private fun isGamepadConnected(): Boolean = InputDevice.getDeviceIds().any { id ->
        InputDevice.getDevice(id)?.let { d -> !d.isVirtual && (d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD || d.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK) } == true
    }

    private fun isGamepadEvent(source: Int) =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
            source and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD

    private fun portFor(deviceId: Int): Int = ports.getOrPut(deviceId) { ports.size.coerceAtMost(3) }

    private fun mapFace(code: Int): Int {
        if (settings.faceLayout == FaceLayout.NINTENDO_LABELS) return code
        // Xbox-style pads report the bottom button as A; the RetroPad's bottom button is B.
        return when (code) {
            KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
            KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
            KeyEvent.KEYCODE_BUTTON_X -> KeyEvent.KEYCODE_BUTTON_Y
            KeyEvent.KEYCODE_BUTTON_Y -> KeyEvent.KEYCODE_BUTTON_X
            else -> code
        }
    }

    private val gameKeys = setOf(
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
    )

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (menuOpen || errorMessage != null) {
            // Let the controller drive the menu: B / Back resumes.
            if (menuOpen && event.action == KeyEvent.ACTION_UP && (code == KeyEvent.KEYCODE_BUTTON_MODE || (code == KeyEvent.KEYCODE_BUTTON_B && settings.faceLayout == FaceLayout.POSITIONAL))) { closeMenu(); return true }
            return super.dispatchKeyEvent(event)
        }
        if (!isGamepadEvent(event.source) && code !in setOf(KeyEvent.KEYCODE_BUTTON_MODE)) return super.dispatchKeyEvent(event)
        if (code == KeyEvent.KEYCODE_BUTTON_MODE || code == KeyEvent.KEYCODE_BACK && event.source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) {
            if (event.action == KeyEvent.ACTION_UP) openMenu()
            return true
        }
        if (code !in gameKeys) return super.dispatchKeyEvent(event)
        overlay.onPhysicalInput()
        val port = portFor(event.deviceId)
        val mapped = mapFace(code)
        val held = heldKeys.getOrPut(port) { mutableSetOf() }
        if (event.action == KeyEvent.ACTION_DOWN) held += mapped else held -= mapped
        if (event.action == KeyEvent.ACTION_DOWN && KeyEvent.KEYCODE_BUTTON_START in held && KeyEvent.KEYCODE_BUTTON_SELECT in held) {
            retroView.sendKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_START, port)
            retroView.sendKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_SELECT, port)
            held.clear()
            openMenu()
            return true
        }
        if (event.repeatCount == 0) retroView.sendKeyEvent(event.action, mapped, port)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (menuOpen || !isGamepadEvent(event.source) || event.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(event)
        val port = portFor(event.deviceId)
        val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val lx = event.getAxisValue(MotionEvent.AXIS_X)
        val ly = event.getAxisValue(MotionEvent.AXIS_Y)
        val rx = event.getAxisValue(MotionEvent.AXIS_Z)
        val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
        if (abs(hx) > 0.5f || abs(hy) > 0.5f || abs(lx) > 0.3f || abs(ly) > 0.3f || abs(rx) > 0.3f || abs(ry) > 0.3f) overlay.onPhysicalInput()

        val analogPlatform = game.platform?.pad == PadStyle.N64 || game.platform?.pad == PadStyle.PSX || game.platform?.pad == PadStyle.N3DS
        if (!analogPlatform && hx == 0f && hy == 0f) {
            // 2D systems: the left stick also drives the D-pad.
            val sx = if (abs(lx) > 0.5f) lx else 0f
            val sy = if (abs(ly) > 0.5f) ly else 0f
            retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, sx, sy, port)
        } else {
            retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, hx, hy, port)
        }
        retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, lx, ly, port)
        retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, rx, ry, port)

        // Analog triggers -> L2 / R2
        val lt = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val rt = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
        val t = triggerState.getOrPut(port) { BooleanArray(2) }
        if ((lt > 0.5f) != t[0]) { t[0] = lt > 0.5f; retroView.sendKeyEvent(if (t[0]) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_L2, port) }
        if ((rt > 0.5f) != t[1]) { t[1] = rt > 0.5f; retroView.sendKeyEvent(if (t[1]) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_R2, port) }
        return true
    }

    // ---------- Core setup ----------

    private fun shaderFor(s: ShaderChoice): ShaderConfig = when (s) {
        ShaderChoice.SHARP -> ShaderConfig.Sharp
        ShaderChoice.CRT -> ShaderConfig.CRT
        ShaderChoice.LCD -> ShaderConfig.LCD
        ShaderChoice.SMOOTH -> ShaderConfig.Default
    }

    private fun coreVariables(): Array<Variable> = when (game.platform?.core) {
        "melonds" -> if (wantsDual() && Displays.others(this, currentDisplayId()).isNotEmpty())
            arrayOf(Variable("melonds_touch_mode", "Touch"), Variable("melonds_screen_layout", "Top/Bottom"), Variable("melonds_screen_gap", "0"))
            else arrayOf(Variable("melonds_touch_mode", "Touch"), Variable("melonds_screen_layout", "Top/Bottom"))
        // Citra (3DS): touches act as the stylus; split across displays it draws top/bottom, otherwise
        // a big top screen beside a small touch screen in landscape, stacked when held upright.
        "citra" -> {
            val split = wantsDual() && Displays.others(this, currentDisplayId()).isNotEmpty()
            val portrait = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
            arrayOf(
                Variable("citra_touch_touchscreen", "enabled"),
                Variable("citra_mouse_touchscreen", "disabled"),
                Variable("citra_layout_option", if (split || portrait) "Default Top-Bottom Screen" else "Large Screen, Small Screen"),
                Variable("citra_resolution_factor", "2x"),
                Variable("citra_use_hw_shader_cache", "enabled"),
            )
        }
        "desmume" -> arrayOf(Variable("desmume_pointer_type", "touch"))
        "genesis_plus_gx" -> arrayOf(Variable("genesis_plus_gx_bram", "per game"))
        "pcsx_rearmed" -> arrayOf(Variable("pcsx_rearmed_drc", "enabled"))
        else -> emptyArray()
    }

    override fun onDestroy() {
        dual?.presentation?.let { runCatching { it.dismiss() } }
        overlay.dispose()
        black?.let { runCatching { it.dismiss() } }
        super.onDestroy()
        val next = moveTo
        if (next != null) {
            // Keep the BIOS launch folder: the moved game still uses it.
            applicationContext.startActivity(next, Displays.launchOptions(next.getIntExtra(EXTRA_TARGET_DISPLAY, -1)))
            return
        }
        GameSession.active.value = false
        // Put anything the core saved in a picked-BIOS launch folder back into the real one.
        if (isFinishing && intent.hasExtra(EXTRA_SYSTEM)) runCatching { com.rommdroid.data.BiosChoice.restore(files.runSystemDir, files.systemDir) }
    }

    companion object {
        private const val EXTRA_GAME = "game"
        private const val EXTRA_ROM = "rom"
        private const val EXTRA_CORE = "core"
        private const val EXTRA_SYSTEM = "system"
        private const val EXTRA_HANDOFF = "handoff_state"
        private const val EXTRA_BLACK_OTHER = "black_other"
        private const val EXTRA_TARGET_DISPLAY = "target_display"

        fun intent(ctx: Context, game: Game, romPath: String, corePath: String, systemDir: String? = null) = Intent(ctx, GameActivity::class.java)
            .putExtra(EXTRA_GAME, Json.encodeToString(Game.serializer(), game))
            .putExtra(EXTRA_ROM, romPath)
            .putExtra(EXTRA_CORE, corePath)
            .apply { if (systemDir != null) putExtra(EXTRA_SYSTEM, systemDir) }

        @Suppress("unused") private fun touch(f: File) = f
    }
}
