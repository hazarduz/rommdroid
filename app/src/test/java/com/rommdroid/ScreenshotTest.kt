package com.rommdroid

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.rommdroid.data.ConnectionState
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.LibraryState
import com.rommdroid.data.PadStyle
import com.rommdroid.data.Platforms
import com.rommdroid.data.RecentEntry
import com.rommdroid.data.SettingsState
import com.rommdroid.game.VirtualGamepadView
import com.rommdroid.ui.LaunchCard
import com.rommdroid.ui.LaunchState
import com.rommdroid.ui.components.retroBackdrop
import com.rommdroid.ui.screens.GameDetailScreen
import com.rommdroid.ui.screens.HomeScreen
import com.rommdroid.ui.screens.OnboardingScreen
import com.rommdroid.ui.screens.PlatformScreen
import com.rommdroid.ui.screens.SearchScreen
import com.rommdroid.ui.screens.SettingsScreen
import com.rommdroid.ui.screens.SystemsScreen
import com.rommdroid.ui.theme.RomMDroidTheme
import com.rommdroid.ui.theme.Retro
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the real Compose screens with sample data into docs/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }

    private fun g(title: String, p: String, src: GameSource = GameSource.ROMM, year: Int? = null, summary: String? = null, genres: List<String> = emptyList(), region: String? = "USA") = Game(
        key = "${src.name}:$p:$title", title = title, platformId = p, source = src, fileName = "$title.${Platforms.byId(p)!!.extensions.firstOrNull() ?: "chd"}",
        sizeBytes = (title.length * 131_072L), rommId = title.length * 7, year = year, summary = summary, genres = genres, regions = listOfNotNull(region),
    )

    private val games = listOf(
        g("Pixel Quest", "gb", year = 1991), g("Lunar Courier", "gb", GameSource.LOCAL, 1993), g("Mole Patrol", "gb", year = 1990),
        g("Tiny Knights DX", "gbc", year = 1999), g("Garden Hero", "gbc", GameSource.LOCAL, 2000),
        g("Neon Rally", "md", year = 1992), g("Blast Cadets", "md", GameSource.LOCAL, 1993), g("Harbor Ninja", "md", year = 1991),
        g("Sky Pirates", "sms", year = 1988), g("Crystal Maze", "sms", GameSource.LOCAL, 1989),
        g("Starfall Tactics", "gba", year = 2003), g("Comet Kart", "gba", GameSource.LOCAL, 2002), g("Robo Garden", "gba", year = 2004),
        g("Stylus Detectives", "nds", year = 2007), g("Twin Screen Golf", "nds", GameSource.LOCAL, 2006).copy(matchedRommId = 31, developer = "Fairway Lab", players = "1-4", rating = 76f,
            summary = "Tap to swing on the lower screen and watch the ball fly on the top one. Eighteen holes across six islands."),
        g("Pocket Ranger 3D", "3ds", year = 2014),
        g("Midnight Circuit", "psx", year = 1997, genres = listOf("Racing", "Arcade"),
            summary = "Tear through neon-lit city streets after dark in this arcade racer. Twelve tracks, split-screen duels and a soundtrack of pounding synth make every lap feel like the final one.").copy(
            developer = "Afterglow Works", publisher = "Northpaw Games", players = "1-2", rating = 84f, franchise = "Circuit",
            screenshots = listOf("a", "b", "c")),
        g("Echoes of Aster", "psx", GameSource.LOCAL, 1999), g("Tower Diver", "psx", year = 1998),
        g("Valley Story", "snes", year = 1994), g("Ninja Twins", "nes", GameSource.LOCAL, 1988),
    )
    private val recents = listOf("Midnight Circuit", "Starfall Tactics", "Pixel Quest", "Neon Rally", "Stylus Detectives", "Sky Pirates").mapIndexed { i, t ->
        RecentEntry(games.first { it.title == t }, 1_000_000L - i)
    }
    private val lib = LibraryState(
        local = games.filter { it.source == GameSource.LOCAL },
        romm = games.filter { it.source == GameSource.ROMM },
        rommRecent = games.filter { it.source == GameSource.ROMM }.shuffled(java.util.Random(4)).take(8),
        recents = recents,
        connection = ConnectionState.Connected("4.4.0", "player1"),
        downloaded = setOf(games.first { it.title == "Starfall Tactics" }.key, games.first { it.title == "Pixel Quest" }.key),
        downloadedGames = listOf(games.first { it.title == "Starfall Tactics" }, games.first { it.title == "Pixel Quest" }),
        downloadedBytes = 9_437_184,
        downloads = mapOf(games.first { it.title == "Mole Patrol" }.key to 0.42f),
    )
    private val settings = SettingsState(rommUrl = "http://192.168.1.20:8080", rommUser = "player1", rommPassword = "secret", romFolders = listOf("content://com.android.externalstorage.documents/tree/primary%3ARoms"), onboarded = true)

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { RomMDroidTheme { content() } }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Phone(route: String, content: @Composable () -> Unit) {
        Scaffold(containerColor = Retro.Night, bottomBar = { BottomNav(route) {} }) { pad ->
            Box(Modifier.fillMaxSize().retroBackdrop().padding(pad)) { content() }
        }
    }

    @Test fun home() = shot("01_home") { Phone("home") { HomeScreen(lib, {}, {}, {}, {}, {}, {}) } }
    @Test fun homeWithUpdate() = shot("18_home_update_available") {
        Phone("home") {
            HomeScreen(lib, {}, {}, {}, {}, {}, {}, banner = {
                com.rommdroid.ui.UpdateBanner(com.rommdroid.update.UpdateState.Available(RELEASE), null, {}, {}, {})
            })
        }
    }
    @Test fun updatePrompt() = shot("21_update_prompt") {
        Phone("home") { HomeScreen(lib, {}, {}, {}, {}, {}, {}) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).padding(28.dp), contentAlignment = Alignment.Center) {
            com.rommdroid.ui.UpdatePromptCard(com.rommdroid.update.UpdateState.Available(RELEASE), RELEASE, {}, {}, {})
        }
    }
    private val raProfile = com.rommdroid.ra.RaProfile("player1", "https://example.invalid/a.png", 12450, 310, 30120)
    private val raState = com.rommdroid.ra.RaState(
        user = "player1", signedIn = true, profile = raProfile,
        progress = mapOf(
            11 to com.rommdroid.ra.RaProgress(11, "Starfall Tactics", 40, 12, 12, null),
            12 to com.rommdroid.ra.RaProgress(12, "Pixel Quest", 25, 25, 25, "mastered"),
            13 to com.rommdroid.ra.RaProgress(13, "Midnight Circuit", 30, 9, 0, null),
        ),
    )
    private val raLib get() = lib.copy(
        romm = lib.romm.map { when (it.title) { "Starfall Tactics" -> it.copy(raId = 11); "Pixel Quest" -> it.copy(raId = 12); "Midnight Circuit" -> it.copy(raId = 13); else -> it } },
        recents = lib.recents.map { r -> when (r.game.title) { "Starfall Tactics" -> r.copy(game = r.game.copy(raId = 11)); "Pixel Quest" -> r.copy(game = r.game.copy(raId = 12)); "Midnight Circuit" -> r.copy(game = r.game.copy(raId = 13)); else -> r } },
    )
    private fun ach(id: Int, t: String, d: String, pts: Int, earned: String? = null, hc: Boolean = false) =
        com.rommdroid.ra.RaAchievement(id, t, d, pts, "https://example.invalid/b$id.png", "https://example.invalid/b${id}_lock.png",
            earnedAt = earned, earnedHardcoreAt = if (hc) earned else null, order = id)
    private val raGame = com.rommdroid.ra.RaGame(13, "Midnight Circuit", "PlayStation", null, 4821, listOf(
        ach(1, "Green Light", "Finish your first race", 5, "2026-11-28 21:04:11", hc = true),
        ach(2, "Night Owl", "Win a race on every midnight track", 25, "2026-11-30 22:41:09"),
        ach(3, "Drift King", "Drift for 10 seconds without touching a wall", 10),
        ach(4, "Untouchable", "Win the championship without a single collision", 50),
    ))

    @Test fun homeWithRetroAchievements() = shot("22_home_retroachievements") {
        androidx.compose.runtime.CompositionLocalProvider(com.rommdroid.ui.LocalRa provides raState) {
            Phone("home") { HomeScreen(raLib, {}, {}, {}, {}, {}, {}, raCard = { com.rommdroid.ui.RaProfileCard(raState) {} }) }
        }
    }
    @Test fun detailWithAchievements() = shot("23_game_achievements") {
        androidx.compose.runtime.CompositionLocalProvider(com.rommdroid.ui.LocalRa provides raState) {
            Box(Modifier.fillMaxSize().retroBackdrop()) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    com.rommdroid.ui.AchievementsSection(kotlinx.coroutines.flow.MutableStateFlow(com.rommdroid.ra.RaGameState.Loaded(raGame))) {}
                }
            }
        }
    }
    @Test fun settingsRetroAchievementsSignIn() = shot("24_settings_retroachievements") {
        Phone("settings") {
            Box(Modifier.padding(16.dp)) {
                com.rommdroid.ui.screens.Card("RetroAchievements", Retro.Amber) {
                    com.rommdroid.ui.RaSettings(com.rommdroid.ra.RaState(), { _, _ -> Result.success(raProfile) }, {}, {})
                }
            }
        }
    }
    @Test fun settingsRetroArch() = shot("25_settings_retroarch") {
        Phone("settings") {
            Box(Modifier.padding(16.dp)) {
                com.rommdroid.ui.screens.Card("RetroArch", Retro.Violet) {
                    com.rommdroid.ui.RetroArchSettings(settings.copy(useRetroArch = true), installed = true, onUpdate = {}, onGetRetroArch = {})
                }
            }
        }
    }
    @Test fun retroArchCheck() = shot("26_retroarch_check") {
        Phone("home") { HomeScreen(lib, {}, {}, {}, {}, {}, {}) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).padding(28.dp), contentAlignment = Alignment.Center) {
            com.rommdroid.ui.LaunchCard(com.rommdroid.ui.LaunchState.Confirm(games.first { it.title == "Pixel Quest" }, "Before you play",
                "RetroArch needs the Gambatte core for Game Boy: in RetroArch open Main Menu → Load Core → Download a Core → Gambatte. Without it RetroArch just shows a black screen.", "Play") {}) {}
        }
    }
    @Test fun settingsScreens() = shot("27_settings_screens") {
        Phone("settings") {
            Box(Modifier.padding(16.dp)) {
                com.rommdroid.ui.screens.Card("Screens", Retro.Mint) {
                    com.rommdroid.ui.ScreensSettings(settings, com.rommdroid.game.Displays.Info(2, "Secondary display", 1240, 1080)) {}
                }
            }
        }
    }
    private val sampleLists get() = com.rommdroid.data.ListsState(
        favourites = listOf("Midnight Circuit", "Pixel Quest", "Neon Rally", "Stylus Detectives").mapIndexed { i, t -> com.rommdroid.data.ListEntry(games.first { it.title == t }, 100L - i) },
        toPlay = listOf("Echoes of Aster", "Starfall Tactics", "Valley Story").mapIndexed { i, t -> com.rommdroid.data.ListEntry(games.first { it.title == t }, 100L - i) },
    )
    @Test fun homeWithLists() = shot("28_home_lists") {
        androidx.compose.runtime.CompositionLocalProvider(com.rommdroid.ui.LocalLists provides sampleLists) {
            Phone("home") {
                Box(Modifier.fillMaxSize()) {
                    HomeScreen(lib, {}, {}, {}, {}, {}, {}, lists = sampleLists)
                }
            }
        }
    }
    @Test fun favouritesScreen() = shot("29_favourites") {
        androidx.compose.runtime.CompositionLocalProvider(com.rommdroid.ui.LocalLists provides sampleLists) {
            Phone("x") { com.rommdroid.ui.ListScreen(com.rommdroid.data.GameList.FAVOURITES, sampleLists, lib, {}, {}, {}, {}) }
        }
    }
    @Test fun addToPlayScreen() = shot("30_add_to_play") {
        Phone("x") { com.rommdroid.ui.AddGamesScreen(com.rommdroid.data.GameList.TO_PLAY, sampleLists, lib, {}) {} }
    }
    @Test fun detailWithListButtons() = shot("31_game_lists_buttons") {
        val game = games.first { it.title == "Midnight Circuit" }
        Box(Modifier.fillMaxSize().retroBackdrop()) {
            GameDetailScreen(game, lib, settings, {}, {}, {}, {}, {}, listButtons = { com.rommdroid.ui.ListButtons(game, sampleLists, {}) })
        }
    }
    @Test fun arrangeHome() = shot("32_arrange_home") {
        Phone("x") { com.rommdroid.ui.ArrangeHomeScreen(settings.copy(homeOrder = listOf("FAVOURITES", "CONTINUE", "TO_PLAY"), homeHidden = setOf("STATS", "NEW_ON_ROMM")), {}, {}) }
    }
    @Test fun downloadStopped() = shot("33_download_resume") {
        val game = games.first { it.title == "Neon Rally" }
        Box(Modifier.fillMaxSize().retroBackdrop()) {
            GameDetailScreen(game, lib.copy(downloads = emptyMap(), partial = mapOf(game.key to 0.47f),
                downloadErrors = mapOf(game.key to "Download stopped after 6 tries: unexpected end of stream. Tap Resume to carry on.")), settings, {}, {}, {}, {}, {})
        }
    }
    @Test fun homeCollapsed() = shot("34_home_collapsed") {
        androidx.compose.runtime.CompositionLocalProvider(com.rommdroid.ui.LocalLists provides sampleLists) {
            Phone("home") {
                HomeScreen(lib, {}, {}, {}, {}, {}, {}, lists = sampleLists,
                    layout = listOf(com.rommdroid.data.HomeSection.FAVOURITES, com.rommdroid.data.HomeSection.TO_PLAY, com.rommdroid.data.HomeSection.SYSTEMS, com.rommdroid.data.HomeSection.RECENT),
                    hidden = setOf(com.rommdroid.data.HomeSection.STATS, com.rommdroid.data.HomeSection.CONTINUE, com.rommdroid.data.HomeSection.LIST_SHORTCUTS),
                    collapsed = setOf(com.rommdroid.data.HomeSection.TO_PLAY, com.rommdroid.data.HomeSection.SYSTEMS))
            }
        }
    }
    @Test fun systemsAll() = shot("38_systems_all") {
        val extra = listOf(g("Sunshine Valley", "gc"), g("Shadow Circuit", "ps2"), g("Mountain Pass", "ps3"), g("Pocket Racer", "psp"), g("Neon Drift", "dc"))
        Phone("systems") { SystemsScreen(lib.copy(romm = lib.romm + extra)) {} }
    }
    @Test fun onDevice() = shot("19_on_this_device") { Phone("x") { com.rommdroid.ui.screens.OnDeviceScreen(lib, {}) {} } }
    @Test fun settingsUpdates() = shot("20_settings_updates") {
        Phone("settings") {
            Box(Modifier.padding(16.dp)) {
                com.rommdroid.ui.screens.Card("App updates", Retro.Mint) {
                    com.rommdroid.ui.UpdateSettings(com.rommdroid.update.UpdateState.Downloading(RELEASE, 0.58f), "0.3.0", "hazarduz/rommdroid", true, {}, {}, {}, {})
                }
            }
        }
    }
    private val RELEASE = com.rommdroid.update.AppRelease("0.4.0", "- Faster cover art sync\n- New CRT filter\n- Fixes for Game Boy saves", "https://example.invalid/RomMDroid.apk", 3_600_000, "")

    @Test fun systems() = shot("02_systems") { Phone("systems") { SystemsScreen(lib) {} } }
    @Test fun platformGb() = shot("03_platform_gameboy") { Phone("x") { PlatformScreen(Platforms.byId("gb")!!, lib, settings, null, {}, {}) } }
    @Test fun platformMd() = shot("04_platform_megadrive") { Phone("x") { PlatformScreen(Platforms.byId("md")!!, lib, settings, com.rommdroid.data.CoreManager.CoreState.Ready, {}, {}) } }
    @Test fun detailPsx() = shot("05_game_detail_ps1") {
        Box(Modifier.fillMaxSize().retroBackdrop()) { GameDetailScreen(games.first { it.title == "Midnight Circuit" }, lib, settings, {}, {}, {}, {}, {}) }
    }
    @Config(qualifiers = "w768dp-h432dp-land-xxhdpi")
    @Test fun detailLandscape() = shot("06b_game_detail_landscape") {
        val game = games.first { it.title == "Midnight Circuit" }
        Box(Modifier.fillMaxSize().retroBackdrop()) {
            GameDetailScreen(game, lib, settings, {}, {}, {}, {}, {}, listButtons = { com.rommdroid.ui.ListButtons(game, sampleLists, {}) })
        }
    }
    @Config(qualifiers = "w768dp-h432dp-land-xxhdpi")
    @Test fun detailLandscapeCompanion() = shot("06c_game_detail_landscape_companion") {
        val game = games.first { it.title == "Midnight Circuit" }
        Box(Modifier.fillMaxSize().retroBackdrop()) {
            GameDetailScreen(game, lib, settings, {}, {}, {}, {}, {}, listButtons = { com.rommdroid.ui.ListButtons(game, sampleLists, {}) }, companion = true)
        }
    }
    // The AYN Thor's bottom screen while browsing.
    @Config(qualifiers = "w620dp-h540dp-land-xhdpi")
    @Test fun companionGame() = shot("06d_companion_game") {
        val game = games.first { it.title == "Midnight Circuit" }
        com.rommdroid.ui.CompanionScreen(com.rommdroid.ui.CompanionView.OfGame(game), com.rommdroid.ui.CompanionData(lib, settings))
    }
    @Config(qualifiers = "w620dp-h540dp-land-xhdpi")
    @Test fun companionPlatform() = shot("06e_companion_platform") {
        val fw = listOf(com.rommdroid.data.RommFirmware(1, 1, "scph5501.bin", 524288, null, true), com.rommdroid.data.RommFirmware(2, 1, "scph1001.bin", 524288, null, true))
        com.rommdroid.ui.CompanionScreen(com.rommdroid.ui.CompanionView.OfPlatform(Platforms.byId("psx")!!),
            com.rommdroid.ui.CompanionData(lib, settings.copy(biosChoices = mapOf("p:psx" to "scph5501.bin")), firmwareFor = { fw }, isInstalled = { it.id == 1 }))
    }
    @Config(qualifiers = "w620dp-h540dp-land-xhdpi")
    @Test fun companionHome() = shot("06f_companion_home") {
        com.rommdroid.ui.CompanionScreen(com.rommdroid.ui.CompanionView.Home, com.rommdroid.ui.CompanionData(lib.copy(downloads = mapOf(lib.romm.first().key to 0.42f)), settings))
    }
    @Test fun detailNds() = shot("06_game_detail_ds") {
        Box(Modifier.fillMaxSize().retroBackdrop()) { GameDetailScreen(games.first { it.title == "Twin Screen Golf" }, lib, settings, {}, {}, {}, {}, {}) }
    }
    @Test fun search() = shot("07_search") { Phone("search") { SearchScreen(lib) {} } }
    @Test fun settingsScreen() = shot("08_settings") {
        Phone("settings") { SettingsScreen(settings, lib.copy(artworkSaved = 214, artworkDone = 37, artworkTotal = 52), emptyMap(), "arm64-v8a", listOf("scph5501.bin"), {}, { _, _, _ -> Result.success(null) }, {}, {}, {}, {}) }
    }
    @Test fun rommBios() = shot("08b_romm_bios") {
        val fw = listOf(
            com.rommdroid.data.RommFirmware(1, 1, "scph5501.bin", 524288, null, true),
            com.rommdroid.data.RommFirmware(2, 1, "scph1001.bin", 524288, null, true),
            com.rommdroid.data.RommFirmware(3, 2, "gba_bios.bin", 16384, null, true),
            com.rommdroid.data.RommFirmware(4, 3, "aes_keys.txt", 1200, null, false),
            com.rommdroid.data.RommFirmware(5, 4, "SCPH-70012_BIOS_V12_USA_200.BIN", 4194304, null, false),
            com.rommdroid.data.RommFirmware(6, 4, "SCPH-39001_BIOS_V7_USA_160.BIN", 4194304, null, false),
        )
        val plats = mapOf(1 to "psx", 2 to "gba", 3 to "3ds", 4 to "ps2")
        val local = listOf(com.rommdroid.ui.LocalBios("scph5501.bin", 524288), com.rommdroid.ui.LocalBios("bios_CD_U.bin", 131072), com.rommdroid.ui.LocalBios("bios7.bin", 16384))
        Box(Modifier.fillMaxSize().retroBackdrop().padding(16.dp)) {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                com.rommdroid.ui.BiosFilesSection(
                    lib.copy(firmware = fw, biosBusy = setOf(6)), settings, local,
                    { com.rommdroid.data.Platforms.byId(plats[it.rommPlatformId] ?: "") }, { it.id == 1 || it.id == 4 }, {}, {}, {}, {},
                    openForPreview = true,
                )
            }
        }
    }
    @Test fun biosCollapsed() = shot("08d_bios_collapsed") {
        val fw = listOf(com.rommdroid.data.RommFirmware(1, 1, "scph5501.bin", 524288, null, true), com.rommdroid.data.RommFirmware(5, 4, "ps2.bin", 4194304, null, false))
        Box(Modifier.fillMaxSize().retroBackdrop().padding(16.dp)) {
            com.rommdroid.ui.BiosFilesSection(lib.copy(firmware = fw), settings, emptyList(),
                { com.rommdroid.data.Platforms.byId(if (it.rommPlatformId == 1) "psx" else "ps2") }, { it.id == 1 }, {}, {}, {}, {})
        }
    }
    @Test fun patchNotes() = shot("20b_patch_notes") {
        val notes = listOf(
            com.rommdroid.update.PatchNote("0.14.0", "Move a game to the other screen.\n\n- The pause menu has \"Move to the other screen\".\n- The screen it leaves goes black."),
            com.rommdroid.update.PatchNote("0.13.0", "Landscape game pages."), com.rommdroid.update.PatchNote("0.12.2", "PlayStation fixes."),
        )
        Phone("settings") {
            Box(Modifier.padding(16.dp)) {
                com.rommdroid.ui.screens.Card("App updates", Retro.Mint) { com.rommdroid.ui.PatchNotesList(notes, "0.14.0", openPreviousForPreview = true) }
            }
        }
    }
    @Test fun downloads() = shot("40_downloads") {
        val a = lib.romm[0]; val b = lib.romm[1]
        Phone("downloads") {
            com.rommdroid.ui.DownloadsScreen(lib.copy(downloads = mapOf(a.key to 0.37f), partial = mapOf(b.key to 0.62f),
                downloadErrors = mapOf(b.key to "Connection dropped at 62%. Tap resume to carry on.")), {}, {}, {}, {})
        }
    }
    @Test fun biosPicker() = shot("08c_bios_picker") {
        val psx = com.rommdroid.data.Platforms.byId("psx")!!
        val game = games.first { it.platformId == "psx" }
        val opts = listOf(
            com.rommdroid.data.BiosChoice.Option("scph1001.bin", true),
            com.rommdroid.data.BiosChoice.Option("scph5501.bin", true),
            com.rommdroid.data.BiosChoice.Option("scph5502.bin", false, com.rommdroid.data.RommFirmware(3, 1, "scph5502.bin", 524288, null, true)),
        )
        val s = settings.copy(biosChoices = mapOf("p:psx" to "scph1001.bin", "g:${game.key}" to "scph5502.bin"))
        Box(Modifier.fillMaxSize().retroBackdrop().padding(16.dp)) {
            Column {
                com.rommdroid.ui.BiosPicker(psx, game, s, opts, { _, _ -> })
                androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
                com.rommdroid.ui.BiosPickerList(psx, game, s, opts, "scph5502.bin") {}
            }
        }
    }
    @Test fun onboarding() = shot("09_onboarding") {
        Box(Modifier.fillMaxSize().retroBackdrop()) { OnboardingScreen(SettingsState(), ConnectionState.NotConfigured, {}, { _, _, _ -> Result.success(null) }, {}, {}) }
    }
    @Test fun launching() = shot("10_launching") {
        Phone("home") { HomeScreen(lib, {}, {}, {}, {}, {}, {}) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).padding(32.dp), contentAlignment = Alignment.Center) {
            LaunchCard(LaunchState.Working(games.first { it.title == "Neon Rally" }, "Downloading from RomM", 0.63f)) {}
        }
    }
    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test fun tabletHome() = shot("11_tablet_home") {
        Row(Modifier.fillMaxSize().retroBackdrop()) {
            SideNav("home") {}
            Box(Modifier.weight(1f)) { HomeScreen(lib, {}, {}, {}, {}, {}, {}) }
        }
    }

    // ---- In-game overlay (real VirtualGamepadView over a stand-in game picture) ----

    @Composable
    private fun InGame(style: PadStyle, portrait: Boolean, faded: Boolean = false, gameFraction: Float = 0.5f) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(if (portrait) Modifier.fillMaxWidth().fillMaxHeight(gameFraction) else Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                FakeGamePicture(style, Modifier.fillMaxHeight().padding(vertical = if (portrait) 8.dp else 0.dp))
            }
            AndroidView(
                factory = { VirtualGamepadView(it).apply { this.style = style } },
                modifier = Modifier.fillMaxSize().alpha(if (faded) 0f else 0.75f),
            )
            Row(Modifier.align(Alignment.TopCenter).padding(top = 6.dp).alpha(if (faded) 0.25f else 1f).clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.45f))) {
                Icon(Icons.Filled.Menu, null, tint = Color.White, modifier = Modifier.padding(11.dp).size(22.dp))
                Icon(Icons.Filled.VisibilityOff, null, tint = Color.White, modifier = Modifier.padding(11.dp).size(22.dp))
            }
        }
    }

    @Composable
    private fun FakeGamePicture(style: PadStyle, modifier: Modifier) {
        val dual = style == PadStyle.NDS
        val aspect = when (style) { PadStyle.NDS -> 256f / 384f; PadStyle.GAMEBOY -> 160f / 144f; PadStyle.GBA -> 240f / 160f; else -> 4f / 3f }
        val dmg = style == PadStyle.GAMEBOY
        Canvas(modifier.then(Modifier.fillMaxHeight()).then(Modifier.aspectRatioCompat(aspect))) {
            val w = size.width; val h = size.height
            fun scene(top: Float, hh: Float, sky: Color, ground: Color, accent: Color) {
                drawRect(sky, Offset(0f, top), Size(w, hh))
                val px = w / 32
                for (i in 0 until 32) { val col = 3 + (i * 7 % 5); drawRect(ground, Offset(i * px, top + hh - col * px), Size(px, col * px)) }
                drawRect(accent, Offset(w * 0.3f, top + hh - 9 * px), Size(px * 2, px * 3))
                drawRect(Color.White.copy(alpha = 0.9f), Offset(w * 0.62f, top + hh * 0.18f), Size(px * 5, px * 2))
                drawRect(Color.White.copy(alpha = 0.9f), Offset(w * 0.12f, top + hh * 0.28f), Size(px * 4, px * 2))
            }
            if (dmg) scene(0f, h, Color(0xFF9BBC0F), Color(0xFF306230), Color(0xFF0F380F))
            else if (dual) { scene(0f, h / 2 - 2, Color(0xFF6FC3FF), Color(0xFF3D8B37), Color(0xFFE53935)); drawRect(Color(0xFF20232B), Offset(0f, h / 2 + 2), Size(w, h / 2 - 2)); drawRect(Color(0xFFDDE7F0), Offset(w * 0.1f, h * 0.6f), Size(w * 0.8f, h * 0.3f)) }
            else scene(0f, h, Color(0xFF2B2E7A), Color(0xFF7A3E9D), Color(0xFFFFC145))
        }
    }

    private fun Modifier.aspectRatioCompat(r: Float) = this.then(Modifier.aspectRatio(r, matchHeightConstraintsFirst = true))

    @Test fun gameGbPortrait() = shot("12_ingame_gameboy_portrait") { InGame(PadStyle.GAMEBOY, portrait = true) }
    @Test fun gameNdsPortrait() = shot("13_ingame_ds_portrait") { InGame(PadStyle.NDS, portrait = true, gameFraction = 0.62f) }
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    @Test fun gameMdLandscape() = shot("14_ingame_megadrive_landscape") { InGame(PadStyle.MEGADRIVE, portrait = false) }
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    @Test fun gamePsxLandscape() = shot("15_ingame_ps1_landscape") { InGame(PadStyle.PSX, portrait = false) }
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    @Test fun gameGbaLandscape() = shot("16_ingame_gba_landscape") { InGame(PadStyle.GBA, portrait = false) }
    @Test fun gameNesPortrait() = shot("37_ingame_nes_portrait") { InGame(PadStyle.NES, portrait = true) }
    @Test fun game3dsPortrait() = shot("35_ingame_3ds_portrait") { InGame(PadStyle.N3DS, portrait = true, gameFraction = 0.62f) }
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    @Test fun game3dsLandscape() = shot("36_ingame_3ds_landscape") { InGame(PadStyle.N3DS, portrait = false) }
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    @Test fun gameSmsHidden() = shot("17_ingame_sms_autohidden") { InGame(PadStyle.SMS, portrait = false, faded = true) }
}
