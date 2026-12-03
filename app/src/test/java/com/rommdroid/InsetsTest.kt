package com.rommdroid

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The main screen frame must leave room for the status bar once, not twice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h800dp-mdpi")
class InsetsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun contentTop(consume: Boolean): Float {
        rule.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(rule.activity.window, false) }
        rule.setContent {
            Scaffold(bottomBar = { Box(Modifier.height(56.dp)) }) { pad ->
                Row(Modifier.fillMaxSize().padding(pad).let { if (consume) it.consumeWindowInsets(pad) else it }) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding().testTag("content"))
                }
            }
        }
        rule.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 16))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, insets)
        }
        rule.waitForIdle()
        return rule.onNodeWithTag("content").getBoundsInRoot().top.value
    }

    @Test fun statusBarSpaceIsReservedOnce() = assertEquals(24f, contentTop(consume = true))

    @Test fun withoutConsumingItWouldBeDoubled() = assertEquals(48f, contentTop(consume = false))
}
