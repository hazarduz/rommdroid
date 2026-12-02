package com.rommdroid

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import com.rommdroid.ui.UpdatePromptCard
import com.rommdroid.ui.theme.RomMDroidTheme
import com.rommdroid.update.AppRelease
import com.rommdroid.update.UpdateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class UpdatePromptTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val release = AppRelease("0.4.0", "- Faster sync", "https://example.invalid/a.apk", 3_600_000, "")

    @Test fun offersUpdateNowAndLater() {
        var updated: AppRelease? = null
        var later = false
        rule.setContent { RomMDroidTheme { UpdatePromptCard(UpdateState.Available(release), release, { updated = it }, {}, { later = true }) } }
        rule.onNodeWithText("UPDATE NOW").performClick()
        assertEquals("0.4.0", updated?.version)
        rule.onNodeWithText("LATER").performClick()
        assertTrue(later)
    }

    @Test fun showsProgressAndNoButtonsWhileDownloading() {
        rule.setContent { RomMDroidTheme { UpdatePromptCard(UpdateState.Downloading(release, 0.4f), release, {}, {}, {}) } }
        rule.onNodeWithText("DOWNLOADING 40%").assertExists()
        rule.onAllNodesWithText("LATER").assertCountEquals(0)
    }
}
