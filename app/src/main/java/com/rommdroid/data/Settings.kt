package com.rommdroid.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class FaceLayout { POSITIONAL, NINTENDO_LABELS }

enum class ShaderChoice(val label: String) { SHARP("Sharp"), CRT("CRT scanlines"), LCD("Handheld LCD"), SMOOTH("Smooth") }

data class SettingsState(
    val rommUrl: String = "",
    val rommUser: String = "",
    val rommPassword: String = "",
    val romFolders: List<String> = emptyList(),
    val autoHideSeconds: Int = 10,
    val controlsOpacity: Float = 0.75f,
    val controlsScale: Float = 1.0f,
    val haptics: Boolean = true,
    val showControlsWhenPadConnected: Boolean = false,
    val faceLayout: FaceLayout = FaceLayout.POSITIONAL,
    val shader: ShaderChoice = ShaderChoice.SHARP,
    val autoSaveState: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    /** Save RomM cover art on the device and use RomM's info. */
    val rommMetadata: Boolean = true,
    /** Give local games the artwork and info of the same game in RomM. */
    val matchLocal: Boolean = true,
    /** Hand games to the installed RetroArch app instead of the built-in emulator. */
    val useRetroArch: Boolean = false,
    /** Start games on the device's second screen (e.g. the AYN Thor's bottom screen). */
    val playOnSecondScreen: Boolean = false,
    /** Nintendo DS: top screen on one display, touch screen on the other. */
    val dsDualScreen: Boolean = true,
    /** Nintendo DS: swap which display shows which screen. */
    val dsSwapScreens: Boolean = false,
    /** Show game / system info on the second screen while browsing. */
    val companionScreen: Boolean = true,
    /** Home screen: section order (HomeSection names) and hidden sections. */
    val homeOrder: List<String> = emptyList(),
    val homeHidden: Set<String> = emptySet(),
    /** Home sections folded down to their title bar. */
    val homeCollapsed: Set<String> = emptySet(),
    /** Fetch a system's BIOS from RomM automatically before playing. */
    val autoBios: Boolean = true,
    /** BIOS picked per system ("p:<platformId>") or per game ("g:<gameKey>"): a file name, or [BiosChoice.AUTO]. */
    val biosChoices: Map<String, String> = emptyMap(),
    /** platformId -> true for built-in core, false for external app. Missing = platform default. */
    val builtInOverrides: Map<String, Boolean> = emptyMap(),
    val onboarded: Boolean = false,
) {
    val rommConfigured get() = rommUrl.isNotBlank() && rommUser.isNotBlank()
    val homeLayout: List<HomeSection> get() = HomeSection.resolve(homeOrder)
    val homeHiddenSections: Set<HomeSection> get() = HomeSection.entries.filter { it.name in homeHidden }.toSet()
    val homeCollapsedSections: Set<HomeSection> get() = HomeSection.entries.filter { it.name in homeCollapsed }.toSet()

    /** Moves a Home section [by] places among the visible ones. */
    fun moveHomeSection(section: HomeSection, by: Int): SettingsState {
        val order = homeLayout.toMutableList()
        val visible = order.filter { it.name !in homeHidden }
        val vi = visible.indexOf(section)
        val target = visible.getOrNull(vi + by) ?: return this
        order.remove(section)
        val ti = order.indexOf(target)
        order.add(if (by > 0) ti + 1 else ti, section)
        return copy(homeOrder = order.map { it.name })
    }
    fun useBuiltIn(p: Platform) = p.core != null && (builtInOverrides[p.id] ?: p.builtInByDefault)
}

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("rommdroid", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(load())
    val state: StateFlow<SettingsState> = _state.asStateFlow()
    val value get() = _state.value

    private fun load(): SettingsState = SettingsState(
        rommUrl = prefs.getString("romm_url", "") ?: "",
        rommUser = prefs.getString("romm_user", "") ?: "",
        rommPassword = prefs.getString("romm_password", "") ?: "",
        romFolders = prefs.getStringSet("rom_folders", emptySet())?.toList()?.sorted() ?: emptyList(),
        autoHideSeconds = prefs.getInt("auto_hide", 10),
        controlsOpacity = prefs.getFloat("controls_opacity", 0.75f),
        controlsScale = prefs.getFloat("controls_scale", 1.0f),
        haptics = prefs.getBoolean("haptics", true),
        showControlsWhenPadConnected = prefs.getBoolean("show_with_pad", false),
        faceLayout = runCatching { FaceLayout.valueOf(prefs.getString("face_layout", null)!!) }.getOrDefault(FaceLayout.POSITIONAL),
        shader = runCatching { ShaderChoice.valueOf(prefs.getString("shader", null)!!) }.getOrDefault(ShaderChoice.SHARP),
        autoSaveState = prefs.getBoolean("auto_save_state", true),
        wifiOnlyDownloads = prefs.getBoolean("wifi_only", false),
        rommMetadata = prefs.getBoolean("romm_metadata", true),
        matchLocal = prefs.getBoolean("match_local", true),
        useRetroArch = prefs.getBoolean("use_retroarch", false),
        playOnSecondScreen = prefs.getBoolean("play_on_second", false),
        dsDualScreen = prefs.getBoolean("ds_dual", true),
        dsSwapScreens = prefs.getBoolean("ds_swap", false),
        companionScreen = prefs.getBoolean("companion_screen", true),
        homeOrder = prefs.getString("home_order", "")!!.split(',').filter { it.isNotBlank() },
        homeHidden = prefs.getStringSet("home_hidden", emptySet())!!.toSet(),
        homeCollapsed = prefs.getStringSet("home_collapsed", emptySet())!!.toSet(),
        autoBios = prefs.getBoolean("auto_bios", true),
        biosChoices = runCatching {
            json.decodeFromString<Map<String, String>>(prefs.getString("bios_choices", "{}")!!)
        }.getOrDefault(emptyMap()),
        builtInOverrides = runCatching {
            json.decodeFromString<Map<String, Boolean>>(prefs.getString("builtin_overrides", "{}")!!)
        }.getOrDefault(emptyMap()),
        onboarded = prefs.getBoolean("onboarded", false),
    )

    fun update(block: (SettingsState) -> SettingsState) {
        val s = block(_state.value)
        prefs.edit()
            .putString("romm_url", s.rommUrl.trim().trimEnd('/'))
            .putString("romm_user", s.rommUser.trim())
            .putString("romm_password", s.rommPassword)
            .putStringSet("rom_folders", s.romFolders.toSet())
            .putInt("auto_hide", s.autoHideSeconds)
            .putFloat("controls_opacity", s.controlsOpacity)
            .putFloat("controls_scale", s.controlsScale)
            .putBoolean("haptics", s.haptics)
            .putBoolean("show_with_pad", s.showControlsWhenPadConnected)
            .putString("face_layout", s.faceLayout.name)
            .putString("shader", s.shader.name)
            .putBoolean("auto_save_state", s.autoSaveState)
            .putBoolean("wifi_only", s.wifiOnlyDownloads)
            .putBoolean("romm_metadata", s.rommMetadata)
            .putBoolean("match_local", s.matchLocal)
            .putBoolean("use_retroarch", s.useRetroArch)
            .putBoolean("play_on_second", s.playOnSecondScreen)
            .putBoolean("ds_dual", s.dsDualScreen)
            .putBoolean("ds_swap", s.dsSwapScreens)
            .putBoolean("companion_screen", s.companionScreen)
            .putString("home_order", s.homeOrder.joinToString(","))
            .putStringSet("home_hidden", s.homeHidden)
            .putStringSet("home_collapsed", s.homeCollapsed)
            .putBoolean("auto_bios", s.autoBios)
            .putString("bios_choices", json.encodeToString(s.biosChoices))
            .putString("builtin_overrides", json.encodeToString(s.builtInOverrides))
            .putBoolean("onboarded", s.onboarded)
            .apply()
        _state.value = s.copy(rommUrl = s.rommUrl.trim().trimEnd('/'), rommUser = s.rommUser.trim())
    }
}
