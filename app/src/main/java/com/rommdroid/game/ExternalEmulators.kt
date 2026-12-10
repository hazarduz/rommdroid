package com.rommdroid.game

import android.app.Activity
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.rommdroid.data.Platform

/**
 * Standalone emulator apps and how each one is told to start a game, taken from ES-DE's Android
 * configuration (resources/systems/android). A game is handed over as a content:// URI with read
 * permission, either as the Intent's data or in the named extra.
 */
data class EmulatorApp(
    val name: String,
    /** "package/activity" (an activity starting with "." is relative to the package). Tried in order. */
    val components: List<String>,
    val action: String = Intent.ACTION_VIEW,
    val category: String? = null,
    /** Extra that carries the game URI; null = pass it as the Intent's data. */
    val uriExtra: String? = null,
    val clearTask: Boolean = false,
    /** Where to get it, for the "no emulator installed" message. */
    val getFrom: String,
)

object ExternalEmulators {
    private val DOLPHIN = EmulatorApp(
        "Dolphin", listOf("org.dolphinemu.dolphinemu/.ui.main.TvMainActivity"), Intent.ACTION_MAIN,
        category = "android.intent.category.LEANBACK_LAUNCHER", uriExtra = "AutoStartFile", getFrom = "Play Store or dolphin-emu.org",
    )
    private val NETHERSX2 = EmulatorApp(
        "NetherSX2", listOf("xyz.aethersx2.android/.EmulationActivity", "xyz.aethersx2.tturnip/xyz.aethersx2.android.EmulationActivity"), Intent.ACTION_MAIN,
        uriExtra = "bootPath", clearTask = true, getFrom = "github.com/Trixarian/NetherSX2-patch",
    )
    private val APS3E = EmulatorApp(
        "aPS3e", listOf("aenu.aps3e.premium/aenu.aps3e.EmulatorActivity", "aenu.aps3e/aenu.aps3e.EmulatorActivity"),
        "aenu.intent.action.APS3E", uriExtra = "iso_uri", getFrom = "Play Store or github.com/aenu1/aps3e",
    )
    private val PPSSPP = EmulatorApp(
        "PPSSPP", listOf("org.ppsspp.ppssppgold/org.ppsspp.ppsspp.PpssppActivity", "org.ppsspp.ppsspp/.PpssppActivity"),
        category = Intent.CATEGORY_DEFAULT, getFrom = "Play Store or ppsspp.org",
    )
    private val FLYCAST = EmulatorApp(
        "Flycast", listOf("com.flycast.emulator/com.flycast.emulator.MainActivity", "com.flycast.emulator/com.reicast.emulator.MainActivity"),
        getFrom = "Play Store or github.com/flyinghead/flycast",
    )
    private val REDREAM = EmulatorApp("Redream", listOf("io.recompiled.redream/.MainActivity"), getFrom = "Play Store or redream.io")
    private val YABA = EmulatorApp(
        "Yaba Sanshiro 2", listOf("org.devmiyax.yabasanshioro2.pro/org.uoyabause.android.Yabause", "org.devmiyax.yabasanshioro2/org.uoyabause.android.Yabause"),
        uriExtra = "org.uoyabause.android.FileNameUri", clearTask = true, getFrom = "Play Store",
    )
    private val KENJINX = EmulatorApp(
        "Kenji-NX", listOf("org.kenjinx.android/.MainActivity"), "org.kenjinx.android.LAUNCH_GAME",
        uriExtra = "bootPath", getFrom = "the Kenji-NX project page",
    )
    private val CEMU = EmulatorApp(
        "Cemu", listOf("info.cemu.cemu/info.cemu.cemu.emulation.EmulationActivity", "info.cemu.Cemu/info.cemu.Cemu.emulation.EmulationActivity"),
        action = Intent.ACTION_MAIN, getFrom = "github.com/SSimco/Cemu",
    )
    private val AZAHAR = EmulatorApp(
        "Azahar", listOf("org.azahar_emu.azahar/org.citra.citra_emu.activities.EmulationActivity", "io.github.lime3ds.android/org.citra.citra_emu.activities.EmulationActivity"),
        action = Intent.ACTION_MAIN, clearTask = true, getFrom = "Play Store or azahar-emu.org",
    )

    /** Emulator apps per system, best first. */
    private val bySystem: Map<String, List<EmulatorApp>> = mapOf(
        "gc" to listOf(DOLPHIN), "wii" to listOf(DOLPHIN),
        "ps2" to listOf(NETHERSX2),
        "ps3" to listOf(APS3E),
        "psp" to listOf(PPSSPP),
        "dc" to listOf(FLYCAST, REDREAM),
        "saturn" to listOf(YABA),
        "switch" to listOf(KENJINX),
        "wiiu" to listOf(CEMU),
        "3ds" to listOf(AZAHAR),
    )

    /** Every package RomMDroid looks for (also declared in the manifest's <queries>). */
    val packages: Set<String> get() = bySystem.values.flatten().flatMap { it.components.map { c -> c.substringBefore('/') } }.toSet()

    fun appsFor(p: Platform): List<EmulatorApp> = bySystem[p.id].orEmpty()

    private fun isInstalled(context: Context, pkg: String) =
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    /** The first known emulator app for [p] that's installed, with the component to start. */
    fun installed(context: Context, p: Platform): Pair<EmulatorApp, ComponentName>? {
        for (app in appsFor(p)) for (c in app.components) {
            val pkg = c.substringBefore('/')
            if (!isInstalled(context, pkg)) continue
            val cls = c.substringAfter('/').let { if (it.startsWith(".")) pkg + it else it }
            return app to ComponentName(pkg, cls)
        }
        return null
    }

    /** One line for the game page: which app it'll open in, or which one to install. */
    fun describe(context: Context, p: Platform): String {
        installed(context, p)?.let { return "${it.first.name} (installed)" }
        val apps = appsFor(p)
        return if (apps.isEmpty()) "An emulator app you choose" else "${apps.first().name} — not installed (get it from ${apps.first().getFrom})"
    }

    /** The Intent that starts [uri] in [app]. */
    fun intent(app: EmulatorApp, component: ComponentName, uri: Uri): Intent = Intent(app.action).apply {
        this.component = component
        app.category?.let { addCategory(it) }
        if (app.uriExtra != null) putExtra(app.uriExtra, uri.toString()) else data = uri
        // Lets the emulator read the file, whether it's passed as data or in an extra.
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (app.clearTask) addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    /**
     * Opens the game in its system's emulator app if one is installed; otherwise shows Android's
     * "Open with" chooser. Throws with a helpful message when nothing can open it.
     */
    fun launch(activity: Activity, p: Platform, uri: Uri, options: Bundle?) {
        installed(activity, p)?.let { (app, component) ->
            activity.startActivity(intent(app, component, uri), options)
            return
        }
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/octet-stream")
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        if (view.resolveActivity(activity.packageManager) == null) {
            val suggestion = appsFor(p).firstOrNull()
            throw IllegalStateException(
                if (suggestion != null) "No ${p.name} emulator is installed. Install ${suggestion.name} (${suggestion.getFrom}) and try again."
                else "No installed app can open ${p.name} games. Install an emulator for it and try again.",
            )
        }
        activity.startActivity(Intent.createChooser(view, "Play with…"), options)
    }
}
