package com.rommdroid

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.HomeSection
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Settings
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.ArrangeHomeScreen
import com.rommdroid.ui.screens.HomeScreen
import com.rommdroid.ui.theme.RomMDroidTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class HomeLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun savedOrderIgnoresUnknownAndAppendsNewSections() {
        val r = HomeSection.resolve(listOf("SYSTEMS", "GONE_SECTION", "STATS", "SYSTEMS"))
        assertEquals(HomeSection.SYSTEMS, r[0]); assertEquals(HomeSection.STATS, r[1])
        assertEquals(HomeSection.entries.size, r.size)
    }

    @Test fun layoutIsRemembered() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Settings(app).update { it.copy(homeOrder = listOf("SYSTEMS", "CONTINUE"), homeHidden = setOf("STATS")) }
        val again = Settings(app).value
        assertEquals(HomeSection.SYSTEMS, again.homeLayout.first())
        assertEquals(setOf(HomeSection.STATS), again.homeHiddenSections)
    }

    @Test fun arrowsMoveAndSwitchesHide() {
        var s by mutableStateOf(SettingsState())
        rule.setContent { RomMDroidTheme { ArrangeHomeScreen(s, { f -> s = f(s) }, {}) } }
        rule.onNodeWithContentDescription("Move Library stats up").performClick()
        assertEquals(HomeSection.STATS, s.homeLayout[0])
        assertEquals(HomeSection.CONTINUE, s.homeLayout[1])
        rule.onNodeWithContentDescription("Move Library stats down").performClick()
        assertEquals(HomeSection.CONTINUE, s.homeLayout[0])
    }

    @Test fun homeFollowsTheChosenOrderAndHidesSections() {
        rule.setContent {
            RomMDroidTheme {
                HomeScreen(LibraryState(), {}, {}, {}, {}, {}, {},
                    layout = listOf(HomeSection.SYSTEMS, HomeSection.STATS) + (HomeSection.entries - HomeSection.SYSTEMS - HomeSection.STATS),
                    hidden = setOf(HomeSection.CONTINUE))
            }
        }
        rule.onAllNodesWithText("PRESS START").assertCountEquals(0) // the welcome/continue card is hidden
        val systems = rule.onNodeWithText("SYSTEMS").getBoundsInRoot().top
        val stats = rule.onNodeWithText("GAMES").getBoundsInRoot().top
        assertTrue("Systems should come before the stats", systems < stats)
    }

    @Test fun movingSkipsSectionsRemovedFromHome() {
        // Visible order: CONTINUE, RETROACHIEVEMENTS (STATS removed). Moving RA up lands it above CONTINUE.
        val s = SettingsState(homeHidden = setOf("STATS")).moveHomeSection(HomeSection.RETROACHIEVEMENTS, -1)
        assertEquals(listOf(HomeSection.RETROACHIEVEMENTS, HomeSection.CONTINUE), s.homeLayout.take(2))
        assertEquals(s, s.moveHomeSection(HomeSection.RETROACHIEVEMENTS, -1)) // already first: nothing to do
    }

    @Test fun collapsedSectionsAreRemembered() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Settings(app).update { it.copy(homeCollapsed = setOf("SYSTEMS")) }
        assertEquals(setOf(HomeSection.SYSTEMS), Settings(app).value.homeCollapsedSections)
    }

    private val lib = LibraryState(romm = listOf(com.rommdroid.data.Game("romm:1", "Pixel Quest", "gb", com.rommdroid.data.GameSource.ROMM, fileName = "p.gb", rommId = 1)))

    @Test fun collapsedSectionShowsOnlyItsTitle() {
        rule.setContent {
            RomMDroidTheme {
                HomeScreen(lib, {}, {}, {}, {}, {}, {}, layout = listOf(HomeSection.SYSTEMS) + (HomeSection.entries - HomeSection.SYSTEMS),
                    hidden = setOf(HomeSection.CONTINUE, HomeSection.STATS), collapsed = setOf(HomeSection.SYSTEMS))
            }
        }
        rule.onNodeWithText("SYSTEMS").assertExists()
        rule.onNodeWithContentDescription("Expand Systems").assertExists()
        rule.onAllNodesWithText("GAME BOY").assertCountEquals(0) // the console cards are folded away
    }

    @Test fun titleTapCollapsesAndMenuRemoves() {
        val toggled = mutableListOf<HomeSection>()
        val removed = mutableListOf<HomeSection>()
        rule.setContent {
            RomMDroidTheme {
                HomeScreen(lib, {}, {}, {}, {}, {}, {}, layout = listOf(HomeSection.SYSTEMS) + (HomeSection.entries - HomeSection.SYSTEMS),
                    hidden = setOf(HomeSection.CONTINUE, HomeSection.STATS),
                    onToggleSection = { toggled += it }, onRemoveSection = { removed += it })
            }
        }
        rule.onNodeWithContentDescription("Collapse Systems").performClick()
        assertEquals(listOf(HomeSection.SYSTEMS), toggled)
        rule.onNodeWithContentDescription("Systems options").performClick()
        rule.onNodeWithText("Remove from Home").performClick()
        assertEquals(listOf(HomeSection.SYSTEMS), removed)
    }
}
