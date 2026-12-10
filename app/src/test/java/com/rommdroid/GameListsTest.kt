package com.rommdroid

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.Game
import com.rommdroid.data.GameList
import com.rommdroid.data.GameLists
import com.rommdroid.data.GameSource
import com.rommdroid.data.LibraryState
import com.rommdroid.data.ListsState
import com.rommdroid.ui.AddGamesScreen
import com.rommdroid.ui.ListButtons
import com.rommdroid.ui.theme.RomMDroidTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class GameListsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun g(n: String, platform: String = "gba") = Game(key = "romm:$n", title = n, platformId = platform, source = GameSource.ROMM, fileName = "$n.gba", rommId = n.length)

    @Test fun addRemoveToggleAndNoDuplicates() {
        val lists = GameLists(app)
        lists.add(GameList.FAVOURITES, listOf(g("Alpha"), g("Beta"), g("Alpha")))
        assertEquals(2, lists.state.value.favourites.size)
        lists.add(GameList.FAVOURITES, listOf(g("Beta")))
        assertEquals(2, lists.state.value.favourites.size)
        lists.toggle(GameList.FAVOURITES, g("Alpha"))
        assertFalse(lists.state.value.isFavourite("romm:Alpha"))
        lists.toggle(GameList.TO_PLAY, g("Alpha"))
        assertTrue(lists.state.value.isToPlay("romm:Alpha"))
        assertFalse(lists.state.value.isToPlay("romm:Beta"))
    }

    @Test fun survivesARestart() {
        GameLists(app).apply { add(GameList.TO_PLAY, listOf(g("Gamma"))); add(GameList.FAVOURITES, listOf(g("Delta"))) }
        // Saves happen in the background, one after another: wait for the second one to land.
        val file = File(app.filesDir, "library/lists.json")
        repeat(200) { if (file.exists() && file.readText().let { "Gamma" in it && "Delta" in it }) return@repeat; Thread.sleep(10) }
        val again = GameLists(app)
        assertTrue(again.state.value.isToPlay("romm:Gamma"))
        assertTrue(again.state.value.isFavourite("romm:Delta"))
    }

    @Test fun newestFirstWithFreshDetailsFromTheLibrary() {
        val lists = GameLists(app)
        lists.add(GameList.FAVOURITES, listOf(g("Old")))
        Thread.sleep(5)
        lists.add(GameList.FAVOURITES, listOf(g("New")))
        val lib = LibraryState(romm = listOf(g("Old").copy(title = "Old (renamed in RomM)")))
        val games = lists.state.value.games(GameList.FAVOURITES, lib)
        assertEquals(listOf("New", "Old (renamed in RomM)"), games.map { it.title })
    }

    @Test fun gamePageButtonsToggleTheLists() {
        val toggled = mutableListOf<GameList>()
        rule.setContent { RomMDroidTheme { ListButtons(g("Alpha"), ListsState(), { toggled += it }) } }
        rule.onNodeWithText("FAVOURITE").performClick()
        rule.onNodeWithText("TO PLAY").performClick()
        assertEquals(listOf(GameList.FAVOURITES, GameList.TO_PLAY), toggled)
    }

    @Test fun pickerAddsTickedGamesAndSkipsOnesAlreadyThere() {
        val lib = LibraryState(romm = listOf(g("Alpha"), g("Beta"), g("Gamma")))
        val existing = ListsState(toPlay = listOf(com.rommdroid.data.ListEntry(g("Beta"), 1)))
        var added: List<Game>? = null
        rule.setContent { RomMDroidTheme { AddGamesScreen(GameList.TO_PLAY, existing, lib, {}) { added = it } } }
        rule.onNodeWithText("Beta").performClick() // already on the list: can't be picked again
        rule.onNodeWithText("Alpha").performClick()
        rule.onNodeWithText("Gamma").performClick()
        rule.onNodeWithText("ADD 2 GAMES").performClick()
        assertEquals(listOf("Alpha", "Gamma"), added!!.map { it.title }.sorted())
        rule.onAllNodesWithText("already added", substring = true).assertCountEquals(1)
    }
}
