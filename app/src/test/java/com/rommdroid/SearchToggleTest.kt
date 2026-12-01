package com.rommdroid

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.rommdroid.data.LibraryState
import com.rommdroid.data.Platforms
import com.rommdroid.data.SettingsState
import com.rommdroid.ui.screens.PlatformScreen
import com.rommdroid.ui.theme.RomMDroidTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SearchToggleTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show() = rule.setContent {
        RomMDroidTheme { PlatformScreen(Platforms.byId("gb")!!, LibraryState(), SettingsState(), null, {}, {}) }
    }

    @Test fun noTextBoxUntilSearchIsPressed() {
        show()
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        rule.onNodeWithText("SEARCH").performClick()
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(1)
    }

    @Test fun enterClosesTheBoxAndKeepsTheQuery() {
        show()
        rule.onNodeWithText("SEARCH").performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("pixel")
        rule.onAllNodes(hasSetTextAction())[0].performImeAction()
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        rule.onNodeWithText("“pixel”").assertExists()
    }

    @Test fun backClosesTheBox() {
        show()
        rule.onNodeWithText("SEARCH").performClick()
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test fun clearButtonRemovesTheQuery() {
        show()
        rule.onNodeWithText("SEARCH").performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("pixel")
        rule.onAllNodes(hasSetTextAction())[0].performImeAction()
        rule.onNodeWithContentDescription("Clear search").performClick()
        rule.onNodeWithText("SEARCH").assertExists()
    }
}
